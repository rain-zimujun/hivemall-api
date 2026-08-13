import os
import httpx
from langchain_core.tools import tool
from langchain_core.runnables import RunnableConfig


def _base_url() -> str:
    return os.getenv("HIVEMALL_BASE_URL", "http://localhost:28019")


def _headers(token: str) -> dict:
    return {"token": token}


@tool
def view_cart(config: RunnableConfig) -> str:
    """查看我的购物车，返回购物车商品列表"""
    token = config["configurable"]["user_token"]
    resp = httpx.get(
        f"{_base_url()}/api/v1/shop-cart",
        headers=_headers(token),
        timeout=5,
    )
    items = resp.json().get("data", [])
    result = [
        {
            "cartItemId": i["cartItemId"],
            "name": i["goodsName"],
            "price": str(i["sellingPrice"]),
            "count": i["goodsCount"],
        }
        for i in items
    ]
    return str(result) if result else "购物车为空"


@tool
def add_to_cart(goods_id: int, count: int, config: RunnableConfig) -> str:
    """添加商品到购物车，传入商品id和数量"""
    token = config["configurable"]["user_token"]
    resp = httpx.post(
        f"{_base_url()}/api/v1/shop-cart",
        json={"goodsId": goods_id, "goodsCount": count},
        headers=_headers(token),
        timeout=5,
    )
    result = resp.json()
    if result.get("resultCode") == 200:
        return "已成功加入购物车"
    return f"加入购物车失败：{result.get('message', '未知错误')}"
