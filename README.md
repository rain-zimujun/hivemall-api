# HiveMall API 🐝

> 一个基于 Spring Boot 3 + Redis + RabbitMQ 的电商后端项目  
> 覆盖缓存体系、双 Token 认证、异步下单、库存防护、Docker 部署等生产级实践

---

## 项目概述

HiveMall 是一个面向 C 端的电商商城后端 API 项目，支持商城前端和管理后台两套系统。  
基于 [newbee-mall-api](https://github.com/newbee-ltd/newbee-mall-api) 二次开发，进行了**大规模重构和升级**，引入了缓存、消息队列、安全认证、容器化等生产级特性。

本仓库只维护商城后端，可单独构建、启动和部署。网页端见 [hivemall-web](https://github.com/rain-zimujun/hivemall-web)，智能客服见 [support-router](https://github.com/rain-zimujun/support-router/tree/main/integrations/hivemall)。两个项目均通过 HTTP 接入商城。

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

使用 JDK 17 和 Maven 3.9，提前启动 MySQL 8、Redis 8 和 RabbitMQ。首次启动时，在空库 `newbee_mall_db_v2` 导入 [初始化脚本](src/main/resources/newbee_mall_db_v2_schema.sql)。该脚本会重建同名表，请勿在已有业务库执行。

可以用 IntelliJ IDEA 的数据库工具通过 MySQL JDBC 驱动执行完整脚本。首次导入后，在目标库验证下面三项。原始数据应为 13 张表、575 件商品、102 个分类。若数量不符，请先检查客户端是否完整执行了脚本。

```sql
SELECT COUNT(*) AS mall_tables FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_name LIKE 'tb_newbee_mall_%';
SELECT COUNT(*) AS goods FROM tb_newbee_mall_goods_info;
SELECT COUNT(*) AS categories FROM tb_newbee_mall_goods_category;
```

```bash
# 1. 在 src/main/resources/application-local.yml 中覆盖数据库、Redis 和 RabbitMQ 的连接信息
# 2. 运行
mvn spring-boot:run
```

Maven 构建时从 `src/main/resources/upload.zip` 提取示例商品图片。接口 `/goods-img/` 和 `/upload/` 优先读取工作目录下的 `upload/`，缺失时使用内置图片。生产环境需持久化上传目录。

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

`docker compose up -d --build` 从源码构建后端，并启动下列本地开发服务。

| 服务 | 镜像 | 端口映射 |
|:----|:----|:--------|
| 应用 | eclipse-temurin:17-jre | 28019:28019 |
| MySQL 8 | mysql:8 | 3307:3306 |
| Redis 8 | redis:8 | 6380:6379 |
| RabbitMQ | rabbitmq:3-management | 5673:5672 / 15673:15672 |

Compose 中的数据库和消息队列使用本机开发示例配置。部署前请更换凭据，按需限制端口访问。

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
