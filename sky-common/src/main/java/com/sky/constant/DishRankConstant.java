package com.sky.constant;

/**
 * 排行榜相关常量
 */
public class DishRankConstant {

    /**
     * 榜单维度：人气（数据来源 = 点赞流水）
     */
    public static final String TYPE_HOT = "hot";

    /**
     * 榜单维度：销量（数据来源 = 已完成订单的菜品份数）
     */
    public static final String TYPE_SALES = "sales";

    /**
     * 统计周期：今日（今天 00:00 到现在）
     */
    public static final String PERIOD_DAY = "day";

    /**
     * 统计周期：近 7 天（含今天，往前推 6 天）
     * <p>
     * 刻意用「滚动 7 天」而不是「本周一至今」：滚动窗口随时看到完整的 7 天，
     * 不会出现周一早上榜单几乎是空的那种尴尬
     */
    public static final String PERIOD_WEEK = "week";

    /**
     * 统计周期：累计（全部历史数据）
     */
    public static final String PERIOD_ALL = "all";

    /**
     * 「近 7 天」窗口的天数
     */
    public static final int WEEK_DAYS = 7;

    /**
     * 销量榜 Key 的兜底过期时间
     * <p>
     * 定时任务每次同步都是「先删后写」全量覆盖，正常情况下数据一直是新的；
     * 这个 TTL 只是兜底：万一任务挂了很久，过期的数据总比一直留着强
     */
    public static final long SALES_RANK_TTL_DAYS = 8L;
}
