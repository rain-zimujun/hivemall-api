"""
全量集成测试 - 需要 HiveMall Java 后端 + Python Agent 同时运行
运行方式：python tests/integration_test.py
"""
import requests
import sys
import io

sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding='utf-8')

TOKEN = "671818b5f9fe071453c619b01667ea3a"
AGENT_URL = "http://localhost:8001/agent/chat"
USER_ID = 1

TESTS = [
    ("你好，你能做什么？",       "greeting"),
    ("帮我搜索手机",             "search_goods"),
    ("查看我的购物车",           "view_cart"),
    ("查看我的订单",             "get_orders"),
    ("帮我搜一下冰箱",           "search_goods_2"),
    ("id为4的商品详情",          "goods_detail"),
]


def chat(message: str) -> str:
    resp = requests.post(
        AGENT_URL,
        json={"message": message, "user_id": USER_ID, "token": TOKEN},
        stream=True,
        timeout=60,
    )
    chunks = []
    for line in resp.iter_lines():
        if line and line != b"data: [DONE]":
            chunks.append(line.decode("utf-8", errors="replace").replace("data: ", ""))
    return "".join(chunks)


def run():
    passed = 0
    failed = 0
    for msg, label in TESTS:
        try:
            result = chat(msg)
            status = "PASS" if result.strip() else "FAIL"
            if status == "PASS":
                passed += 1
            else:
                failed += 1
            preview = result[:120].replace("\n", " ")
            print(f"[{status}] {label}")
            print(f"       Q: {msg}")
            print(f"       A: {preview}")
            print()
        except Exception as e:
            failed += 1
            print(f"[FAIL] {label} - exception: {e}")
            print()

    print(f"结果: {passed}/{passed+failed} 通过")


if __name__ == "__main__":
    run()
