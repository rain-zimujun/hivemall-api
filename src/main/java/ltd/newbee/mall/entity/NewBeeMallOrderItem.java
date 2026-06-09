/**
 * 严肃声明：
 * 开源版本请务必保留此注释头信息，若删除我方将保留所有法律责任追究！
 * 本软件已申请软件著作权，受国家版权局知识产权以及国家计算机软件著作权保护！
 * 可正常分享和学习源码，不得用于违法犯罪活动，违者必究！
 * Copyright (c) 2019-2021 十三 all rights reserved.
 * 版权所有，侵权必究！
 */
package ltd.newbee.mall.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;

/**
 * 订单商品项实体类
 */
@Data
public class NewBeeMallOrderItem {
    /** 订单项id */
    private Long orderItemId;

    /** 订单id */
    private Long orderId;

    /** 商品id */
    private Long goodsId;

    /** 商品名称（下单时的快照） */
    private String goodsName;

    /** 商品主图（下单时的快照） */
    private String goodsCoverImg;

    /** 商品实际售价（单位：元） */
    private BigDecimal sellingPrice;

    /** 商品数量 */
    private Integer goodsCount;

    /** 创建时间 */
    private Date createTime;
}
