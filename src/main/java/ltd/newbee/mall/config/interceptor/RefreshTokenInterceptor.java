package ltd.newbee.mall.config.interceptor;

import cn.hutool.core.bean.BeanUtil;
import ltd.newbee.mall.api.admin.dto.AdminUserDTO;
import ltd.newbee.mall.api.mall.dto.MallUserDTO;
import ltd.newbee.mall.common.UserHolder;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static ltd.newbee.mall.common.RedisConstants.*;

/**
 * 全局拦截器 — 刷新 Token 有效期 & 存入用户信息
 * <p>
 * 从请求头获取 token → 查 Redis Hash → 转为 UserDTO → 存入 ThreadLocal → 刷新 TTL
 * admin 和 mall 的 token 都走这里处理
 */
@Component
public class RefreshTokenInterceptor implements HandlerInterceptor {

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String token = request.getHeader("token");
        if (token == null || token.length() != 32) {
            return true;
        }

        // 先尝试查 admin 的 Hash
        Map<Object, Object> userMap = stringRedisTemplate.opsForHash().entries(LOGIN_TOKEN_KEY + token);
        if (!userMap.isEmpty()) {
            // 转为 AdminUserDTO 并存入 ThreadLocal
            AdminUserDTO userDTO = BeanUtil.toBean(userMap, AdminUserDTO.class);
            UserHolder.saveUser(userDTO);
            UserHolder.saveToken(token);
            // 刷新 Token 过期时间
            stringRedisTemplate.expire(LOGIN_TOKEN_KEY + token, TOKEN_EXPIRE_HOURS, TimeUnit.HOURS);
            return true;
        }

        // 再尝试查 mall 的 Hash
        userMap = stringRedisTemplate.opsForHash().entries(MALL_TOKEN_KEY + token);
        if (!userMap.isEmpty()) {
            MallUserDTO userDTO = BeanUtil.toBean(userMap, MallUserDTO.class);
            UserHolder.saveUser(userDTO);
            UserHolder.saveToken(token);
            stringRedisTemplate.expire(MALL_TOKEN_KEY + token, TOKEN_EXPIRE_HOURS, TimeUnit.HOURS);
        }

        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        // 请求结束清理 ThreadLocal，防止内存泄漏
        UserHolder.remove();
    }
}
