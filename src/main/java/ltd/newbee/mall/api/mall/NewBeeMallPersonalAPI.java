/**
 * 严肃声明：
 * 开源版本请务必保留此注释头信息，若删除我方将保留所有法律责任追究！
 * 本软件已申请软件著作权，受国家版权局知识产权以及国家计算机软件著作权保护！
 * 可正常分享和学习源码，不得用于违法犯罪活动，违者必究！
 * Copyright (c) 2019-2021 十三 all rights reserved.
 * 版权所有，侵权必究！
 */
package ltd.newbee.mall.api.mall;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import ltd.newbee.mall.api.mall.param.MallUserLoginParam;
import ltd.newbee.mall.api.mall.param.MallUserRegisterParam;
import ltd.newbee.mall.api.mall.param.MallUserUpdateParam;
import ltd.newbee.mall.common.Constants;
import ltd.newbee.mall.common.ServiceResultEnum;
import ltd.newbee.mall.common.TokenDTO;
import ltd.newbee.mall.config.annotation.TokenToMallUser;
import ltd.newbee.mall.api.mall.vo.NewBeeMallUserVO;
import ltd.newbee.mall.entity.MallUser;
import ltd.newbee.mall.service.NewBeeMallUserService;
import cn.hutool.core.bean.BeanUtil;
import ltd.newbee.mall.util.*;
import lombok.extern.slf4j.Slf4j;

import java.util.Map;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

@Slf4j
@RestController
@Tag(name = "2.新蜂商城用户操作相关接口")
@RequestMapping("/api/v1")
public class NewBeeMallPersonalAPI {

    @Resource
    private NewBeeMallUserService newBeeMallUserService;

    @PostMapping("/user/login")
    @Operation(summary = "登录接口", description = "返回 accessToken + refreshToken, 同时 Set-Cookie")
    public Result<Map<String, String>> login(@RequestBody @Valid MallUserLoginParam mallUserLoginParam,
                                             HttpServletResponse response) {
        if (!NumberUtil.isPhone(mallUserLoginParam.getLoginName())){
            return Result.fail(ServiceResultEnum.LOGIN_NAME_IS_NOT_PHONE.getResult());
        }
        TokenDTO tokens = newBeeMallUserService.login(mallUserLoginParam.getLoginName(), mallUserLoginParam.getPasswordMd5());
        log.info("login api,loginName={}", mallUserLoginParam.getLoginName());

        if (tokens != null) {
            response.addHeader("Set-Cookie", buildRefreshCookie(tokens.getRefreshToken()));
            return Result.ok(Map.of("accessToken", tokens.getAccessToken(),
                    "refreshToken", tokens.getRefreshToken()));
        }
        return Result.fail(ServiceResultEnum.LOGIN_ERROR.getResult());
    }

    @PostMapping("/user/logout")
    @Operation(summary = "登出接口", description = "清除 token 和 Cookie")
    public Result<String> logout(@TokenToMallUser MallUser loginMallUser, HttpServletRequest request,
                                 HttpServletResponse response) {
        String token = request.getHeader("token");
        log.info("logout api,userId={}", loginMallUser.getUserId());
        newBeeMallUserService.logout(loginMallUser.getUserId(), token);
        response.addHeader("Set-Cookie", "refreshToken=; Path=/; HttpOnly; Max-Age=0");
        return Result.ok();
    }


    @PostMapping("/user/register")
    @Operation(summary = "用户注册")
    public Result register(@RequestBody @Valid MallUserRegisterParam mallUserRegisterParam) {
        if (!NumberUtil.isPhone(mallUserRegisterParam.getLoginName())){
            return Result.fail(ServiceResultEnum.LOGIN_NAME_IS_NOT_PHONE.getResult());
        }
        String registerResult = newBeeMallUserService.register(mallUserRegisterParam.getLoginName(), mallUserRegisterParam.getPassword());

        log.info("register api,loginName={},loginResult={}", mallUserRegisterParam.getLoginName(), registerResult);

        //注册成功
        if (ServiceResultEnum.SUCCESS.getResult().equals(registerResult)) {
            return Result.ok();
        }
        //注册失败
        return Result.fail(registerResult);
    }

    @PutMapping("/user/info")
    @Operation(summary = "修改用户信息")
    public Result updateInfo(@RequestBody @Parameter(description = "用户信息") MallUserUpdateParam mallUserUpdateParam, @TokenToMallUser MallUser loginMallUser) {
        Boolean flag = newBeeMallUserService.updateUserInfo(mallUserUpdateParam, loginMallUser.getUserId());
        if (flag) {
            //返回成功
            return Result.ok();
        } else {
            //返回失败
            return Result.fail("修改失败");
        }
    }

    @GetMapping("/user/info")
    @Operation(summary = "获取用户信息")
    public Result<NewBeeMallUserVO> getUserDetail(@TokenToMallUser MallUser loginMallUser) {
        //已登录则直接返回
        NewBeeMallUserVO mallUserVO = new NewBeeMallUserVO();
        BeanUtil.copyProperties(loginMallUser, mallUserVO);
        return Result.ok(mallUserVO);
    }

    // ==================== 私有方法 ====================

    private String buildRefreshCookie(String refreshToken) {
        return "refreshToken=" + refreshToken
                + "; Path=/; HttpOnly; SameSite=Lax; Max-Age=" + (168 * 3600);
    }

    private String extractRefreshToken(HttpServletRequest request) {
        jakarta.servlet.http.Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (jakarta.servlet.http.Cookie cookie : cookies) {
                if ("refreshToken".equals(cookie.getName())) {
                    return cookie.getValue();
                }
            }
        }
        return null;
    }
}
