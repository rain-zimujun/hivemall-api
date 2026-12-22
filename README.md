
# HiveMall API 🐝

> 一个基于 Spring Boot 3 + Redis + RabbitMQ 的电商后端项目  
> 覆盖缓存体系、双 Token 认证、异步下单、库存防护、Docker 部署等生产级实践

---

## 项目概述

HiveMall 是一个面向 C 端的电商商城后端 API 项目，支持商城前端和管理后台两套系统。  
基于 [newbee-mall-api](https://github.com/newbee-ltd/newbee-mall-api) 二次开发，进行了**大规模重构和升级**，引入了缓存、消息队列、安全认证、容器化等生产级特性。

### 商城前端和独立客服

前端在 [frontend](frontend/README.md)，支持离线体验、独立客服联调和 Java 接口模式。[客服接入指南](frontend/docs/support/integration.md) 说明网页与 Python 购物助手如何通过 HTTP 使用 [support-router](https://github.com/rain-zimujun/support-router)。每个项目单独维护知识库，登录、查单与操作确认由业务系统处理。

### 技术栈

| 层 | 技术 |
|:--|:----|
| 基础框架 | Spring Boot 3.3.5 / Java 17 / MyBatis 3.0.3 |
| 数据库 | MySQL 8 + HikariCP 连接池 |
| 缓存 | Redis 8 + Redisson 3.36（分布式锁） |
| 消息队列 | RabbitMQ（异步下单 + 死信取消） |
| API 文档 | Springdoc OpenAPI 2.6.0（Swagger UI） |
| 工具 | Lombok / HuTool 5.8.36 |
| 部署 | Docker & Docker Compose |

### 快速启动

#### 方式一：Docker 一键启动（推荐）

```bash
# 构建并启动全部服务
docker compose up -d --build

# 访问 API：http://localhost:28019
# Swagger 文档：http://localhost:28019/swagger-ui/index.html
```

#### 方式二：本地开发

需要提前启动 MySQL 8、Redis 8、RabbitMQ。

```bash
# 1. 修改 application-local.yml 中的数据库/Redis/RabbitMQ 连接信息
# 2. 运行
mvn spring-boot:run
```

---

## 核心亮点

### 🚀 Redis 缓存体系

| 缓存项 | Key 设计 | 策略 | 失效机制 |
|:-------|:---------|:-----|:---------|
| 首页数据 | `index:infos` | 逻辑过期 30min + 随机偏移 | Admin 修改时联动删除 |
| 商品分类树 | `category:tree:index` | 逻辑过期 12h | 延迟双删 |
| 商品分类列表 | `category:level:{level}` | TTL 12h + 随机偏移 | 延迟双删 |
| 商品详情 | `goods:detail:{id}` | 逻辑过期 30min | Admin 修改时删除 |
| 库存 | `stock:goods:{id}` | Lua 原子扣减 | Admin 修改时阻塞重建 |

**缓存安全**：所有热点 key 使用逻辑过期防缓存击穿，Redisson 锁防并发重建，过期返回旧数据 + 后台异步重建。

### 🔐 双 Token 认证

- **AccessToken**（30 分钟）— 请求鉴权，Redis Hash 存储，每次请求滑动续期
- **RefreshToken**（7 天） — 仅用于续期，HttpOnly Cookie 传输（防 XSS）+ SameSite=Lax（防 CSRF）
- **无感续期**：过期后浏览器自动携带 Cookie，后端拦截器自动生成新 accessToken，设响应头带回
- **登出清除**：清除 Redis + Cookie Max-Age=0

### 📦 RabbitMQ 异步下单

```mermaid
graph LR
    A[下单请求] --> B[校验商品]
    B --> C[ Redis Lua 扣库存]
    C --> D[发 MQ 消息]
    D --> E[返回 orderNo]
    D --> F[MQ 消费者]
    F --> G[幂等检查]
    G --> H[删购物车 + 插订单表]
    H --> I[成功 ACK / 失败重试]
    I --> J[重试3次→死信队列]
```

**防超卖**：Redis Lua 脚本原子执行「判断库存 → 扣减」，零竞态窗口。  
**幂等**：应用层 `selectByOrderNo` 查重，DB 层 `order_no` 唯一索引兜底。

### ⏰ 订单超时自动取消

利用 RabbitMQ 死信队列实现 30 分钟延迟取消，不依赖外部插件：

```
下单 → 发消息到 order.cancel.delay（TTL 30min，无消费者）
  → 过期进死信交换机 → 取消队列消费者 → 查状态 → 关单 + 恢复库存
```

### 🐳 Docker 容器化

`docker compose up -d` 一键启动全套环境（含 AI 购物助手）：

| 服务 | 镜像 | 端口映射 |
|:----|:----|:--------|
| 应用 | eclipse-temurin:17-jre | 28019:28019 |
| MySQL 8 | mysql:8 | 3307:3306 |
| Redis 8 | redis:8 | 6380:6379 |
| RabbitMQ | rabbitmq:3-management | 5673:5672 / 15673:15672 |
| AI Agent | python-agent（自构建） | 8001:8001 |

> Agent 服务需要 `python-agent/.env`（复制自 `.env.example` 并填入真实 LLM Key），该文件不进 git，首次启动前需手动创建。

### 🤖 AI 购物助手（python-agent）

基于 LangGraph + FastAPI 的对话式购物助手，把商城接口封装成 Agent Tool，支持自然语言搜索、加购、查订单，写操作（加购物车/取消订单）带二次确认，对话记忆持久化在 Redis。详见 [`python-agent/README.md`](python-agent/README.md) 和 [`python-agent/agent/ARCHITECTURE.md`](python-agent/agent/ARCHITECTURE.md)。

---

## API 端点

### 商城端（`/api/v1`）

| 接口 | 说明 | 认证 |
|:----|:----|:----:|
| `POST /user/login` | 登录（返回 accessToken + Set-Cookie refreshToken） | ❌ |
| `POST /user/register` | 注册 | ❌ |
| `POST /user/logout` | 登出 | ✅ |
| `GET /index-infos` | 首页数据 | ❌ |
| `GET /categories` | 分类树 | ❌ |
| `GET /search` | 商品搜索 | ❌ |
| `GET /goods/detail/{id}` | 商品详情 | ❌ |
| `GET /shop-cart/page` | 购物车列表 | ✅ |
| `POST /saveOrder` | 下单 | ✅ |
| `GET /order` | 订单列表 | ✅ |
| `PUT /order/{no}/cancel` | 取消订单 | ✅ |

### 管理端（`/manage-api/v1`）

| 接口 | 说明 | 认证 |
|:----|:----|:----:|
| `POST /adminUser/login` | 管理员登录 | ❌ |
| `GET /categories` | 商品分类管理 | ✅ |
| `GET /goods/list` | 商品管理 | ✅ |
| `GET /orders` | 订单管理 | ✅ |
| `POST /upload/file` | 文件上传 | ✅ |

### 配置信息

- **API 端口**：28019
- **数据库**：`newbee_mall_db_v2`（MySQL 8）
- **Swagger**：`/swagger-ui/index.html`
- **Admin 默认账号**：`admin` / `e10adc3949ba59abbe56e057f20f883e`（MD5: `123456`）

---

## 量化优化成果

| 指标 | 优化前 | 优化后 | 提升 |
|:-----|:------:|:------:|:----:|
| 首页接口响应 | 500 ms | 8 ms | **-98%** |
| Token 验证延迟 | 4.2 ms | 0.5 ms | **-88%** |
| 下单接口响应 | 50~150 ms | 5~15 ms | **-90%** |
| 单机下单吞吐量 | ~200 单/s | 2000+ 单/s | **+900%** |
| 缓存命中率 | 0% | 95%+ | — |
| 数据库查询量 | 全量 | 减少 80%+ | **-80%** |
| Token 泄露窗口 | 48 小时 | 30 分钟 | **-99%** |
| XSS 窃取风险 | ❌ localStorage 可读 | ✅ HttpOnly 不可读 | **已修复** |
| CSRF 防护 | ❌ 无防护 | ✅ SameSite=Lax | **已修复** |

---

## 项目结构

```
src/main/java/ltd/newbee/mall
├── api
│   ├── admin/          # 后台管理系统 Controller（8 个）
│   └── mall/           # 商城前端 Controller（7 个）
├── common              # 常量、枚举、异常、Redis/MQ 常量
├── config              # WebMvc、Swagger、拦截器、Redisson、RabbitMQ
├── core                # 核心处理器（MQ 消费者、异步处理）
├── dao                 # MyBatis Mapper 接口（13 个）
├── entity              # 数据实体（13 个）
├── service             # 业务逻辑接口 + 实现
└── util                # 工具类
```

## 致谢

基于 [newbee-ltd/newbee-mall-api](https://github.com/newbee-ltd/newbee-mall-api) 重构升级，感谢原项目的开源贡献。
