# HiveMall 商城 API

HiveMall 的 Java 后端为顾客和管理员提供两组 HTTP 接口。顾客可以浏览商品、管理购物车和提交订单，管理员可以维护商品、配置首页、处理配货和出库。

[项目总览](https://github.com/rain-zimujun/HiveMall) · [快速启动](#快速启动) · [接口速查](#接口速查) · [商城前端](https://github.com/rain-zimujun/hivemall-web) · [智能客服](https://github.com/rain-zimujun/support-router)

## 从下单到出库

顾客从下单结果拿到订单号，管理员从后台订单列表取得内部 ID。查询同一笔订单时，两端使用的标识和权限各不相同。

| 顾客端 | 管理端 |
| --- | --- |
| 订单号 `orderNo` | 内部 ID `orderId` |
| 查看状态、取消订单、确认收货 | 配货、出库、商家关单 |

### 顾客提交订单

结算时将收货地址 ID 和选中的购物项 ID 提交给 `POST /api/v1/saveOrder`。服务返回 `orderNo`，订单数据由消息消费者异步写入。若首次查询暂时没有结果，先用 `GET /api/v1/order/{orderNo}` 复查，避免重复提交。

![Swagger UI 中的顾客订单接口，包括生成订单、查看详情、取消和确认收货](docs/screenshots/customer-orders.png)

### 管理员处理订单

管理员登录后通过 `GET /manage-api/v1/orders` 查看列表，再用 `GET /manage-api/v1/orders/{orderId}` 查询详情。配货完成、出库和关单接口均接收 `ids` 数组，里面填订单的内部 ID。

![Swagger UI 中的管理端订单接口，包括查询订单、配货完成、出库和商家关单](docs/screenshots/admin-orders.png)

以上截图来自本服务的 Swagger UI。项目基于 [newbee-mall-api](https://github.com/newbee-ltd/newbee-mall-api) 开发，接口分组保留了原项目名称。

## 快速启动

使用 Docker Compose 在独立的本地开发环境启动 API、MySQL、Redis 和 RabbitMQ。

```sh
docker compose up -d --build
docker compose ps
```

首次启动会向空的 MySQL 数据卷导入[示例数据](src/main/resources/newbee_mall_db_v2_schema.sql)。服务就绪后打开 [Swagger UI](http://localhost:28019/swagger-ui/index.html)，展开 `GET /api/v1/categories`，点击 **Try it out** 和 **Execute**。无需登录即可查看三级分类，也可以直接请求[分类接口](http://localhost:28019/api/v1/categories)。

<details>
<summary>查看分类接口的实际返回结果</summary>

`resultCode` 为 `200` 表示业务成功。展开 `data` 中的一级分类，可以看到下级分类和商品分类 ID。

![Swagger UI 展示分类接口的成功响应，包含家电、数码、手机及下级类目](docs/screenshots/categories-response.png)

</details>

| 本机服务 | 默认端口 | 说明 |
| --- | --- | --- |
| 商城 API | `28019` | [OpenAPI JSON](http://localhost:28019/v3/api-docs) |
| MySQL 8 | `3307` | 数据库 `newbee_mall_db_v2` |
| Redis 8 | `6380` | 登录会话、商品缓存和库存 |
| RabbitMQ | `5673`、`15673` | AMQP 和[管理控制台](http://localhost:15673) |

用 `docker compose logs -f app` 查看启动日志。结束时运行 `docker compose down`，保留数据库卷。Compose 提供的是本地示例配置，上线前请替换默认凭据并限制端口访问。

<details>
<summary>使用 JDK 17 和 Maven 3.9 本地开发</summary>

1. 启动 MySQL 8、Redis 和 RabbitMQ。创建空库 `newbee_mall_db_v2`，使用 UTF-8 导入[初始化脚本](src/main/resources/newbee_mall_db_v2_schema.sql)。**脚本会删除并重建同名表，请勿在已有业务库执行。**
2. 参考 [application.yml](src/main/resources/application.yml)，在被 Git 忽略的 `src/main/resources/application-local.yml` 中覆盖连接参数。若复用 Compose 的中间件，请使用上表的宿主机端口，并确认 RabbitMQ 虚拟主机为 `/hivemall`。
3. 在仓库根目录运行 `mvn spring-boot:run`。本地 Java 进程和 Compose 的 `app` 默认占用同一端口，只需启动一个。

导入完整的初始数据后，应有 13 张商城表、575 件商品和 102 个分类。可以用以下查询核对。

```sql
SELECT COUNT(*) AS mall_tables FROM information_schema.tables
WHERE table_schema = DATABASE() AND table_name LIKE 'tb_newbee_mall_%';
SELECT COUNT(*) AS goods FROM tb_newbee_mall_goods_info;
SELECT COUNT(*) AS categories FROM tb_newbee_mall_goods_category;
```

Maven 构建时会解压 `src/main/resources/upload.zip` 中的示例图片。`/goods-img/` 和 `/upload/` 优先读取工作目录的 `upload/`，再读取包内资源。部署时请持久化上传目录。

</details>

## 接口速查

收到响应后检查业务字段 `resultCode`。登录后取 `data.accessToken`，后续请求通过 `token` 请求头携带。浏览器管理 `refreshToken` Cookie，收到 `X-Access-Token` 响应头时更新访问令牌。

**顾客端**使用 `/api/v1` 前缀。

- 公开浏览商品首页和分类树用 `GET /index-infos` 和 `GET /categories`。
- 注册和登录用 `POST /user/register` 和 `POST /user/login`。
- 商品搜索 `GET /search` 和详情 `GET /goods/detail/{goodsId}` 需要登录，未登录时会返回业务码 `416`。
- 登录后，可用 `GET /shop-cart/page` 和 `GET /address` 查看购物车与收货地址。

**管理端**使用 `/manage-api/v1` 前缀。

- 使用 `POST /adminUser/login` 登录，再用 `GET /adminUser/profile` 读取当前管理员资料。
- 使用 `GET /goods/list` 查询商品，`POST /upload/file` 上传文件。

> `GET /api/v1/paySuccess` 是开发用模拟支付回调，不能用于真实收款，生产环境应限制访问。

## 后端实现

服务使用 Java 17、Spring Boot 3.3、MyBatis 和 MySQL。下面几个入口可以沿着一次请求阅读代码。

| 功能 | 处理方式 | 代码入口 |
| --- | --- | --- |
| 登录续期 | Redis 管理登录状态。访问令牌有效期为 30 分钟，刷新令牌为 7 天 | [刷新拦截器](src/main/java/ltd/newbee/mall/config/interceptor/RefreshTokenInterceptor.java) |
| 首页与分类 | 缓存首页推荐及分类树，首页通过逻辑过期和后台重建更新 | [首页接口](src/main/java/ltd/newbee/mall/api/mall/NewBeeMallIndexAPI.java) · [分类服务](src/main/java/ltd/newbee/mall/service/impl/NewBeeMallCategoryServiceImpl.java) |
| 库存与下单 | 校验地址、购物项和商品状态，逐项用 Redis Lua 检查并扣减库存，再发送订单消息 | [订单服务](src/main/java/ltd/newbee/mall/service/impl/NewBeeMallOrderServiceImpl.java) · [库存脚本](src/main/resources/lua/stock_decrement.lua) |
| 异步写入与超时关单 | 消费者按订单号查重，保存订单、地址及商品快照。延迟消息在 30 分钟后触发检查，仍待支付的订单会关闭并恢复库存 | [订单消费者](src/main/java/ltd/newbee/mall/core/OrderMQConsumer.java) · [队列配置](src/main/java/ltd/newbee/mall/config/RabbitMQConfig.java) |

网页和客服服务独立部署。语音管理页复用本服务的管理员认证，模型配置由[客服服务](https://github.com/rain-zimujun/support-router/blob/main/docs/voice.md)维护。

## 项目来源

基于 [newbee-ltd/newbee-mall-api](https://github.com/newbee-ltd/newbee-mall-api) 二次开发。感谢原作者和贡献者，使用与分发请参阅 [LICENSE](LICENSE) 和源码中的署名声明。
