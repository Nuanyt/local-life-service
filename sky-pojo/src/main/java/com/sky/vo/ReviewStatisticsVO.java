package com.sky.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 评价汇总（商家端评价查看页顶部的汇总信息）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewStatisticsVO implements Serializable {

    private static final long serialVersionUID = 1L;

    //评价总数（按订单计）
    private Long reviewCount;

    //菜品评分总条数（一次评价可能给多道菜打分）
    private Long dishReviewCount;

    //所有菜品评分的平均分，保留一位小数
    private Double avgScore;

    //1~5 分各有多少条，用于画星级分布
    private List<ScoreDistributionVO> distribution;
}
