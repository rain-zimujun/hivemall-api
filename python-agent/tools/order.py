import os
import httpx
from langchain_core.tools import tool
from langchain_core.runnables import RunnableConfig


def _base_url() -> str:
    return os.getenv("HIVEMALL_BASE_URL", "http://localhost:28019")


def _headers(token: str) -> dict:
    return {"token": token}


@tool
def get_my_orders(status: int | None, config: RunnableConfig) -> str:
    """查询我的订单列表。status: 0=待支付 1=已支付 2=配货中 3=已发货 4=交易成功，不传则查全部"""
    token = config["configurable"]["user_token"]
    params: dict = {"pageNumber": 1}
    if status is not None:
        params["status"] = status
    resp = httpx.get(
        f"{_base_url()}/api/v1/order",
        params=params,
        headers=_headers(token),
        timeout=5,
    )
    data = resp.json().get("data", {})
    orders = data.get("list", []) if isinstance(data, dict) else []
    result = [
        {
            "orderNo": o["orderNo"],
            "totalPrice": str(o["totalPrice"]),
            "status": o["orderStatusString"],
            "createTime": o["createTime"],
        }
        for o in orders[:5]
    ]
    return str(result) if result else "暂无订单"


@tool
def cancel_order(order_no: str, config: RunnableConfig) -> str:
    """取消订单，传入订单号"""
    token = config["configurable"]["user_token"]
    resp = httpx.put(
        f"{_base_url()}/api/v1/order/{order_no}/cancel",
        headers=_headers(token),
        timeout=5,
    )
    result = resp.json()
    if result.get("resultCode") == 200:
        return f"订单 {order_no} 已取消"
    return f"取消失败：{result.get('message', '未知错误')}"
