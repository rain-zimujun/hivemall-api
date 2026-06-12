/**
 * 严肃声明：
 * 开源版本请务必保留此注释头信息，若删除我方将保留所有法律责任追究！
 * 本系统已申请软件著作权，受国家版权局知识产权以及国家计算机软件著作权保护！
 * 可正常分享和学习源码，不得用于违法犯罪活动，违者必究！
 * Copyright (c) 2019-2021 十三 all rights reserved.
 * 版权所有，侵权必究！
 */
package ltd.newbee.mall.service;

import ltd.newbee.mall.common.TokenDTO;
import ltd.newbee.mall.entity.AdminUser;

public interface AdminUserService {

    /**
     * 登录（返回双 Token）
     */
    TokenDTO login(String userName, String password);

    /**
     * 刷新 accessToken（refreshToken 一次性，滑动续期）
     */
    TokenDTO refreshAccessToken(String refreshToken);

    /**
     * 获取用户信息
     *
     * @param loginUserId
     * @return
     */
    AdminUser getUserDetailById(Long loginUserId);

    /**
     * 修改当前登录用户的密码
     *
     * @param loginUserId
     * @param originalPassword
     * @param newPassword
     * @param token      当前登录令牌，用于修改后清除 Redis 缓存
     * @return
     */
    Boolean updatePassword(Long loginUserId, String originalPassword, String newPassword, String token);

    /**
     * 修改当前登录用户的名称信息
     *
     * @param loginUserId
     * @param loginUserName
     * @param nickName
     * @return
     */
    Boolean updateName(Long loginUserId, String loginUserName, String nickName);

    /**
     * 登出接口
     *
     * @param adminUserId
     * @param token      当前登录令牌
     * @return
     */
    Boolean logout(Long adminUserId, String token);


}
