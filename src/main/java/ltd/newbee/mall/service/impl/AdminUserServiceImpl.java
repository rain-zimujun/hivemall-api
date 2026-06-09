package ltd.newbee.mall.service.impl;

import cn.hutool.core.bean.copier.CopyOptions;
import ltd.newbee.mall.api.admin.dto.AdminUserDTO;
import ltd.newbee.mall.common.ServiceResultEnum;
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
import static ltd.newbee.mall.common.RedisConstants.TOKEN_EXPIRE_HOURS;

@Service
public class AdminUserServiceImpl implements AdminUserService {

    @Resource
    private AdminUserMapper adminUserMapper;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Override
    public String login(String userName, String password) {
        AdminUser loginAdminUser = adminUserMapper.login(userName, password);
        if (loginAdminUser != null) {
            Long userId = loginAdminUser.getAdminUserId();
            // 生成token
            String token = getNewToken(System.currentTimeMillis() + "", userId);
            String key = LOGIN_TOKEN_KEY + token;
            AdminUserDTO adminUserDTO = BeanUtil.copyProperties(loginAdminUser, AdminUserDTO.class);
            Map<String, Object> userMap = BeanUtil.beanToMap(adminUserDTO, new HashMap<>(),
                    CopyOptions.create()
                            .setIgnoreNullValue(true)
                            .setFieldValueEditor((fieldName, value) -> value.toString()));
            stringRedisTemplate.opsForHash().putAll(key, userMap);
            stringRedisTemplate.expire(key, TOKEN_EXPIRE_HOURS, TimeUnit.HOURS);
            return token;
        }
        return ServiceResultEnum.LOGIN_ERROR.getResult();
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
            stringRedisTemplate.delete(LOGIN_TOKEN_KEY + token);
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
        return stringRedisTemplate.delete(LOGIN_TOKEN_KEY + token);
    }

    /**
     * 获取token值
     */
    private String getNewToken(String timeStr, Long userId) {
        String src = timeStr + userId + NumberUtil.genRandomNum(6);
        return SystemUtil.genToken(src);
    }
}
