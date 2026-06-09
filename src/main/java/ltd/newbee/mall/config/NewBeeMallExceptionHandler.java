/**
 * 严肃声明：
 * 开源版本请务必保留此注释头信息，若删除我方将保留所有法律责任追究！
 * 本软件已申请软件著作权，受国家版权局知识产权以及国家计算机软件著作权保护！
 * 可正常分享和学习源码，不得用于违法犯罪活动，违者必究！
 * Copyright (c) 2019-2021 十三 all rights reserved.
 * 版权所有，侵权必究！
 */
package ltd.newbee.mall.config;

import ltd.newbee.mall.common.NewBeeMallException;
import ltd.newbee.mall.common.ServiceResultEnum;
import ltd.newbee.mall.util.Result;
import org.springframework.validation.BindException;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.ModelAndView;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Objects;

/**
 * newbee-mall全局异常处理
 */
@RestControllerAdvice
public class NewBeeMallExceptionHandler {

    @ExceptionHandler(BindException.class)
    public Object bindException(BindException e) {
        BindingResult bindingResult = e.getBindingResult();
        return Result.fail(Result.CODE_PARAM_ERROR, Objects.requireNonNull(bindingResult.getFieldError()).getDefaultMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Object bindException(MethodArgumentNotValidException e) {
        BindingResult bindingResult = e.getBindingResult();
        return Result.fail(Result.CODE_PARAM_ERROR, Objects.requireNonNull(bindingResult.getFieldError()).getDefaultMessage());
    }

    @ExceptionHandler(Exception.class)
    public Object handleException(Exception e, HttpServletRequest req) {
        //区分是否为自定义异常
        if (e instanceof NewBeeMallException) {
            String msg = e.getMessage();
            int code = Result.CODE_ERROR;
            if (msg.equals(ServiceResultEnum.NOT_LOGIN_ERROR.getResult()) || msg.equals(ServiceResultEnum.TOKEN_EXPIRE_ERROR.getResult())) {
                code = Result.CODE_NOT_LOGIN;
            } else if (msg.equals(ServiceResultEnum.ADMIN_NOT_LOGIN_ERROR.getResult()) || msg.equals(ServiceResultEnum.ADMIN_TOKEN_EXPIRE_ERROR.getResult())) {
                code = Result.CODE_ADMIN_NOT_LOGIN;
            }
            return Result.fail(code, msg);
        } else {
            e.printStackTrace();
            return Result.fail(Result.CODE_ERROR, "未知异常，请查看控制台日志并检查配置文件。");
        }
    }
}
