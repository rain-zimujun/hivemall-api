package ltd.newbee.mall.service.impl;

import cn.hutool.core.bean.copier.CopyOptions;
import ltd.newbee.mall.api.admin.dto.AdminUserDTO;
import ltd.newbee.mall.common.ServiceResultEnum;
import ltd.newbee.mall.common.TokenDTO;
import ltd.newbee.mall.dao.AdminUserMapper;
import ltd.newbee.mall.entity.AdminUser;
import ltd.newbee.mall.service.AdminUserService;
import cn.hutool.core.bean.BeanUtil;
import ltd.newbee.mall.util.NumberUtil;
import ltd.newbee.mall.util.SystemUtil;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static ltd.newbee.mall.common.RedisConstants.LOGIN_TOKEN_KEY;
import static ltd.newbee.mall.common.RedisConstants.ACCESS_TOKEN_EXPIRE_MINUTES;
import static ltd.newbee.mall.common.RedisConstants.REFRESH_TOKEN_KEY;
import static ltd.newbee.mall.common.RedisConstants.REFRESH_TOKEN_EXPIRE_HOURS;

@Service
public class AdminUserServiceImpl implements AdminUserService {

    @Resource
    private AdminUserMapper adminUserMapper;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Override
    public TokenDTO login(String userName, String password) {
        AdminUser loginAdminUser = adminUserMapper.login(userName, password);
        if (loginAdminUser != null) {
            Long userId = loginAdminUser.getAdminUserId();

            // 生成 accessToken（30 分钟）
            String accessToken = getNewToken(System.currentTimeMillis() + "", userId);
            String accessKey = LOGIN_TOKEN_KEY + accessToken;
            AdminUserDTO adminUserDTO = BeanUtil.copyProperties(loginAdminUser, AdminUserDTO.class);
            Map<String, Object> userMap = BeanUtil.beanToMap(adminUserDTO, new HashMap<>(),
                    CopyOptions.create()
                            .setIgnoreNullValue(true)
                            .setFieldValueEditor((fieldName, v) -> v.toString()));
            stringRedisTemplate.opsForHash().putAll(accessKey, userMap);
            stringRedisTemplate.expire(accessKey, ACCESS_TOKEN_EXPIRE_MINUTES, TimeUnit.MINUTES);

            // 生成 refreshToken（7 天），存储用户信息用于拦截器自动续期
            String refreshToken = getNewToken(System.currentTimeMillis() + "", userId);
            String refreshValue = "admin|" + userId + "|" + cn.hutool.json.JSONUtil.toJsonStr(adminUserDTO);
            stringRedisTemplate.opsForValue().set(REFRESH_TOKEN_KEY + refreshToken,
                    refreshValue, REFRESH_TOKEN_EXPIRE_HOURS, TimeUnit.HOURS);

            return new TokenDTO(accessToken, refreshToken);
        }
        return null;
    }

    @Override
    public TokenDTO refreshAccessToken(String refreshToken) {
        String refreshKey = REFRESH_TOKEN_KEY + refreshToken;
        String value = stringRedisTemplate.opsForValue().get(refreshKey);
        if (value == null) {
            return null;
        }
        // 解析 admin|userId|json
        String[] parts = value.split("\\|", 3);
        if (parts.length < 2) return null;
        Long userId = Long.parseLong(parts[1]);

        stringRedisTemplate.delete(refreshKey);

        // 查用户信息，生成新 accessToken
        AdminUser adminUser = adminUserMapper.selectByPrimaryKey(userId);
        if (adminUser == null) return null;

        String newAccessToken = getNewToken(System.currentTimeMillis() + "", userId);
        String accessKey = LOGIN_TOKEN_KEY + newAccessToken;
        AdminUserDTO adminUserDTO = BeanUtil.copyProperties(adminUser, AdminUserDTO.class);
        Map<String, Object> userMap = BeanUtil.beanToMap(adminUserDTO, new HashMap<>(),
                CopyOptions.create().setIgnoreNullValue(true)
                        .setFieldValueEditor((fieldName, v) -> v.toString()));
        stringRedisTemplate.opsForHash().putAll(accessKey, userMap);
        stringRedisTemplate.expire(accessKey, ACCESS_TOKEN_EXPIRE_MINUTES, TimeUnit.MINUTES);

        String newRefreshToken = getNewToken(System.currentTimeMillis() + "", userId);
        String newValue = "admin|" + userId + "|" + cn.hutool.json.JSONUtil.toJsonStr(adminUserDTO);
        stringRedisTemplate.opsForValue().set(REFRESH_TOKEN_KEY + newRefreshToken,
                newValue, REFRESH_TOKEN_EXPIRE_HOURS, TimeUnit.HOURS);

        return new TokenDTO(newAccessToken, newRefreshToken);
    }

    @Override
    public AdminUser getUserDetailById(Long loginUserId) {
        return adminUserMapper.selectByPrimaryKey(loginUserId);
    }

    @Override
    public Boolean updatePassword(Long loginUserId, String originalPassword, String newPassword, String token) {
        AdminUser adminUser = adminUserMapper.selectByPrimaryKey(loginUserId);
        if (adminUser == null || !originalPassword.equals(adminUser.getLoginPassword())) {
            return false;
        }
        adminUser.setLoginPassword(newPassword);
        if (adminUserMapper.updateByPrimaryKeySelective(adminUser) > 0) {
            // 修改密码后清除 Redis token，强制重新登录
            this.logout(loginUserId, token);
            return true;
        }
        return false;
    }

    @Override
    public Boolean updateName(Long loginUserId, String loginUserName, String nickName) {
        AdminUser adminUser = adminUserMapper.selectByPrimaryKey(loginUserId);
        if (adminUser == null) {
            return false;
        }
        adminUser.setLoginUserName(loginUserName);
        adminUser.setNickName(nickName);
        return adminUserMapper.updateByPrimaryKeySelective(adminUser) > 0;
    }

    @Override
    public Boolean logout(Long adminUserId, String token) {
        stringRedisTemplate.delete(LOGIN_TOKEN_KEY + token);
        return true;
    }

    /**
     * 获取token值
     */
    private String getNewToken(String timeStr, Long userId) {
        String src = timeStr + userId + NumberUtil.genRandomNum(6);
        return SystemUtil.genToken(src);
    }
}
