package ltd.newbee.mall.common;

/**
 * 基于 ThreadLocal 的用户信息持有器
 * 请求链路中通过拦截器存入，请求结束后清理，防止内存泄漏
 */
public class UserHolder {

    private static final ThreadLocal<Object> USER_HOLDER = new ThreadLocal<>();

    private static final ThreadLocal<String> TOKEN_HOLDER = new ThreadLocal<>();

    /**
     * 保存当前用户对象
     */
    public static void saveUser(Object user) {
        USER_HOLDER.set(user);
    }

    /**
     * 获取当前用户对象
     */
    public static Object getUser() {
        return USER_HOLDER.get();
    }

    /**
     * 保存当前请求的 token
     */
    public static void saveToken(String token) {
        TOKEN_HOLDER.set(token);
    }

    /**
     * 获取当前请求的 token
     */
    public static String getToken() {
        return TOKEN_HOLDER.get();
    }

    /**
     * 清理所有 ThreadLocal 数据（请求结束后调用）
     */
    public static void remove() {
        USER_HOLDER.remove();
        TOKEN_HOLDER.remove();
    }
}
