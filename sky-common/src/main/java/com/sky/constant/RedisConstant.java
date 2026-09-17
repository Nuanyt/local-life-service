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

    /* ==================== 互斥锁 ==================== */

    /**
     * 缓存重建互斥锁的 Key 前缀，完整 Key 形如 lock:dish:cache:1
     */
    public static final String CACHE_LOCK_PREFIX = "lock:";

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

    /* ==================== 分布式 ID ==================== */

    /**
     * 分布式 ID 自增序列号的 Key 前缀，完整 Key 形如 id:seq:20260917
     * <p>
     * 按日期分键是为了让序列号每天从 1 重新开始，避免单个 Key 无限增长；
     * 不使用「业务:日期」的形式，否则同一秒内不同业务的首个请求会拿到相同序列号，
     * 拼出完全相同的 ID（RedisIdWorker 的注释里有详细说明）
     */
    public static final String ID_WORKER_KEY_PREFIX = "id:seq:";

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

    /**
     * 空值缓存过期时间（防缓存穿透）
     * <p>
     * 数据库中没有对应数据时，往缓存写一个空值标记，短时间内不再重复打库。
     * 时间故意取得比正常缓存短，避免库中新增数据后长时间查不到
     */
    public static final Duration CACHE_NULL_TTL = Duration.ofMinutes(2);

    /**
     * 缓存重建互斥锁的过期时间，防止持锁线程宕机后锁一直不释放
     */
    public static final Duration CACHE_LOCK_TTL = Duration.ofSeconds(10);

    /**
     * 抢缓存重建锁的等待超时时间（毫秒）
     * <p>
     * 抢不到锁说明已有线程在重建缓存，等待期间不断重试抢锁并顺便看缓存是否已经可用；
     * 超过这个时间还没成功，就降级为直接查库，保证接口不会一直卡住
     */
    public static final long CACHE_LOCK_WAIT_MILLIS = 1000L;

    /**
     * 缓存过期时间的随机抖动上限（分钟）
     * <p>
     * 在基础过期时间上再叠加一个 1~N 分钟的随机值，让同一批写入的缓存 Key 不在同一时刻失效，
     * 避免它们集体失效时大量请求同时打到数据库（缓存雪崩）
     */
    public static final int CACHE_TTL_RANDOM_MINUTES = 10;
}
