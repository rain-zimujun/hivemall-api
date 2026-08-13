from dotenv import load_dotenv
load_dotenv()

from fastapi import FastAPI
from fastapi.responses import StreamingResponse
from pydantic import BaseModel
from agent.graph import create_agent

app = FastAPI(title="HiveMall AI Assistant")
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


@app.get("/health")
def health():
    return {"status": "ok"}


if __name__ == "__main__":
    import os, uvicorn
    uvicorn.run(app, host="0.0.0.0", port=int(os.getenv("AGENT_PORT", 8001)))
