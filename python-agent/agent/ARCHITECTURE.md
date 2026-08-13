# Python Agent 架构文档

## 整体架构

```
前端（Vue3 :8080）
    │
    │  POST /agent/chat（SSE 流式）
    │  DELETE /agent/history/{user_id}
    ▼
Python Agent 微服务（FastAPI + LangGraph :8001）
    │
    │  HTTP + 用户 JWT Token
    ▼
HiveMall Java 后端（Spring Boot :28019）
    │
    ▼
MySQL + Redis
```

## LangGraph 图结构

```
     ┌─────────────┐
     │  __start__  │  ← 接收用户消息
     └──────┬──────┘
            │
            ▼
     ┌─────────────┐
 ┌──→│    agent    │  ← LLM 推理（DeepSeek / OpenAI）
 │   └──────┬──────┘
 │          │
 │    ┌─────┴──────────┐
 │    │                │
 │  (有工具调用)    (直接回答)
 │    │                │
 │    ▼                ▼
 │  ┌──────┐      ┌─────────┐
 └──│ tools│      │ __end__ │
    └──────┘      └─────────┘
    执行 Tool
    返回结果
```

**节点说明：**

| 节点 | 类型 | 说明 |
|------|------|------|
| `__start__` | 固定入口 | 接收用户输入，注入到 messages 状态 |
| `agent` | LLM 节点 | 推理决策：直接回答 or 调用工具 |
| `tools` | Tool 执行节点 | 并发执行 LLM 选定的 Tool，结果追加到 messages |
| `__end__` | 固定出口 | 输出最终回答 |

**边说明：**

| 来源 | 目标 | 条件 |
|------|------|------|
| `__start__` | `agent` | 无条件 |
| `agent` | `tools` | LLM 输出包含 tool_calls |
| `agent` | `__end__` | LLM 输出不含 tool_calls（直接回答） |
| `tools` | `agent` | 无条件（执行完工具再让 LLM 继续推理） |

**执行模式：ReAct（Reasoning + Acting）**
- LLM 先思考（Reasoning），决定是否需要行动（Acting）
- 支持多轮工具调用：一次对话可能经过多次 agent → tools → agent 循环

---

## Tool 列表

| Tool | 方法 | Java 接口 | 说明 |
|------|------|-----------|------|
| `search_goods` | GET | `/api/v1/search?keyword=` | 关键词搜索商品 |
| `get_goods_detail` | GET | `/api/v1/goods/detail/{id}` | 获取商品详情 |
| `add_to_cart` | POST | `/api/v1/shop-cart` | 添加商品到购物车 |
| `view_cart` | GET | `/api/v1/shop-cart` | 查看购物车列表 |
| `get_my_orders` | GET | `/api/v1/order` | 查询订单列表 |
| `cancel_order` | PUT | `/api/v1/order/{orderNo}/cancel` | 取消订单 |

**Token 透传机制：**
每个 Tool 通过 `RunnableConfig` 接收用户 JWT Token：
```python
@tool
def search_goods(keyword: str, config: RunnableConfig) -> str:
    token = config["configurable"]["user_token"]  # 从 config 取 token
    # 用 token 调 Java 接口，权限和真实用户一致
```

调用时注入：
```python
agent.astream_events(
    {"messages": [...]},
    config={"configurable": {"thread_id": "user_1", "user_token": "JWT..."}}
)
```

---

## 对话记忆

- 使用 `MemorySaver`（内存存储，进程内持久）
- `thread_id = user_{userId}`，每个用户独立隔离
- 清空接口：`DELETE /agent/history/{user_id}`，从 `checkpointer.storage` 中删除该用户所有 checkpoint

---

## API 接口

### POST /agent/chat
发起对话，SSE 流式返回

```json
// 请求
{ "message": "帮我搜索手机", "user_id": 1, "token": "用户JWT" }

// 响应（text/event-stream）
data: 好的
data: ，我来帮你搜索
data: ...
data: [DONE]
```

### DELETE /agent/history/{user_id}
清空指定用户的对话上下文（同时清前端 localStorage）

### GET /health
健康检查，返回 `{"status": "ok"}`

---

## 后续可扩展方向

### 1. 意图分类路由（中期）
```
__start__ → intent_node → search_subgraph
                        → order_subgraph
                        → cart_subgraph
```
按意图路由到专属子图，每个子图有独立 prompt 和工具集，提升准确率。

### 2. Human-in-the-loop（中期）
对写操作（加购物车、取消订单）加确认节点，避免误操作：
```
agent → confirm_node（暂停等用户确认）→ execute_tool
```
参考：deer-flow Issue #1425（LangGraph checkpoint 传播机制）

### 3. Supervisor 多 Agent（高级）
```
supervisor → planner → executor_1（并行）
                     → executor_2（并行）
          → summarizer
```
适合复杂多步骤任务，如"帮我买3件最便宜的运动装备"。

### 4. 持久化存储（生产级）
将 `MemorySaver` 换成 `PostgresSaver` 或 `RedisSaver`，实现跨进程/跨重启的记忆持久化。

---

## 关键工程决策

| 决策 | 选择 | 原因 |
|------|------|------|
| Agent 框架 | LangGraph `create_react_agent` | 快速启动，结构清晰，后续可替换为自定义 StateGraph |
| LLM | DeepSeek-chat（via OpenAI 兼容接口） | 成本低，中文效果好，支持 Function Calling |
| Token 传递 | `RunnableConfig["configurable"]` | LangGraph 标准模式，线程安全，不污染全局状态 |
| 记忆存储 | `MemorySaver` | 开发阶段足够，生产替换为持久化方案 |
| 跨域 | FastAPI `CORSMiddleware allow_origins=["*"]` | 开发环境，生产应限定具体域名 |
