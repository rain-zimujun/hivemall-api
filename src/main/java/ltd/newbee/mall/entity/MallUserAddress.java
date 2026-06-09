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
 * 用户收货地址实体类
 */
@Data
public class MallUserAddress {
    /** 地址id */
    private Long addressId;

    /** 用户主键id */
    private Long userId;

    /** 收货人姓名 */
    private String userName;

    /** 收货人手机号 */
    private String userPhone;

    /** 是否为默认地址：0-非默认 1-默认 */
    private Byte defaultFlag;

    /** 省 */
    private String provinceName;

    /** 城 */
    private String cityName;

    /** 区 */
    private String regionName;

    /** 收件详细地址（街道/楼宇等） */
    private String detailAddress;

    /** 删除标识：0-未删除 1-已删除 */
    private Byte isDeleted;

    /** 创建时间 */
    private Date createTime;

    /** 修改时间 */
    private Date updateTime;
}
