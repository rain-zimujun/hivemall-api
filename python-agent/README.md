# HiveMall AI 购物助手（Python Agent 微服务）

基于 LangGraph + FastAPI 构建的 AI 购物助手，将 HiveMall Java 后端接口封装为 Agent Tool，支持自然语言完成搜索、加购、查订单等操作。

## 目录结构

```
python-agent/
├── main.py              # FastAPI 入口，/agent/chat 接口（SSE 流式）
├── requirements.txt     # 依赖列表
├── .env.example         # 环境变量示例
├── agent/
│   ├── __init__.py
│   └── graph.py         # LangGraph Agent 定义
├── tools/
│   ├── __init__.py
│   ├── goods.py         # search_goods, get_goods_detail
│   ├── cart.py          # add_to_cart, view_cart
│   └── order.py         # get_my_orders, cancel_order
└── tests/
    ├── __init__.py
    └── test_tools_mock.py  # Tool 单测（mock Java 接口）
```

## 快速启动

```bash
cd python-agent

# 1. 创建虚拟环境
python -m venv .venv
.venv\Scripts\activate   # Windows

# 2. 安装依赖
pip install -r requirements.txt

# 3. 配置环境变量
cp .env.example .env
# 编辑 .env，填入 API Key 和 HiveMall 地址

# 4. 启动（确保 HiveMall Java 后端已运行在 :28019）
python main.py
```

服务启动后访问 http://localhost:8001/docs 查看 API 文档。

## 接口说明

### POST /agent/chat

请求体：
```json
{
  "message": "帮我搜一双运动鞋",
  "user_id": 1,
  "token": "用户的JWT token"
}
```

响应：SSE 流式文本（`text/event-stream`）

## Tool 列表

| Tool | 对应 Java 接口 | 功能 |
|------|--------------|------|
| search_goods | GET /api/v1/search | 搜索商品 |
| get_goods_detail | GET /api/v1/goods/detail/{id} | 商品详情 |
| add_to_cart | POST /api/v1/shop-cart | 加入购物车 |
| view_cart | GET /api/v1/shop-cart | 查看购物车 |
| get_my_orders | GET /api/v1/order | 查询订单 |
| cancel_order | PUT /api/v1/order/{orderNo}/cancel | 取消订单 |

## 运行单测（不需要启动 Java 后端）

```bash
python tests/test_tools_mock.py
```
