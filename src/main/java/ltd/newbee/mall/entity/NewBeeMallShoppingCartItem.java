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

import java.util.Date;

/**
 * 购物车项实体类
 */
@Data
public class NewBeeMallShoppingCartItem {
    /** 购物车项id */
    private Long cartItemId;

    /** 用户id */
    private Long userId;

    /** 商品id */
    private Long goodsId;

    /** 商品数量 */
    private Integer goodsCount;

    /** 删除标识：0-未删除 1-已删除 */
    private Byte isDeleted;

    /** 创建时间 */
    private Date createTime;

    /** 修改时间 */
    private Date updateTime;
}
