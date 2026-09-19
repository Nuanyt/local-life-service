package com.sky.constant;

/**
 * 优惠券相关常量
 */
public class CouponConstant {

    /* ==================== 优惠券类型 ==================== */

    /**
     * 满减券
     */
    public static final Integer TYPE_FULL_REDUCTION = 1;

    /**
     * 折扣券
     */
    public static final Integer TYPE_DISCOUNT = 2;

    /* ==================== 用户优惠券状态 ==================== */

    /**
     * 未使用
     */
    public static final Integer STATUS_UNUSED = 0;

    /**
     * 已使用
     */
    public static final Integer STATUS_USED = 1;

    /**
     * 已过期
     */
    public static final Integer STATUS_EXPIRED = 2;
}
