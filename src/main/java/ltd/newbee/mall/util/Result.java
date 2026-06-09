package ltd.newbee.mall.util;

import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serializable;

/**
 * @author 13
 * @qq交流群 796794009
 * @email 2449207463@qq.com
 * @link https://github.com/newbee-ltd
 */
public class Result<T> implements Serializable {
    private static final long serialVersionUID = 1L;

    /** 成功 */
    public static final int CODE_SUCCESS = 200;
    /** 服务器内部错误 */
    public static final int CODE_ERROR = 500;
    /** 商城用户未登录或 Token 过期 */
    public static final int CODE_NOT_LOGIN = 416;
    /** 管理员未登录或 Token 过期 */
    public static final int CODE_ADMIN_NOT_LOGIN = 419;
    /** 参数校验失败（@Valid 触发） */
    public static final int CODE_PARAM_ERROR = 510;

    //业务码，比如成功、失败、权限不足等 code，可自行定义
    @Schema(description = "返回码")
    private int resultCode;
    //返回信息，后端在进行业务处理后返回给前端一个提示信息，可自行定义
    @Schema(description = "返回信息")
    private String message;
    //数据结果，泛型，可以是列表、单个对象、数字、布尔值等
    @Schema(description = "返回数据")
    private T data;

    public Result() {
    }

    public Result(int resultCode, String message) {
        this.resultCode = resultCode;
        this.message = message;
    }

    public int getResultCode() {
        return resultCode;
    }

    public void setResultCode(int resultCode) {
        this.resultCode = resultCode;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public T getData() {
        return data;
    }

    public void setData(T data) {
        this.data = data;
    }

    @Override
    public String toString() {
        return "Result{" +
                "resultCode=" + resultCode +
                ", message='" + message + '\'' +
                ", data=" + data +
                '}';
    }

    // ========== 静态工厂方法 ==========

    /** 默认成功消息 */
    private static final String DEFAULT_SUCCESS_MESSAGE = "SUCCESS";

    /**
     * 操作成功（带数据）
     *
     * @param data 返回数据
     * @param <T>  数据类型
     * @return Result
     */
    public static <T> Result<T> ok(T data) {
        return ok(data, DEFAULT_SUCCESS_MESSAGE);
    }

    /**
     * 操作成功（带数据和自定义消息）
     *
     * @param data    返回数据
     * @param message 自定义成功消息
     * @param <T>     数据类型
     * @return Result
     */
    public static <T> Result<T> ok(T data, String message) {
        Result<T> result = new Result<>();
        result.resultCode = CODE_SUCCESS;
        result.message = message;
        result.data = data;
        return result;
    }

    /**
     * 操作成功（无数据）
     *
     * @return Result
     */
    public static Result ok() {
        return ok(null, DEFAULT_SUCCESS_MESSAGE);
    }

    /**
     * 操作失败（默认 500 错误码）
     *
     * @param message 错误描述
     * @return Result
     */
    public static Result fail(String message) {
        return fail(CODE_ERROR, message);
    }

    /**
     * 操作失败（自定义错误码）
     *
     * @param code    错误码
     * @param message 错误描述
     * @return Result
     */
    public static Result fail(int code, String message) {
        Result result = new Result();
        result.resultCode = code;
        result.message = message;
        result.data = null;
        return result;
    }

    /**
     * 操作失败（自定义错误码，使用默认描述）
     *
     * @param code 错误码
     * @return Result
     */
    public static Result fail(int code) {
        return fail(code, defaultMessage(code));
    }

    /**
     * 根据状态码获取默认消息
     */
    private static String defaultMessage(int code) {
        if (code == CODE_SUCCESS) return DEFAULT_SUCCESS_MESSAGE;
        if (code == CODE_ERROR) return "服务器内部错误";
        if (code == CODE_NOT_LOGIN) return "未登录";
        if (code == CODE_ADMIN_NOT_LOGIN) return "管理员未登录";
        if (code == CODE_PARAM_ERROR) return "参数错误";
        return "未知错误";
    }
}
