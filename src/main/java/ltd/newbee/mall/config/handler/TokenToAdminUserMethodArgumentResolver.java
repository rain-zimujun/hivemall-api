package ltd.newbee.mall.config.handler;

import ltd.newbee.mall.api.admin.dto.AdminUserDTO;
import ltd.newbee.mall.common.NewBeeMallException;
import ltd.newbee.mall.common.ServiceResultEnum;
import ltd.newbee.mall.common.UserHolder;
import ltd.newbee.mall.config.annotation.TokenToAdminUser;
import ltd.newbee.mall.dao.AdminUserMapper;
import ltd.newbee.mall.entity.AdminUser;
import org.springframework.core.MethodParameter;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import jakarta.annotation.Resource;

@Component
public class TokenToAdminUserMethodArgumentResolver implements HandlerMethodArgumentResolver {

    @Resource
    private AdminUserMapper adminUserMapper;

    public TokenToAdminUserMethodArgumentResolver() {
    }

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(TokenToAdminUser.class);
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                  NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        if (parameter.getParameterAnnotation(TokenToAdminUser.class) instanceof TokenToAdminUser) {
            // 从 ThreadLocal 获取当前登录用户（由 RefreshTokenInterceptor 存入）
            AdminUserDTO userDTO = (AdminUserDTO) UserHolder.getUser();
            if (userDTO == null) {
                NewBeeMallException.fail(ServiceResultEnum.ADMIN_NOT_LOGIN_ERROR.getResult());
            }

            // 查询完整用户信息（含密码，controller 层会脱敏）
            AdminUser adminUser = adminUserMapper.selectByPrimaryKey(userDTO.getAdminUserId());
            if (adminUser == null) {
                NewBeeMallException.fail(ServiceResultEnum.USER_NULL_ERROR.getResult());
            }
            if (adminUser.getLocked().intValue() == 1) {
                NewBeeMallException.fail(ServiceResultEnum.LOGIN_USER_LOCKED_ERROR.getResult());
            }
            return adminUser;
        }
        return null;
    }
}
