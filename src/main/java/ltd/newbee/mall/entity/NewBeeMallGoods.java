/**
 * 严肃声明：
 * 开源版本请务必保留此注释头信息，若删除我方将保留所有法律责任追究！
 * 本软件已申请软件著作权，受国家版权局知识产权以及国家计算机软件著作权保护！
 * 可正常分享和学习源码，不得用于违法犯罪活动，违者必究！
 * Copyright (c) 2019-2021 十三 all rights reserved.
 * 版权所有，侵权必究！
 */
package ltd.newbee.mall.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Date;

/**
 * 商品信息实体类
 */
@Data
public class NewBeeMallGoods {
    /** 商品id */
    private Long goodsId;

    /** 商品名称 */
    private String goodsName;

    /** 商品简介 */
    private String goodsIntro;

    /** 商品分类id */
    private Long goodsCategoryId;

    /** 商品主图 */
    private String goodsCoverImg;

    /** 商品轮播图（逗号分隔的多张图片） */
    private String goodsCarousel;

    /** 商品原价（单位：元） */
    private BigDecimal originalPrice;

    /** 商品实际售价（单位：元） */
    private BigDecimal sellingPrice;

    /** 商品库存数量 */
    private Integer stockNum;

    /** 商品标签 */
    private String tag;

    /** 商品上架状态：0-上架 1-下架 */
    private Byte goodsSellStatus;

    /** 创建者id */
    private Integer createUser;

    /** 创建时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date createTime;

    /** 修改者id */
    private Integer updateUser;

    /** 修改时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    private Date updateTime;

    /** 商品详情内容 */
    private String goodsDetailContent;
}
