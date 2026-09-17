package com.sky.constant;

import java.time.Duration;

/**
 * Redis 相关常量，统一管理 Key 前缀与过期时间
 * <p>
 * Key 命名规范：「业务:用途:标识」，例如菜品缓存 dish:cache:1。
 * 所有 Key 必须从本类取值，不允许在各层再出现硬编码字符串。
 */
public class RedisConstant {

    /* ==================== Key 前缀 ==================== */

    /**
     * 菜品缓存 Key 前缀，完整 Key 形如 dish:cache:分类id
     */
    public static final String DISH_CACHE_PREFIX = "dish:cache:";

    /**
     * 套餐缓存 Key 前缀，完整 Key 形如 setmeal:cache:分类id
     */
    public static final String SETMEAL_CACHE_PREFIX = "setmeal:cache:";

    /**
     * 分类缓存 Key 前缀，完整 Key 形如 category:cache:分类类型
     */
    public static final String CATEGORY_CACHE_PREFIX = "category:cache:";

    /**
     * 店铺营业状态 Key
     * <p>
     * 店铺营业状态属于业务状态而非缓存数据，因此不设置过期时间，只能由管理端显式修改
     */
    public static final String SHOP_STATUS_KEY = "shop:status";

    /* ==================== 批量清理通配符 ==================== */

    /**
     * 菜品缓存通配符，用于管理端改菜品后批量清理
     */
    public static final String DISH_CACHE_PATTERN = DISH_CACHE_PREFIX + "*";

    /**
     * 套餐缓存通配符
     */
    public static final String SETMEAL_CACHE_PATTERN = SETMEAL_CACHE_PREFIX + "*";

    /**
     * 分类缓存通配符
     */
    public static final String CATEGORY_CACHE_PATTERN = CATEGORY_CACHE_PREFIX + "*";

    /* ==================== 过期时间 ==================== */

    /**
     * 菜品缓存基础过期时间
     */
    public static final Duration DISH_CACHE_TTL = Duration.ofMinutes(30);

    /**
     * 套餐缓存基础过期时间
     */
    public static final Duration SETMEAL_CACHE_TTL = Duration.ofMinutes(30);

    /**
     * 分类缓存基础过期时间
     */
    public static final Duration CATEGORY_CACHE_TTL = Duration.ofMinutes(60);
}
