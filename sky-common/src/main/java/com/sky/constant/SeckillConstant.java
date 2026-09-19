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
}
