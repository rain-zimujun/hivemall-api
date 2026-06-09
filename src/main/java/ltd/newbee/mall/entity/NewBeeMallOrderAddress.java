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

/**
 * 订单收货地址实体类
 */
@Data
public class NewBeeMallOrderAddress {
    /** 订单id */
    private Long orderId;

    /** 收货人姓名 */
    private String userName;

    /** 收货人手机号 */
    private String userPhone;

    /** 省 */
    private String provinceName;

    /** 城 */
    private String cityName;

    /** 区 */
    private String regionName;

    /** 收件详细地址（街道/楼宇等） */
    private String detailAddress;
}
