package ltd.newbee.mall.config.interceptor;

import cn.hutool.json.JSONUtil;
import ltd.newbee.mall.common.UserHolder;
import ltd.newbee.mall.util.Result;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

import static ltd.newbee.mall.common.Constants.TOKEN_LENGTH;

/**
 * 登录校验拦截器 — 拦截需要登录的接口
 * <p>
 * 只做校验：检查 UserHolder 中是否有用户信息
 * 没有则返回 416 未登录错误
 */
@Component
public class LoginInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        String token = request.getHeader("token");
        // 没有 token 或 token 不合法
        if (token == null || token.length() != TOKEN_LENGTH || UserHolder.getUser() == null) {
            response.setContentType("application/json;charset=UTF-8");
            response.setStatus(200);
            response.getWriter().write(JSONUtil.toJsonStr(Result.fail(Result.CODE_NOT_LOGIN, "未登录！")));
            return false;
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        // 兜底清理（RefreshTokenInterceptor 已清理，此处双重保障）
        UserHolder.remove();
    }
}
