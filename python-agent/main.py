from dotenv import load_dotenv
load_dotenv()

from fastapi import FastAPI
from fastapi.responses import StreamingResponse
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel
from agent.graph import create_agent

app = FastAPI(title="HiveMall AI Assistant")

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_methods=["*"],
    allow_headers=["*"],
)

agent = create_agent()


class ChatRequest(BaseModel):
    message: str
    user_id: int
    token: str


@app.post("/agent/chat")
async def chat(req: ChatRequest):
    async def event_stream():
        async for event in agent.astream_events(
            {"messages": [{"role": "user", "content": req.message}]},
            config={
                "configurable": {
                    "thread_id": f"user_{req.user_id}",
                    "user_token": req.token,
                }
            },
            version="v2",
        ):
            if event["event"] == "on_chat_model_stream":
                chunk = event["data"]["chunk"].content
                if chunk:
                    yield f"data: {chunk}\n\n"
        yield "data: [DONE]\n\n"

    return StreamingResponse(event_stream(), media_type="text/event-stream")


@app.delete("/agent/history/{user_id}")
async def clear_history(user_id: int):
    thread_id = f"user_{user_id}"
    try:
        agent.checkpointer.storage.pop(thread_id, None)
        # MemorySaver 内部用 (thread_id, ...) 作为 key，清除所有相关条目
        keys_to_delete = [k for k in agent.checkpointer.storage if k[0] == thread_id]
        for k in keys_to_delete:
            del agent.checkpointer.storage[k]
    except Exception:
        pass
    return {"status": "ok"}


@app.get("/health")
def health():
    return {"status": "ok"}


if __name__ == "__main__":
    import os, uvicorn
    uvicorn.run(app, host="0.0.0.0", port=int(os.getenv("AGENT_PORT", 8001)))
