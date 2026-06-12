package ltd.newbee.mall.config.interceptor;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.json.JSONUtil;
import ltd.newbee.mall.api.admin.dto.AdminUserDTO;
import ltd.newbee.mall.api.mall.dto.MallUserDTO;
import ltd.newbee.mall.common.RedisConstants;
import ltd.newbee.mall.common.UserHolder;
import ltd.newbee.mall.util.NumberUtil;
import ltd.newbee.mall.util.SystemUtil;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.annotation.Resource;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static ltd.newbee.mall.common.RedisConstants.*;

/**
 * 全局拦截器 — 刷新 AccessToken & 自动续期
 * <p>
 * 1. accessToken 有效 → 刷新 TTL，放行
 * 2. accessToken 过期 → 检查 Cookie 中的 refreshToken
 *    有效 → 自动生成新 accessToken + refreshToken，设 X-Access-Token 响应头，放行
 *    无效 → LoginInterceptor 返回 416
 */
@Component
public class RefreshTokenInterceptor implements HandlerInterceptor {

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String token = request.getHeader("token");

        // 1. 尝试从 accessToken 恢复用户（优先走这个）
        if (token != null && token.length() == 32) {
            if (tryRestoreUser(LOGIN_TOKEN_KEY + token, "admin")) return true;
            if (tryRestoreUser(MALL_TOKEN_KEY + token, "mall")) return true;
        }

        // 2. accessToken 失效 → 尝试从 Cookie refreshToken 自动续期
        String refreshToken = extractRefreshToken(request);
        if (refreshToken != null) {
            String refreshKey = REFRESH_TOKEN_KEY + refreshToken;
            String refreshValue = stringRedisTemplate.opsForValue().get(refreshKey);
            if (refreshValue != null) {
                // refreshToken 有效 → 自动续期
                String[] parts = refreshValue.split("\\|", 3);
                if (parts.length == 3) {
                    String role = parts[0];
                    String userJson = parts[2];

                    // 删除旧 refreshToken
                    stringRedisTemplate.delete(refreshKey);

                    // 生成新 accessToken
                    String newAccessToken = SystemUtil.genToken(
                            System.currentTimeMillis() + "" + NumberUtil.genRandomNum(6));

                    // 重建 Redis Hash + ThreadLocal
                    if ("admin".equals(role) && restoreFromJson(userJson, newAccessToken, LOGIN_TOKEN_KEY, AdminUserDTO.class)) {
                        // 生成新 refreshToken（滑动续期）
                        String newRefreshToken = SystemUtil.genToken(
                                System.currentTimeMillis() + "" + NumberUtil.genRandomNum(6));
                        stringRedisTemplate.opsForValue().set(REFRESH_TOKEN_KEY + newRefreshToken,
                                refreshValue, REFRESH_TOKEN_EXPIRE_HOURS, TimeUnit.HOURS);
                        response.addHeader("Set-Cookie", buildRefreshCookie(newRefreshToken));
                        response.setHeader("X-Access-Token", newAccessToken);
                        return true;
                    }
                    if ("mall".equals(role) && restoreFromJson(userJson, newAccessToken, MALL_TOKEN_KEY, MallUserDTO.class)) {
                        String newRefreshToken = SystemUtil.genToken(
                                System.currentTimeMillis() + "" + NumberUtil.genRandomNum(6));
                        stringRedisTemplate.opsForValue().set(REFRESH_TOKEN_KEY + newRefreshToken,
                                refreshValue, REFRESH_TOKEN_EXPIRE_HOURS, TimeUnit.HOURS);
                        response.addHeader("Set-Cookie", buildRefreshCookie(newRefreshToken));
                        response.setHeader("X-Access-Token", newAccessToken);
                        return true;
                    }
                }
            }
        }

        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        UserHolder.remove();
    }

    /**
     * 从 Redis Hash 恢复用户信息
     */
    @SuppressWarnings("unchecked")
    private boolean tryRestoreUser(String redisKey, String role) {
        Map<Object, Object> userMap = stringRedisTemplate.opsForHash().entries(redisKey);
        if (userMap.isEmpty()) return false;

        if ("admin".equals(role)) {
            AdminUserDTO userDTO = BeanUtil.toBean(userMap, AdminUserDTO.class);
            UserHolder.saveUser(userDTO);
        } else {
            MallUserDTO userDTO = BeanUtil.toBean(userMap, MallUserDTO.class);
            UserHolder.saveUser(userDTO);
        }
        UserHolder.saveToken(redisKey.substring(redisKey.lastIndexOf(':') + 1));
        stringRedisTemplate.expire(redisKey, ACCESS_TOKEN_EXPIRE_MINUTES, TimeUnit.MINUTES);
        return true;
    }

    /**
     * 从 JSON 恢复用户并重建 Redis 与 ThreadLocal
     */
    private boolean restoreFromJson(String userJson, String newAccessToken, String keyPrefix, Class<?> dtoClass) {
        try {
            Map<String, Object> userMap = JSONUtil.parseObj(userJson);
            // 存入 Redis Hash
            stringRedisTemplate.opsForHash().putAll(keyPrefix + newAccessToken, (Map) userMap);
            stringRedisTemplate.expire(keyPrefix + newAccessToken, ACCESS_TOKEN_EXPIRE_MINUTES, TimeUnit.MINUTES);
            // 存入 ThreadLocal
            if (dtoClass == AdminUserDTO.class) {
                AdminUserDTO dto = BeanUtil.toBean(userMap, AdminUserDTO.class);
                UserHolder.saveUser(dto);
            } else {
                MallUserDTO dto = BeanUtil.toBean(userMap, MallUserDTO.class);
                UserHolder.saveUser(dto);
            }
            UserHolder.saveToken(newAccessToken);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private String extractRefreshToken(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if ("refreshToken".equals(cookie.getName())) {
                    return cookie.getValue();
                }
            }
        }
        return null;
    }

    private String buildRefreshCookie(String refreshToken) {
        return "refreshToken=" + refreshToken
                + "; Path=/; HttpOnly; SameSite=Lax; Max-Age=" + (168 * 3600);
    }
}
