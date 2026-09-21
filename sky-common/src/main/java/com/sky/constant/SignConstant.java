package com.sky.constant;

/**
 * 签到与积分相关常量
 */
public class SignConstant {

    /* ==================== 签到积分规则 ==================== */

    /**
     * 每日签到基础积分
     */
    public static final int BASE_POINTS = 1;

    /**
     * 连续签到里程碑的额外奖励（连续天数 -> 额外积分）
     * <p>
     * 规则：签到后的连续天数刚好命中某个里程碑，就额外发放对应积分。
     * 比如连续第 3 天额外 +2、第 7 天额外 +5、第 15 天额外 +10、第 30 天额外 +20。
     * 每个里程碑只在"刚好到达"的那一天发放一次，中途天数只发基础分
     */
    public static final int[] STREAK_MILESTONES = {3, 7, 15, 30};
    public static final int[] STREAK_BONUS = {2, 5, 10, 20};

    /* ==================== 积分流水类型 ==================== */

    /**
     * 获得积分
     */
    public static final Integer POINTS_TYPE_GAIN = 1;

    /**
     * 消耗积分
     */
    public static final Integer POINTS_TYPE_COST = 2;

    /* ==================== 奖励类型 ==================== */

    /**
     * 小礼品（实物，兑换后线下发放）
     */
    public static final Integer GIFT_TYPE_PRESENT = 1;

    /**
     * 折扣券（兑换后直接发一张优惠券到用户账户）
     */
    public static final Integer GIFT_TYPE_COUPON = 2;

    /**
     * 菜品（兑换后记录待发放，线下核销）
     */
    public static final Integer GIFT_TYPE_DISH = 3;

    /* ==================== 兑换记录状态 ==================== */

    /**
     * 已发放（券类兑换即完成）
     */
    public static final Integer EXCHANGE_STATUS_DONE = 1;

    /**
     * 待发放（礼品 / 菜品待线下核销）
     */
    public static final Integer EXCHANGE_STATUS_PENDING = 0;

    /* ==================== 流水来源 ==================== */

    /**
     * 签到来源
     */
    public static final String SOURCE_SIGN = "sign";

    /**
     * 兑换来源
     */
    public static final String SOURCE_EXCHANGE = "exchange";
}
