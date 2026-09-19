package com.sky.constant;

/**
 * 秒杀相关常量
 */
public class SeckillConstant {

    /* ==================== 活动的发布状态（数据库里存的） ==================== */

    /**
     * 未发布：还没预热库存，C 端也看不到
     */
    public static final Integer ACTIVITY_NOT_PUBLISHED = 0;

    /**
     * 已发布：库存已预热到 Redis，进入可秒杀状态
     */
    public static final Integer ACTIVITY_PUBLISHED = 1;

    /* ==================== 活动的运行状态（按当前时间算出来的） ==================== */

    /**
     * 未开始
     */
    public static final Integer STATUS_NOT_STARTED = 0;

    /**
     * 进行中
     */
    public static final Integer STATUS_RUNNING = 1;

    /**
     * 已结束
     */
    public static final Integer STATUS_ENDED = 2;

    /* ==================== 下单锁的参数 ==================== */

    /**
     * 抢锁最多等待的秒数：等不到就提示"手速太快"，不无限期挂着线程
     */
    public static final long LOCK_WAIT_SECONDS = 2L;

    /**
     * 锁的持有时间（秒）：业务跑完会主动释放，这里只是兜底，
     * 万一释放失败（比如进程被 kill），锁最多 10 秒后自动过期，不会一直锁着
     */
    public static final long LOCK_LEASE_SECONDS = 10L;
}
