/**
 * 严肃声明：
 * 开源版本请务必保留此注释头信息，若删除我方将保留所有法律责任追究！
 * 本系统已申请软件著作权，受国家版权局知识产权以及国家计算机软件著作权保护！
 * 可正常分享和学习源码，不得用于违法犯罪活动，违者必究！
 * Copyright (c) 2019-2021 十三 all rights reserved.
 * 版权所有，侵权必究！
 */
package ltd.newbee.mall.api.admin;

import cn.hutool.core.bean.BeanUtil;
import io.swagger.v3.oas.annotations.tags.Tag;
import ltd.newbee.mall.api.admin.dto.AdminUserDTO;
import ltd.newbee.mall.api.admin.param.AdminLoginParam;
import ltd.newbee.mall.api.admin.param.UpdateAdminNameParam;
import ltd.newbee.mall.api.admin.param.UpdateAdminPasswordParam;
import ltd.newbee.mall.common.Constants;
import ltd.newbee.mall.common.ServiceResultEnum;
import ltd.newbee.mall.common.TokenDTO;
import ltd.newbee.mall.entity.AdminUser;
import ltd.newbee.mall.config.annotation.TokenToAdminUser;
import ltd.newbee.mall.service.AdminUserService;
import ltd.newbee.mall.util.Result;
import lombok.extern.slf4j.Slf4j;

import java.util.Map;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

/**
 * @author 13
 * @qq交流群 796794009
 * @email 2449207463@qq.com
 * @link https://github.com/newbee-ltd
 */
@Slf4j
@RestController
@Tag(name = "8-0.后台管理系统管理员模块接口")
@RequestMapping("/manage-api/v1")
public class NewBeeAdminManageUserAPI {

    @Resource
    private AdminUserService adminUserService;

    @RequestMapping(value = "/adminUser/login", method = RequestMethod.POST)
    public Result<Map<String, String>> login(@RequestBody @Valid AdminLoginParam adminLoginParam,
                                             HttpServletResponse response) {
        TokenDTO tokens = adminUserService.login(adminLoginParam.getUserName(), adminLoginParam.getPasswordMd5());
        log.info("manage login api,adminName={}", adminLoginParam.getUserName());

        if (tokens != null) {
            response.addHeader("Set-Cookie", buildRefreshCookie(tokens.getRefreshToken()));
            return Result.ok(Map.of("accessToken", tokens.getAccessToken(),
                    "refreshToken", tokens.getRefreshToken()));
        }
        return Result.fail(ServiceResultEnum.LOGIN_ERROR.getResult());
    }

    @RequestMapping(value = "/adminUser/profile", method = RequestMethod.GET)
    public Result<AdminUserDTO> profile(@TokenToAdminUser AdminUser adminUser) {
        log.info("adminUser:{}", adminUser.toString());
        AdminUserDTO adminUserDTO = BeanUtil.copyProperties(adminUser, AdminUserDTO.class);
        return Result.ok(adminUserDTO);
    }

    @RequestMapping(value = "/adminUser/password", method = RequestMethod.PUT)
    public Result passwordUpdate(@RequestBody @Valid UpdateAdminPasswordParam adminPasswordParam,
                                 @TokenToAdminUser AdminUser adminUser,
                                 HttpServletRequest request) {
        log.info("adminUser:{}", adminUser.toString());
        String token = request.getHeader("token");
        if (adminUserService.updatePassword(adminUser.getAdminUserId(), adminPasswordParam.getOriginalPassword(), adminPasswordParam.getNewPassword(), token)) {
            return Result.ok();
        } else {
            return Result.fail(ServiceResultEnum.DB_ERROR.getResult());
        }
    }

    @RequestMapping(value = "/adminUser/name", method = RequestMethod.PUT)
    public Result nameUpdate(@RequestBody @Valid UpdateAdminNameParam adminNameParam, @TokenToAdminUser AdminUser adminUser) {
        log.info("adminUser:{}", adminUser.toString());
        if (adminUserService.updateName(adminUser.getAdminUserId(), adminNameParam.getLoginUserName(), adminNameParam.getNickName())) {
            return Result.ok();
        } else {
            return Result.fail(ServiceResultEnum.DB_ERROR.getResult());
        }
    }

    @RequestMapping(value = "/logout", method = RequestMethod.DELETE)
    public Result logout(@TokenToAdminUser AdminUser adminUser, HttpServletRequest request,
                         HttpServletResponse response) {
        log.info("adminUser:{}", adminUser.toString());
        String token = request.getHeader("token");
        adminUserService.logout(adminUser.getAdminUserId(), token);
        // 清除 Cookie 中的 refreshToken
        response.addHeader("Set-Cookie", "refreshToken=; Path=/; HttpOnly; Max-Age=0");
        return Result.ok();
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