package ltd.newbee.mall.common;

/**
 * Redis 常量定义
 */
public class RedisConstants {

    /** Token 前缀 — 管理员登录令牌 */
    public static final String LOGIN_TOKEN_KEY = "login:token:admin:";

    /** Token 前缀 — 商城用户登录令牌 */
    public static final String MALL_TOKEN_KEY = "login:token:mall:";

    /** Token Session 前缀 — 通过 token 值反向查找 userId */
    public static final String TOKEN_SESSION_KEY = "login:token:session:";

    /** Token 过期时间 — 48 小时 */
    public static final long TOKEN_EXPIRE_HOURS = 48;

    /** Token 过期时间（毫秒） — 48 小时 */
    public static final long TOKEN_EXPIRE_MILLIS = 48 * 60 * 60 * 1000L;

}
