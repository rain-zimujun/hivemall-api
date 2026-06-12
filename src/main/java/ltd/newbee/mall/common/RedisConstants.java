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

    /** AccessToken 过期时间 — 30 分钟 */
    public static final long TOKEN_EXPIRE_HOURS = 48;
    public static final long ACCESS_TOKEN_EXPIRE_MINUTES = 30;

    /** AccessToken 过期时间（毫秒） — 30 分钟 */
    public static final long ACCESS_TOKEN_EXPIRE_MILLIS = 30 * 60 * 1000L;

    /** RefreshToken 前缀 — login:refresh:{token} */
    public static final String REFRESH_TOKEN_KEY = "login:refresh:";

    /** RefreshToken 过期时间 — 7 天 */
    public static final long REFRESH_TOKEN_EXPIRE_HOURS = 168;

    /** RefreshToken 过期时间（毫秒） — 7 天 */
    public static final long REFRESH_TOKEN_EXPIRE_MILLIS = 168 * 60 * 60 * 1000L;

    /** 分类缓存前缀 — 按级别: category:level:{level} */
    public static final String CATEGORY_LEVEL_KEY = "category:level:";

    /** 分类缓存前缀 — 预组装首页分类树 */
    public static final String CATEGORY_TREE_KEY = "category:tree:index";

    /** 分类缓存 TTL 基数（秒） */
    public static final long CATEGORY_CACHE_TTL_SECONDS = 12 * 3600;

    /** 分类缓存 TTL 随机偏移上限（秒） */
    public static final long CATEGORY_CACHE_TTL_OFFSET_SECONDS = 3600;

    /** 分类缓存空值 TTL（秒） */
    public static final long CATEGORY_CACHE_NULL_TTL_SECONDS = 300;

    /** 首页缓存 key — index:infos */
    public static final String INDEX_INFO_KEY = "index:infos";

    /** 首页缓存 TTL 基数（秒） — 30 分钟 */
    public static final long INDEX_INFO_TTL_SECONDS = 1800;

    /** 首页缓存 TTL 随机偏移上限（秒） — 10 分钟 */
    public static final long INDEX_INFO_TTL_OFFSET_SECONDS = 600;

    /** 首页缓存空值 TTL（秒） — 5 分钟 */
    public static final long INDEX_INFO_NULL_TTL_SECONDS = 300;

    /** 库存缓存前缀 — stock:goods:{goodsId} */
    public static final String STOCK_KEY_PREFIX = "stock:goods:";

}
