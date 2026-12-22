import os
import json
from contextlib import asynccontextmanager

from dotenv import load_dotenv

load_dotenv()

from fastapi import FastAPI
from fastapi.responses import StreamingResponse
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel
from langchain_core.messages import AIMessage, HumanMessage
from langgraph.checkpoint.redis.aio import AsyncRedisSaver
from langgraph.types import Command
from agent.graph import create_agent
from support_gateway import RouterUnavailable, SupportTurn, route_turn, router as support_router

# 用一个普通 dict 装 agent / checkpointer，而不是模块级全局变量，
# 方便在 lifespan 里显式控制它们的创建和销毁时机。
_state: dict = {}


@asynccontextmanager
async def lifespan(app: FastAPI):
    redis_url = os.getenv("AGENT_REDIS_URL", "redis://localhost:6380/1")
    async with AsyncRedisSaver.from_conn_string(redis_url) as checkpointer:
        await checkpointer.asetup()  # 幂等，首次运行建立 RedisJSON/RediSearch 索引
        _state["checkpointer"] = checkpointer
        _state["agent"] = create_agent(checkpointer)
        yield
    _state.clear()


app = FastAPI(title="HiveMall AI Assistant", lifespan=lifespan)
app.include_router(support_router)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_methods=["*"],
    allow_headers=["*"],
)


class ChatRequest(BaseModel):
    message: str
    user_id: int
    token: str


class ConfirmRequest(BaseModel):
    user_id: int
    token: str
    approved: bool


def _config_for(user_id: int, token: str) -> dict:
    return {
        "configurable": {
            "thread_id": f"user_{user_id}",
            "user_token": token,
        }
    }


def _pending(state):
    return next(
        (item.value for task in state.tasks for item in getattr(task, "interrupts", ())), None
    )


def _confirm_event(payload):
    return f"data: [CONFIRM] {json.dumps(payload, ensure_ascii=False)}\n\n"


async def _chat_stream(message: str, config: dict):
    """只在新提问时分流。确认恢复不经过分类器，避免聊天文本变成授权。"""
    agent = _state["agent"]
    state = await agent.aget_state(config)
    pending = _pending(state)
    if pending is not None:
        # 普通消息不能覆盖未完成的工具调用，也不能代替明确的同意或拒绝。
        yield "data: 上一项操作还没有执行，请先在确认框里选择确认或拒绝。\n\n"
        yield _confirm_event(pending)
        return

    client = getattr(app.state, "support", None)
    if client is not None:
        messages = state.values.get("messages", [])
        last = messages[-1] if messages else None
        previous = (
            last.response_metadata.get("support_context") if isinstance(last, AIMessage) else None
        )
        if not 0 < len(message.strip()) <= 300:
            yield "data: 请用 1 到 300 个字描述一个问题。\n\n"
            yield "data: [DONE]\n\n"
            return
        try:
            result = await route_turn(client, SupportTurn(text=message, context=previous))
        except RouterUnavailable:
            # 无法判断否定和改口时，绝不自动切到可写购物工具。
            yield "data: 客服暂时无法核对你的意图，请稍后再试。本轮没有执行任何操作。\n\n"
            yield "data: [DONE]\n\n"
            return
        if result.kind in {"answer", "clarify"} or result.action == "handoff":
            # 写回当前线程，下一轮只带主题标记。服务端建议动作不能触发工具。
            await agent.aupdate_state(
                config,
                {
                    "messages": [
                        HumanMessage(content=message),
                        AIMessage(
                            content=result.reply,
                            response_metadata={"support_context": result.context},
                        ),
                    ]
                },
                as_node="agent",
            )
            yield f"data: {result.reply}\n\n"
            yield "data: [DONE]\n\n"
            return

    async for event in _stream({"messages": [{"role": "user", "content": message}]}, config):
        yield event


async def _stream(graph_input, config: dict):
    """
    共享的 SSE 生成逻辑，/agent/chat（首次提问）和 /agent/confirm（二次确认后续跑）都复用它：
    1. 跑 astream_events，把 LLM 输出的 token 逐个吐给前端
    2. 循环结束后检查图是否因为写操作（加购物车/取消订单）调用了 interrupt() 而暂停
       - 暂停：发一条 [CONFIRM] 事件（带结构化的确认信息），前端据此弹确认框，
         等用户选择后调 /agent/confirm 传 approved 续跑
       - 没暂停：发 [DONE]，本轮对话结束
    """
    agent = _state["agent"]
    async for event in agent.astream_events(graph_input, config=config, version="v2"):
        if event["event"] == "on_chat_model_stream":
            chunk = event["data"]["chunk"].content
            if chunk:
                yield f"data: {chunk}\n\n"

    state = await agent.aget_state(config)
    pending = _pending(state)
    if pending is not None:
        yield _confirm_event(pending)
    else:
        yield "data: [DONE]\n\n"


@app.post("/agent/chat")
async def chat(req: ChatRequest):
    config = _config_for(req.user_id, req.token)
    return StreamingResponse(_chat_stream(req.message, config), media_type="text/event-stream")


@app.post("/agent/confirm")
async def confirm(req: ConfirmRequest):
    """
    用户对 [CONFIRM] 事件里的写操作做出选择后调用本接口续跑 Agent。
    同一个 thread_id 下，checkpointer 里保存着暂停时的完整状态，
    Command(resume=...) 会把 approved 的值原样传回给 Tool 里等待结果的那次 interrupt() 调用。
    """
    config = _config_for(req.user_id, req.token)
    graph_input = Command(resume=req.approved)
    return StreamingResponse(_stream(graph_input, config), media_type="text/event-stream")


@app.delete("/agent/history/{user_id}")
async def clear_history(user_id: int):
    thread_id = f"user_{user_id}"
    checkpointer = _state.get("checkpointer")
    if checkpointer is not None:
        try:
            await checkpointer.adelete_thread(thread_id)
        except Exception:
            pass
    return {"status": "ok"}


@app.get("/health")
def health():
    return {"status": "ok"}


if __name__ == "__main__":
    import uvicorn

    uvicorn.run(app, host="0.0.0.0", port=int(os.getenv("AGENT_PORT", 8001)))
