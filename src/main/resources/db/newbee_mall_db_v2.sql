-- ============================================================================
-- NewBee Mall 数据库建表脚本
-- 数据库名称: newbee_mall_db_v2
-- 字符集: utf8mb4 / utf8mb4_general_ci
-- 引擎: InnoDB
-- ============================================================================

CREATE DATABASE IF NOT EXISTS `newbee_mall_db_v2`
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_general_ci;

USE `newbee_mall_db_v2`;

-- ----------------------------------------------------------------------------
-- 1. 后台管理员表
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS `tb_newbee_mall_admin_user`;
CREATE TABLE `tb_newbee_mall_admin_user` (
    `admin_user_id`   BIGINT       NOT NULL AUTO_INCREMENT COMMENT '管理员id',
    `login_user_name` VARCHAR(32)  NOT NULL                COMMENT '管理员登录名称',
    `login_password`  VARCHAR(128) NOT NULL                COMMENT '管理员登录密码',
    `nick_name`       VARCHAR(50)  NOT NULL                COMMENT '管理员显示昵称',
    `locked`          TINYINT      NOT NULL DEFAULT 0      COMMENT '是否锁定 0=未锁定 1=锁定',
    PRIMARY KEY (`admin_user_id`) USING BTREE,
    UNIQUE KEY `uk_login_user_name` (`login_user_name`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='后台管理员表';

-- ----------------------------------------------------------------------------
-- 2. 后台管理员Token表
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS `tb_newbee_mall_admin_user_token`;
CREATE TABLE `tb_newbee_mall_admin_user_token` (
    `admin_user_id` BIGINT       NOT NULL                COMMENT '管理员id',
    `token`         VARCHAR(256) NOT NULL                COMMENT 'token值',
    `update_time`   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
    `expire_time`   TIMESTAMP    NOT NULL                COMMENT 'token过期时间',
    PRIMARY KEY (`admin_user_id`) USING BTREE,
    UNIQUE KEY `uk_token` (`token`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='后台管理员Token表';

-- ----------------------------------------------------------------------------
-- 3. 轮播图表
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS `tb_newbee_mall_carousel`;
CREATE TABLE `tb_newbee_mall_carousel` (
    `carousel_id`   INT          NOT NULL AUTO_INCREMENT  COMMENT '轮播图id',
    `carousel_url`  VARCHAR(200) NOT NULL                 COMMENT '轮播图路径',
    `redirect_url`  VARCHAR(200) DEFAULT '##'             COMMENT '点击后的跳转地址(默认不跳转)',
    `carousel_rank` INT          NOT NULL DEFAULT 0       COMMENT '排序值(越大越靠前)',
    `is_deleted`    TINYINT      NOT NULL DEFAULT 0       COMMENT '删除标识 0=未删除 1=已删除',
    `create_time`   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `create_user`   INT          NOT NULL DEFAULT 0       COMMENT '创建者id',
    `update_time`   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
    `update_user`   INT          NOT NULL DEFAULT 0       COMMENT '修改者id',
    PRIMARY KEY (`carousel_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='轮播图表';

-- ----------------------------------------------------------------------------
-- 4. 商品分类表
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS `tb_newbee_mall_goods_category`;
CREATE TABLE `tb_newbee_mall_goods_category` (
    `category_id`    BIGINT      NOT NULL AUTO_INCREMENT  COMMENT '分类id',
    `category_level` TINYINT     NOT NULL DEFAULT 0       COMMENT '分类级别 1=一级 2=二级 3=三级',
    `parent_id`      BIGINT      NOT NULL DEFAULT 0       COMMENT '父分类id',
    `category_name`  VARCHAR(50) NOT NULL                 COMMENT '分类名称',
    `category_rank`  INT         NOT NULL DEFAULT 0       COMMENT '排序值(越大越靠前)',
    `is_deleted`     TINYINT     NOT NULL DEFAULT 0       COMMENT '删除标识 0=未删除 1=已删除',
    `create_time`    TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `create_user`    INT         NOT NULL DEFAULT 0       COMMENT '创建者id',
    `update_time`    TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
    `update_user`    INT         NOT NULL DEFAULT 0       COMMENT '修改者id',
    PRIMARY KEY (`category_id`) USING BTREE,
    INDEX `idx_parent_id` (`parent_id`) USING BTREE,
    INDEX `idx_category_level` (`category_level`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品分类表';

-- ----------------------------------------------------------------------------
-- 5. 首页配置表
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS `tb_newbee_mall_index_config`;
CREATE TABLE `tb_newbee_mall_index_config` (
    `config_id`    BIGINT       NOT NULL AUTO_INCREMENT COMMENT '首页配置项id',
    `config_name`  VARCHAR(50)  NOT NULL                COMMENT '配置项名称',
    `config_type`  TINYINT      NOT NULL DEFAULT 0      COMMENT '配置项类型 1=搜索框热搜 2=搜索下拉框热搜 3=热销商品 4=新品上线 5=为你推荐',
    `goods_id`     BIGINT       NOT NULL DEFAULT 0      COMMENT '商品id',
    `redirect_url` VARCHAR(200) DEFAULT '##'            COMMENT '点击后的跳转地址(默认不跳转)',
    `config_rank`  INT          NOT NULL DEFAULT 0      COMMENT '排序值(越大越靠前)',
    `is_deleted`   TINYINT      NOT NULL DEFAULT 0      COMMENT '删除标识 0=未删除 1=已删除',
    `create_time`  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `create_user`  INT          NOT NULL DEFAULT 0      COMMENT '创建者id',
    `update_time`  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
    `update_user`  INT          NOT NULL DEFAULT 0      COMMENT '修改者id',
    PRIMARY KEY (`config_id`) USING BTREE,
    INDEX `idx_config_type` (`config_type`) USING BTREE,
    INDEX `idx_goods_id` (`goods_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='首页配置表';

-- ----------------------------------------------------------------------------
-- 6. 商城用户表
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS `tb_newbee_mall_user`;
CREATE TABLE `tb_newbee_mall_user` (
    `user_id`       BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户id',
    `nick_name`     VARCHAR(50)  NOT NULL                COMMENT '用户昵称',
    `login_name`    VARCHAR(32)  NOT NULL                COMMENT '登录名称(默认为手机号)',
    `password_md5`  VARCHAR(64)  NOT NULL                COMMENT 'MD5加密后的密码',
    `introduce_sign` VARCHAR(100) DEFAULT ''             COMMENT '个性签名',
    `is_deleted`    TINYINT      NOT NULL DEFAULT 0      COMMENT '删除标识 0=未删除 1=已删除',
    `locked_flag`   TINYINT      NOT NULL DEFAULT 0      COMMENT '锁定标识 0=未锁定 1=已锁定',
    `create_time`   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '注册时间',
    PRIMARY KEY (`user_id`) USING BTREE,
    UNIQUE KEY `uk_login_name` (`login_name`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商城用户表';

-- ----------------------------------------------------------------------------
-- 7. 用户收货地址表
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS `tb_newbee_mall_user_address`;
CREATE TABLE `tb_newbee_mall_user_address` (
    `address_id`     BIGINT       NOT NULL AUTO_INCREMENT COMMENT '地址id',
    `user_id`        BIGINT       NOT NULL                COMMENT '用户主键id',
    `user_name`      VARCHAR(30)  NOT NULL                COMMENT '收货人姓名',
    `user_phone`     VARCHAR(11)  NOT NULL                COMMENT '收货人手机号',
    `default_flag`   TINYINT      NOT NULL DEFAULT 0      COMMENT '是否为默认地址 0=非默认 1=默认',
    `province_name`  VARCHAR(12)  NOT NULL                COMMENT '省',
    `city_name`      VARCHAR(12)  NOT NULL                COMMENT '城',
    `region_name`    VARCHAR(12)  NOT NULL                COMMENT '区',
    `detail_address` VARCHAR(100) NOT NULL                COMMENT '收件详细地址(街道/楼宇等)',
    `is_deleted`     TINYINT      NOT NULL DEFAULT 0      COMMENT '删除标识 0=未删除 1=已删除',
    `create_time`    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '添加时间',
    `update_time`    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
    PRIMARY KEY (`address_id`) USING BTREE,
    INDEX `idx_user_id` (`user_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户收货地址表';

-- ----------------------------------------------------------------------------
-- 8. 商城用户Token表
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS `tb_newbee_mall_user_token`;
CREATE TABLE `tb_newbee_mall_user_token` (
    `user_id`     BIGINT       NOT NULL                COMMENT '用户id',
    `token`       VARCHAR(256) NOT NULL                COMMENT 'token值',
    `update_time` TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
    `expire_time` TIMESTAMP    NOT NULL                COMMENT 'token过期时间',
    PRIMARY KEY (`user_id`) USING BTREE,
    UNIQUE KEY `uk_token` (`token`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商城用户Token表';

-- ----------------------------------------------------------------------------
-- 9. 商品信息表
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS `tb_newbee_mall_goods_info`;
CREATE TABLE `tb_newbee_mall_goods_info` (
    `goods_id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '商品id',
    `goods_name`          VARCHAR(200) NOT NULL                COMMENT '商品名称',
    `goods_intro`         VARCHAR(200) NOT NULL                COMMENT '商品简介',
    `goods_category_id`   BIGINT       NOT NULL DEFAULT 0      COMMENT '商品分类id',
    `goods_cover_img`     VARCHAR(200) NOT NULL                COMMENT '商品主图',
    `goods_carousel`      VARCHAR(500) NOT NULL                COMMENT '商品轮播图(逗号分隔)',
    `original_price`      DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT '商品原价(单位:元)',
    `selling_price`       DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT '商品实际售价(单位:元)',
    `stock_num`           INT          NOT NULL DEFAULT 0      COMMENT '商品库存数量',
    `tag`                 VARCHAR(20)  DEFAULT ''              COMMENT '商品标签',
    `goods_sell_status`   TINYINT      NOT NULL DEFAULT 0      COMMENT '商品上架状态 0=上架 1=下架',
    `create_user`         INT          NOT NULL DEFAULT 0      COMMENT '创建者id',
    `create_time`         TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_user`         INT          NOT NULL DEFAULT 0      COMMENT '修改者id',
    `update_time`         TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
    `goods_detail_content` LONGTEXT    NULL                    COMMENT '商品详情内容',
    PRIMARY KEY (`goods_id`) USING BTREE,
    INDEX `idx_goods_category_id` (`goods_category_id`) USING BTREE,
    INDEX `idx_goods_sell_status` (`goods_sell_status`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='商品信息表';

-- ----------------------------------------------------------------------------
-- 10. 订单表
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS `tb_newbee_mall_order`;
CREATE TABLE `tb_newbee_mall_order` (
    `order_id`     BIGINT       NOT NULL AUTO_INCREMENT COMMENT '订单id',
    `order_no`     VARCHAR(32)  NOT NULL                COMMENT '订单号',
    `user_id`      BIGINT       NOT NULL DEFAULT 0      COMMENT '用户id',
    `total_price`  DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT '订单总价(单位:元)',
    `pay_status`   TINYINT      NOT NULL DEFAULT 0      COMMENT '支付状态 0=支付中 1=支付成功 -1=支付失败',
    `pay_type`     TINYINT      NOT NULL DEFAULT 0      COMMENT '支付方式 0=无 1=支付宝 2=微信支付',
    `pay_time`     TIMESTAMP    NULL                    COMMENT '支付时间',
    `order_status` TINYINT      NOT NULL DEFAULT 0      COMMENT '订单状态 0=待支付 1=已支付 2=配货完成 3=出库成功 4=交易成功 -1=手动关闭 -2=超时关闭 -3=商家关闭',
    `extra_info`   VARCHAR(200) DEFAULT ''              COMMENT '订单备注',
    `is_deleted`   TINYINT      NOT NULL DEFAULT 0      COMMENT '删除标识 0=未删除 1=已删除',
    `create_time`  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
    PRIMARY KEY (`order_id`) USING BTREE,
    UNIQUE KEY `uk_order_no` (`order_no`) USING BTREE,
    INDEX `idx_user_id` (`user_id`) USING BTREE,
    INDEX `idx_order_status` (`order_status`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单表';

-- ----------------------------------------------------------------------------
-- 11. 订单收货地址表
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS `tb_newbee_mall_order_address`;
CREATE TABLE `tb_newbee_mall_order_address` (
    `order_id`       BIGINT       NOT NULL           COMMENT '订单id',
    `user_name`      VARCHAR(30)  NOT NULL           COMMENT '收货人姓名',
    `user_phone`     VARCHAR(11)  NOT NULL           COMMENT '收货人手机号',
    `province_name`  VARCHAR(12)  NOT NULL           COMMENT '省',
    `city_name`      VARCHAR(12)  NOT NULL           COMMENT '城',
    `region_name`    VARCHAR(12)  NOT NULL           COMMENT '区',
    `detail_address` VARCHAR(100) NOT NULL           COMMENT '收件详细地址(街道/楼宇等)',
    PRIMARY KEY (`order_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单收货地址表';

-- ----------------------------------------------------------------------------
-- 12. 订单商品项表
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS `tb_newbee_mall_order_item`;
CREATE TABLE `tb_newbee_mall_order_item` (
    `order_item_id`  BIGINT       NOT NULL AUTO_INCREMENT COMMENT '订单项id',
    `order_id`       BIGINT       NOT NULL DEFAULT 0      COMMENT '订单id',
    `goods_id`       BIGINT       NOT NULL DEFAULT 0      COMMENT '商品id',
    `goods_name`     VARCHAR(200) NOT NULL                COMMENT '商品名称(快照)',
    `goods_cover_img` VARCHAR(200) NOT NULL               COMMENT '商品主图(快照)',
    `selling_price`  DECIMAL(10,2) NOT NULL DEFAULT 0.00 COMMENT '商品实际售价(单位:元)',
    `goods_count`    INT          NOT NULL DEFAULT 0      COMMENT '数量',
    `create_time`    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (`order_item_id`) USING BTREE,
    INDEX `idx_order_id` (`order_id`) USING BTREE,
    INDEX `idx_goods_id` (`goods_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单商品项表';

-- ----------------------------------------------------------------------------
-- 13. 购物车表
-- ----------------------------------------------------------------------------
DROP TABLE IF EXISTS `tb_newbee_mall_shopping_cart_item`;
CREATE TABLE `tb_newbee_mall_shopping_cart_item` (
    `cart_item_id` BIGINT    NOT NULL AUTO_INCREMENT COMMENT '购物车项id',
    `user_id`      BIGINT    NOT NULL                COMMENT '用户id',
    `goods_id`     BIGINT    NOT NULL                COMMENT '商品id',
    `goods_count`  INT       NOT NULL DEFAULT 0      COMMENT '商品数量',
    `is_deleted`   TINYINT   NOT NULL DEFAULT 0      COMMENT '删除标识 0=未删除 1=已删除',
    `create_time`  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time`  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '修改时间',
    PRIMARY KEY (`cart_item_id`) USING BTREE,
    INDEX `idx_user_id` (`user_id`) USING BTREE,
    INDEX `idx_goods_id` (`goods_id`) USING BTREE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='购物车表';


-- ============================================================================
-- 初始数据
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 后台管理员 (密码为 MD5("123456") = e10adc3949ba59abbe56e057f20f883e)
-- ----------------------------------------------------------------------------
INSERT INTO `tb_newbee_mall_admin_user` (`login_user_name`, `login_password`, `nick_name`, `locked`)
VALUES ('admin', 'e10adc3949ba59abbe56e057f20f883e', '系统管理员', 0);

-- ----------------------------------------------------------------------------
-- 商品分类 (三级分类结构)
-- ----------------------------------------------------------------------------
-- 一级分类
INSERT INTO `tb_newbee_mall_goods_category` (`category_level`, `parent_id`, `category_name`, `category_rank`, `is_deleted`, `create_user`, `update_user`)
VALUES (1, 0, '家电',         1, 0, 1, 1),
       (1, 0, '手机数码',     2, 0, 1, 1),
       (1, 0, '服装',         3, 0, 1, 1),
       (1, 0, '食品饮料',     4, 0, 1, 1);

-- 二级分类 (parent_id 指向一级分类)
INSERT INTO `tb_newbee_mall_goods_category` (`category_level`, `parent_id`, `category_name`, `category_rank`, `is_deleted`, `create_user`, `update_user`)
VALUES (2, 1, '冰箱',    1, 0, 1, 1),   -- id=5, 家电 > 冰箱
       (2, 1, '洗衣机',  2, 0, 1, 1),   -- id=6
       (2, 1, '空调',    3, 0, 1, 1),   -- id=7
       (2, 2, '手机',    1, 0, 1, 1),   -- id=8, 手机数码 > 手机
       (2, 2, '电脑',    2, 0, 1, 1),   -- id=9
       (2, 2, '耳机',    3, 0, 1, 1),   -- id=10
       (2, 3, '男装',    1, 0, 1, 1),   -- id=11, 服装 > 男装
       (2, 3, '女装',    2, 0, 1, 1),   -- id=12
       (2, 3, '童装',    3, 0, 1, 1),   -- id=13
       (2, 4, '饮料',    1, 0, 1, 1),   -- id=14, 食品饮料 > 饮料
       (2, 4, '零食',    2, 0, 1, 1);   -- id=15

-- 三级分类 (parent_id 指向二级分类)
INSERT INTO `tb_newbee_mall_goods_category` (`category_level`, `parent_id`, `category_name`, `category_rank`, `is_deleted`, `create_user`, `update_user`)
VALUES (3, 5,  '双门冰箱',   1, 0, 1, 1),   -- id=16
       (3, 5,  '三门冰箱',   2, 0, 1, 1),   -- id=17
       (3, 5,  '对开门冰箱', 3, 0, 1, 1),   -- id=18
       (3, 8,  '智能手机',   1, 0, 1, 1),   -- id=19
       (3, 8,  '功能手机',   2, 0, 1, 1),   -- id=20
       (3, 11, 'T恤',        1, 0, 1, 1),   -- id=21
       (3, 11, '衬衫',       2, 0, 1, 1),   -- id=22
       (3, 11, '裤装',       3, 0, 1, 1),   -- id=23
       (3, 14, '碳酸饮料',   1, 0, 1, 1),   -- id=24
       (3, 14, '果汁',       2, 0, 1, 1),   -- id=25
       (3, 14, '茶饮',       3, 0, 1, 1);   -- id=26

-- ----------------------------------------------------------------------------
-- 商品 (价格以分为单位)
-- ----------------------------------------------------------------------------
INSERT INTO `tb_newbee_mall_goods_info` (`goods_name`, `goods_intro`, `goods_category_id`, `goods_cover_img`, `goods_carousel`,
    `original_price`, `selling_price`, `stock_num`, `tag`, `goods_sell_status`, `create_user`, `update_user`,
    `goods_detail_content`)
VALUES
('Apple iPhone 14 Pro Max 256GB 深空黑色',
 '搭载A16仿生芯片，Pro级摄像系统',
 19,
 'https://picsum.photos/seed/goods1/400/400',
 'https://picsum.photos/seed/goods1a/400/400,https://picsum.photos/seed/goods1b/400/400',
 9999.00, 8999.00, 100, '热销', 0, 1, 1,
 '<p>Apple iPhone 14 Pro Max 256GB 深空黑色</p><p>A16仿生芯片｜Pro级摄像系统｜超瓷晶面板</p>'),

('小米13 Ultra 512GB 白色',
 '徕卡光学镜头，专业影像旗舰',
 19,
 'https://picsum.photos/seed/goods2/400/400',
 'https://picsum.photos/seed/goods2a/400/400,https://picsum.photos/seed/goods2b/400/400',
 5999.00, 5499.00, 200, '新品', 0, 1, 1,
 '<p>小米13 Ultra 512GB 白色</p><p>徕卡光学镜头｜第二代骁龙8｜IP68防水</p>'),

('华为 Mate 60 Pro 512GB 雅丹黑',
 '卫星通信，玄武架构，鸿蒙4.0',
 19,
 'https://picsum.photos/seed/goods3/400/400',
 'https://picsum.photos/seed/goods3a/400/400,https://picsum.photos/seed/goods3b/400/400',
 6999.00, 6799.00, 150, '热销', 0, 1, 1,
 '<p>华为 Mate 60 Pro 512GB 雅丹黑</p><p>卫星通话｜玄武架构｜鸿蒙4.0操作系统</p>'),

('海尔 双门冰箱 BCD-180TMPS',
 '节能静音，小巧实用，适合租房/宿舍',
 16,
 'https://picsum.photos/seed/goods4/400/400',
 'https://picsum.photos/seed/goods4a/400/400,https://picsum.photos/seed/goods4b/400/400',
 1899.00, 1599.00, 80, '爆款', 0, 1, 1,
 '<p>海尔 双门冰箱 BCD-180TMPS</p><p>总容积180L｜一级能效｜低噪运行</p>'),

('西门子 对开门冰箱 KA92NV02TI',
 '德系品质，大容量对开门设计',
 18,
 'https://picsum.photos/seed/goods5/400/400',
 'https://picsum.photos/seed/goods5a/400/400,https://picsum.photos/seed/goods5b/400/400',
 4599.00, 4299.00, 40, '推荐', 0, 1, 1,
 '<p>西门子 对开门冰箱 KA92NV02TI</p><p>总容积610L｜风冷无霜｜独立双循环</p>'),

('男士纯棉圆领T恤 黑白两色',
 '100%纯棉，亲肤透气，基础百搭',
 21,
 'https://picsum.photos/seed/goods6/400/400',
 'https://picsum.photos/seed/goods6a/400/400,https://picsum.photos/seed/goods6b/400/400',
 79.99, 59.99, 500, '爆款', 0, 1, 1,
 '<p>男士纯棉圆领T恤</p><p>100%纯棉面料｜亲肤透气｜黑白两色可选</p>'),

('海飞丝去屑洗发露 400ml',
 '去屑止痒，清爽控油，全家适用',
 15,
 'https://picsum.photos/seed/goods7/400/400',
 'https://picsum.photos/seed/goods7a/400/400,https://picsum.photos/seed/goods7b/400/400',
 49.99, 39.99, 1000, '热卖', 0, 1, 1,
 '<p>海飞丝去屑洗发露 400ml</p><p>去屑止痒｜清爽控油｜薄荷舒爽</p>'),

('可口可乐 330ml*12罐装',
 '经典碳酸饮料，冰镇更佳',
 24,
 'https://picsum.photos/seed/goods8/400/400',
 'https://picsum.photos/seed/goods8a/400/400,https://picsum.photos/seed/goods8b/400/400',
 39.99, 32.99, 2000, '热卖', 0, 1, 1,
 '<p>可口可乐 330ml*12罐装</p><p>经典畅爽｜聚会必备｜冰镇口感更佳</p>');

-- ----------------------------------------------------------------------------
-- 商城用户 (密码为 MD5("123456") = e10adc3949ba59abbe56e057f20f883e)
-- ----------------------------------------------------------------------------
INSERT INTO `tb_newbee_mall_user` (`nick_name`, `login_name`, `password_md5`, `introduce_sign`)
VALUES ('小明', '13800138000', 'e10adc3949ba59abbe56e057f20f883e', '这个人很懒，什么都没留下~'),
       ('张三', '13900139000', 'e10adc3949ba59abbe56e057f20f883e', '新用户一枚');

-- ----------------------------------------------------------------------------
-- 用户收货地址
-- ----------------------------------------------------------------------------
INSERT INTO `tb_newbee_mall_user_address` (`user_id`, `user_name`, `user_phone`, `default_flag`, `province_name`, `city_name`, `region_name`, `detail_address`)
VALUES (1, '小明', '13800138000', 1, '广东省', '深圳市', '南山区', '科技南路100号XX大厦A座1201'),
       (1, '小明', '13800138000', 0, '广东省', '广州市', '天河区', '天河路230号XX广场B座501'),
       (2, '张三', '13900139000', 1, '北京市', '北京市', '朝阳区', '建国路88号XX中心1508');

-- ----------------------------------------------------------------------------
-- 轮播图配置
-- ----------------------------------------------------------------------------
INSERT INTO `tb_newbee_mall_carousel` (`carousel_url`, `redirect_url`, `carousel_rank`, `is_deleted`, `create_user`, `update_user`)
VALUES ('https://picsum.photos/seed/banner1/1440/400', '##', 1, 0, 1, 1),
       ('https://picsum.photos/seed/banner2/1440/400', '##', 2, 0, 1, 1),
       ('https://picsum.photos/seed/banner3/1440/400', '##', 3, 0, 1, 1);

-- ----------------------------------------------------------------------------
-- 首页配置 (对应 IndexConfigTypeEnum:
--   3=热销商品, 4=新品上线, 5=为你推荐, 1=搜索框热搜)
-- ----------------------------------------------------------------------------
-- 热销商品(3)
INSERT INTO `tb_newbee_mall_index_config` (`config_name`, `config_type`, `goods_id`, `config_rank`, `is_deleted`, `create_user`, `update_user`)
VALUES ('Apple iPhone 14 Pro Max',   3, 1, 5, 0, 1, 1),
       ('海尔 双门冰箱 BCD-180TMPS', 3, 4, 4, 0, 1, 1),
       ('男士纯棉圆领T恤',          3, 6, 3, 0, 1, 1);
-- 新品上线(4)
INSERT INTO `tb_newbee_mall_index_config` (`config_name`, `config_type`, `goods_id`, `config_rank`, `is_deleted`, `create_user`, `update_user`)
VALUES ('小米13 Ultra 512GB',        4, 2, 5, 0, 1, 1),
       ('华为 Mate 60 Pro',          4, 3, 4, 0, 1, 1);
-- 为你推荐(5)
INSERT INTO `tb_newbee_mall_index_config` (`config_name`, `config_type`, `goods_id`, `config_rank`, `is_deleted`, `create_user`, `update_user`)
VALUES ('西门子 对开门冰箱',         5, 5, 5, 0, 1, 1),
       ('海飞丝去屑洗发露 400ml',    5, 7, 4, 0, 1, 1),
       ('可口可乐 330ml*12罐装',     5, 8, 3, 0, 1, 1);
-- 搜索框热搜(1)
INSERT INTO `tb_newbee_mall_index_config` (`config_name`, `config_type`, `goods_id`, `config_rank`, `is_deleted`, `create_user`, `update_user`)
VALUES ('iPhone 14 Pro Max',         1, 1, 1, 0, 1, 1),
       ('小米13 Ultra',              1, 2, 2, 0, 1, 1),
       ('华为 Mate 60 Pro',          1, 3, 3, 0, 1, 1);

-- ----------------------------------------------------------------------------
-- 订单 (示例订单：用户小明已支付完成的一笔订单)
-- ----------------------------------------------------------------------------
INSERT INTO `tb_newbee_mall_order` (`order_no`, `user_id`, `total_price`, `pay_status`, `pay_type`, `pay_time`, `order_status`, `is_deleted`)
VALUES ('202606051234567890', 1, 9058.99, 1, 1, '2026-06-05 10:30:00', 4, 0);

-- ----------------------------------------------------------------------------
-- 订单收货地址
-- ----------------------------------------------------------------------------
INSERT INTO `tb_newbee_mall_order_address` (`order_id`, `user_name`, `user_phone`, `province_name`, `city_name`, `region_name`, `detail_address`)
VALUES (1, '小明', '13800138000', '广东省', '深圳市', '南山区', '科技南路100号XX大厦A座1201');

-- ----------------------------------------------------------------------------
-- 订单商品项
-- ----------------------------------------------------------------------------
INSERT INTO `tb_newbee_mall_order_item` (`order_id`, `goods_id`, `goods_name`, `goods_cover_img`, `selling_price`, `goods_count`)
VALUES (1, 1, 'Apple iPhone 14 Pro Max 256GB 深空黑色', 'https://picsum.photos/seed/goods1/400/400', 8999.00, 1),
       (1, 6, '男士纯棉圆领T恤 黑白两色',               'https://picsum.photos/seed/goods6/400/400', 59.99, 1);

-- ----------------------------------------------------------------------------
-- 购物车 (用户小明的购物车中有2件商品)
-- ----------------------------------------------------------------------------
INSERT INTO `tb_newbee_mall_shopping_cart_item` (`user_id`, `goods_id`, `goods_count`, `is_deleted`)
VALUES (1, 2, 1, 0),
       (1, 5, 1, 0);