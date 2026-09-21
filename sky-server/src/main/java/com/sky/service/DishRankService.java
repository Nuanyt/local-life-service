package com.sky.service;

import com.sky.vo.DishRankVO;

import java.util.List;

/**
 * 菜品排行榜
 * <p>
 * 两个维度：
 * - 人气榜（hot）：这段时间里被点赞的次数，数据来自点赞流水 ZSet
 * - 销量榜（sales）：这段时间里已完成订单的菜品份数，由定时任务从数据库同步
 * <p>
 * 三个周期：day 今日 / week 近 7 天 / all 累计
 */
public interface DishRankService {

    /**
     * 查询排行榜
     *
     * @param type      榜单维度：hot 人气 / sales 销量
     * @param period    统计周期：day 今日 / week 近7天 / all 累计
     * @param limit     返回条数，不传默认 10，最大 50
     * @param fillLiked 是否回填「当前登录者有没有给这道菜点过赞」。
     *                  用户端要，管理端不要：管理端登录的是员工，
     *                  BaseContext 里是员工id，拿去查用户点赞没有意义
     * @return 按分值倒序的榜单
     */
    List<DishRankVO> list(String type, String period, Integer limit, boolean fillLiked);

    /**
     * 重新计算三个周期的销量榜并覆盖写入 Redis
     * <p>
     * 由定时任务调用；服务启动时也先跑一次，免得刚启动榜单是空的
     *
     * @return 写入的榜单条数合计，方便看日志
     */
    int syncSalesRank();
}
