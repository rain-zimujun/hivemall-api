"""
快速验证 Agent 是否能正常调用 Tools（不需要真实 Java 后端，用 mock）
运行方式：python tests/test_tools_mock.py
"""
from unittest.mock import patch, MagicMock
import sys, os
sys.path.insert(0, os.path.join(os.path.dirname(__file__), ".."))

from tools.goods import search_goods, get_goods_detail
from tools.cart import add_to_cart, view_cart
from tools.order import get_my_orders, cancel_order

MOCK_TOKEN = "test-token-123"
MOCK_CONFIG = {"configurable": {"user_token": MOCK_TOKEN, "thread_id": "user_1"}}

MOCK_SEARCH_RESP = {
    "resultCode": 200,
    "data": {
        "list": [
            {"goodsId": 1, "goodsName": "运动鞋A", "sellingPrice": 199.0},
            {"goodsId": 2, "goodsName": "运动鞋B", "sellingPrice": 299.0},
        ]
    }
}

MOCK_DETAIL_RESP = {
    "resultCode": 200,
    "data": {"goodsId": 1, "goodsName": "运动鞋A", "goodsIntro": "舒适耐穿", "sellingPrice": 199.0, "stockNum": 50}
}

MOCK_CART_RESP = {
    "resultCode": 200,
    "data": [{"cartItemId": 10, "goodsName": "运动鞋A", "sellingPrice": 199.0, "goodsCount": 1}]
}

MOCK_ADD_CART_RESP = {"resultCode": 200, "message": "success"}

MOCK_ORDERS_RESP = {
    "resultCode": 200,
    "data": {
        "list": [
            {"orderNo": "ORDER001", "totalPrice": 199.0, "orderStatusString": "待支付", "createTime": "2026-08-13"}
        ]
    }
}

MOCK_CANCEL_RESP = {"resultCode": 200, "message": "success"}


def make_mock_response(data: dict) -> MagicMock:
    m = MagicMock()
    m.json.return_value = data
    return m


def test_search_goods():
    with patch("tools.goods.httpx.get", return_value=make_mock_response(MOCK_SEARCH_RESP)):
        result = search_goods.invoke(
            {"keyword": "运动鞋"},
            config=MOCK_CONFIG,
        )
    assert "运动鞋A" in result
    print(f"[PASS] search_goods: {result}")


def test_get_goods_detail():
    with patch("tools.goods.httpx.get", return_value=make_mock_response(MOCK_DETAIL_RESP)):
        result = get_goods_detail.invoke(
            {"goods_id": 1},
            config=MOCK_CONFIG,
        )
    assert "运动鞋A" in result
    print(f"[PASS] get_goods_detail: {result}")


def test_view_cart():
    with patch("tools.cart.httpx.get", return_value=make_mock_response(MOCK_CART_RESP)):
        result = view_cart.invoke(
            {},
            config=MOCK_CONFIG,
        )
    assert "运动鞋A" in result
    print(f"[PASS] view_cart: {result}")


def test_add_to_cart():
    with patch("tools.cart.httpx.post", return_value=make_mock_response(MOCK_ADD_CART_RESP)):
        result = add_to_cart.invoke(
            {"goods_id": 1, "count": 1},
            config=MOCK_CONFIG,
        )
    assert "成功" in result
    print(f"[PASS] add_to_cart: {result}")


def test_get_my_orders():
    with patch("tools.order.httpx.get", return_value=make_mock_response(MOCK_ORDERS_RESP)):
        result = get_my_orders.invoke(
            {"status": None},
            config=MOCK_CONFIG,
        )
    assert "ORDER001" in result
    print(f"[PASS] get_my_orders: {result}")


def test_cancel_order():
    with patch("tools.order.httpx.put", return_value=make_mock_response(MOCK_CANCEL_RESP)):
        result = cancel_order.invoke(
            {"order_no": "ORDER001"},
            config=MOCK_CONFIG,
        )
    assert "取消" in result
    print(f"[PASS] cancel_order: {result}")


if __name__ == "__main__":
    test_search_goods()
    test_get_goods_detail()
    test_view_cart()
    test_add_to_cart()
    test_get_my_orders()
    test_cancel_order()
    print("\n所有 Tool 测试通过")
