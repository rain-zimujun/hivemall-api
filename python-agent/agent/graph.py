import os
from langchain_openai import ChatOpenAI
from langgraph.prebuilt import create_react_agent
from langgraph.checkpoint.memory import MemorySaver
from tools.goods import search_goods, get_goods_detail
from tools.cart import add_to_cart, view_cart
from tools.order import get_my_orders, cancel_order
from tools.rag import rag_search

SYSTEM_PROMPT = """你是 HiveMall 的 AI 购物助手。你可以帮用户：
- 搜索商品、查看商品详情
- 管理购物车（添加、查看）
- 查询订单、取消订单

回答简洁友好，操作前先确认用户意图，执行后告知结果。"""


def create_agent():
    llm = ChatOpenAI(
        model=os.getenv("OPENAI_MODEL", "deepseek-chat"),
        base_url=os.getenv("OPENAI_BASE_URL", os.getenv("DEEPSEEK_BASE_URL", "https://api.deepseek.com/v1")),
        api_key=os.getenv("OPENAI_API_KEY", os.getenv("DEEPSEEK_API_KEY")),
        streaming=True,
    )
    tools = [search_goods, get_goods_detail, add_to_cart, view_cart, get_my_orders, cancel_order, rag_search]
    memory = MemorySaver()
    return create_react_agent(llm, tools, checkpointer=memory, prompt=SYSTEM_PROMPT)
