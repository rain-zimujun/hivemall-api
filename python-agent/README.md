# HiveMall AI 购物助手（Python Agent 微服务）

基于 LangGraph + FastAPI 构建的 AI 购物助手，将 HiveMall Java 后端接口封装为 Agent Tool，支持自然语言完成搜索、加购、查订单等操作。加购物车 / 取消订单这类写操作带二次确认，对话记忆持久化在 Redis。

## 可选的独立客服

在服务端设置 `SUPPORT_ROUTER_URL` 和 `SUPPORT_ROUTER_KEY` 后，`/agent/chat` 会先调用 [support-router](https://github.com/rain-zimujun/support-router)。静态问答和追问直接返回 SSE 并保留到当前线程。商品、需要实时数据的请求和未命中问题继续走已有购物助手。存在待确认操作时，普通聊天只重发原确认提示，无法代替 `/agent/confirm`。

两个配置都留空时保留原购物流程。只运行网页客服网关可使用 `python -m uvicorn support_gateway:app --host 127.0.0.1 --port 8003`，无需 Redis、Milvus 或模型密钥。详见[独立客服接入与测试](../frontend/docs/support/integration.md)。

## 目录结构

```
python-agent/
├── support_gateway.py   # 商城客服网关，可独立启动或挂载到已有 Agent
├── main.py              # FastAPI 入口：/agent/chat /agent/confirm /agent/history（SSE 流式）
├── requirements.txt     # 依赖列表
├── .env.example         # 环境变量示例
├── Dockerfile
├── agent/
│   ├── __init__.py
│   ├── graph.py         # LangGraph Agent 定义
│   └── ARCHITECTURE.md  # 架构文档
├── tools/
│   ├── __init__.py
│   ├── _http.py         # 统一的 HiveMall 接口调用封装（容错 + resultCode 校验）
│   ├── goods.py         # search_goods, get_goods_detail
│   ├── cart.py          # add_to_cart（需二次确认）, view_cart
│   ├── order.py         # get_my_orders, cancel_order（需二次确认）
│   └── rag.py           # rag_search（商城政策/售后知识库）
├── rag/
│   ├── embedding.py      # 硅基流动 embedding
│   └── indexer.py        # 知识库入库脚本
└── tests/
    ├── __init__.py
    ├── test_tools_mock.py    # Tool 单测（mock Java 接口，不需要真实后端）
    └── integration_test.py   # 全量联调测试（需要 Java 后端 + Agent 同时运行）
```

## 快速启动

### 方式一：本地运行

```bash
cd python-agent

# 1. 创建虚拟环境
python -m venv .venv
.venv\Scripts\activate   # Windows

# 2. 安装依赖
pip install -r requirements.txt

# 3. 配置环境变量
cp .env.example .env
# 编辑 .env，填入 API Key、HiveMall 地址、Redis 地址等

# 4. 启动依赖：确保 HiveMall Java 后端已运行在 :28019，Redis 8+（带 RedisJSON/RediSearch）已运行
# 5. 启动
python main.py
```

服务启动后访问 http://localhost:8001/docs 查看 API 文档。

### 方式二：Docker Compose（推荐）

在仓库根目录，`docker-compose.yml` 已经把 Agent 服务编排进去了：

```bash
cp python-agent/.env.example python-agent/.env
# 编辑 python-agent/.env，填入真实的 LLM API Key 等（这个文件不会进 git）

docker compose up -d --build
```

一条命令拉起 MySQL + Redis 8 + RabbitMQ + Java 后端 + Agent 五个容器。Agent 里的 `HIVEMALL_BASE_URL` / `AGENT_REDIS_URL` 会被 compose 自动覆盖成容器网络地址，不用手动改。

> RAG 依赖的 Milvus 暂未编排进 compose，需要单独运行；Milvus 连不上时 `rag_search` 会优雅降级返回提示文案，不影响其它功能。

## 接口说明

### POST /agent/chat

发起对话，SSE 流式返回。

请求体：
```json
{
  "message": "帮我搜一双运动鞋",
  "user_id": 1,
  "token": "用户的JWT token"
}
```

响应（`text/event-stream`）：
- 正常对话：连续的 `data: <token片段>`，以 `data: [DONE]` 结束
- 遇到加购物车/取消订单等写操作：先暂停，返回 `data: [CONFIRM] {"action": "add_to_cart", "goods_id": 1, "count": 2, "message": "确认将商品 1 加入购物车 x2 件吗？"}`，不会发 `[DONE]`

### POST /agent/confirm

收到 `[CONFIRM]` 事件后，前端弹出确认框，用户选择后调用本接口续跑：

```json
{ "user_id": 1, "token": "用户的JWT token", "approved": true }
```

响应格式和 `/agent/chat` 一样（SSE 流式），会接着刚才暂停的地方继续执行，直到 `[DONE]` 或再次遇到需要确认的写操作。

`approved: false` 时 Tool 会跳过真实的 HTTP 调用，直接返回"已取消该操作"。

**完整流程示例（curl）：**
```bash
curl -N -X POST http://localhost:8001/agent/chat \
  -H "Content-Type: application/json" \
  -d '{"message":"帮我把商品1加入购物车","user_id":1,"token":"xxx"}'
# ... data: [CONFIRM] {"action":"add_to_cart",...}

curl -N -X POST http://localhost:8001/agent/confirm \
  -H "Content-Type: application/json" \
  -d '{"user_id":1,"token":"xxx","approved":true}'
# ... data: 已成功加入购物车 ... data: [DONE]
```

### DELETE /agent/history/{user_id}

清空指定用户的对话上下文（Redis 里对应 thread 的所有 checkpoint）。

### GET /health

健康检查，返回 `{"status": "ok"}`

## Tool 列表

| Tool | 对应 Java 接口 | 功能 | 需要二次确认 |
|------|--------------|------|:---:|
| search_goods | GET /api/v1/search | 搜索商品 | |
| get_goods_detail | GET /api/v1/goods/detail/{id} | 商品详情 | |
| add_to_cart | POST /api/v1/shop-cart | 加入购物车 | ✅ |
| view_cart | GET /api/v1/shop-cart | 查看购物车 | |
| get_my_orders | GET /api/v1/order | 查询订单 | |
| cancel_order | PUT /api/v1/order/{orderNo}/cancel | 取消订单 | ✅ |
| rag_search | — | 查商城政策/售后知识库 | |

所有 Tool 统一通过 `tools/_http.py` 里的 `call_api()` 调用 Java 接口：网络异常、token 失效、业务失败都会转成中文提示文本返回给用户，不会让异常炸穿整个 Agent 回合。

## 运行单测（不需要启动 Java 后端）

```bash
python tests/test_tools_mock.py
```

覆盖：6 个 Tool 的正常路径、加购/取消订单的二次确认同意/拒绝分支、网络异常降级、token 过期提示。

## 运行联调测试（需要 Java 后端 + Agent 同时运行）

```bash
python tests/integration_test.py
```
