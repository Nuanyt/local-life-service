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

    /* ==================== 优惠券模板状态 ==================== */

    /**
     * 停用（管理员手动关掉）
     * <p>
     * 与 {@code StatusConstant.DISABLE} 是同一个值，这里再声明一份是为了让
     * 「优惠券模板状态」在本类里自成体系，读代码时不用到处跳
     */
    public static final Integer TEMPLATE_STATUS_DISABLED = 0;

    /**
     * 启用中
     */
    public static final Integer TEMPLATE_STATUS_ENABLED = 1;

    /**
     * 已结束
     * <p>
     * 到达截止时间后由定时任务自动置入，管理员不用手动点。
     * 和「停用」的区别是：停用是人为关的、截止时间还没到；已结束是券自己到期了。
     * 这两种状态都不该再出现在领券中心，也不允许再被启用
     */
    public static final Integer TEMPLATE_STATUS_FINISHED = 2;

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
