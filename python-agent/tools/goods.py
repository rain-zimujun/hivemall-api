import os
import httpx
from langchain_core.tools import tool
from langchain_core.runnables import RunnableConfig


def _base_url() -> str:
    return os.getenv("HIVEMALL_BASE_URL", "http://localhost:28019")


def _headers(token: str) -> dict:
    return {"token": token}


@tool
def search_goods(keyword: str, config: RunnableConfig) -> str:
    """搜索商品，根据关键词返回商品列表（商品id、名称、价格）"""
    token = config["configurable"]["user_token"]
    resp = httpx.get(
        f"{_base_url()}/api/v1/search",
        params={"keyword": keyword},
        headers=_headers(token),
        timeout=5,
    )
    data = resp.json().get("data", {})
    goods_list = data.get("list", []) if isinstance(data, dict) else []
    result = [
        {"id": g["goodsId"], "name": g["goodsName"], "price": str(g["sellingPrice"])}
        for g in goods_list[:5]
    ]
    return str(result) if result else "未找到相关商品"


@tool
def get_goods_detail(goods_id: int, config: RunnableConfig) -> str:
    """获取商品详情，传入商品id"""
    token = config["configurable"]["user_token"]
    resp = httpx.get(
        f"{_base_url()}/api/v1/goods/detail/{goods_id}",
        headers=_headers(token),
        timeout=5,
    )
    data = resp.json().get("data", {})
    return str({
        "id": data.get("goodsId"),
        "name": data.get("goodsName"),
        "intro": data.get("goodsIntro"),
        "price": str(data.get("sellingPrice")),
        "stock": data.get("stockNum"),
    })
