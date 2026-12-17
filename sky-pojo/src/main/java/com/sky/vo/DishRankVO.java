package com.sky.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 排行榜里的一项
 * <p>
 * 人气榜和销量榜共用这个结构：`type` 决定 `score` 的含义
 * （人气榜是点赞数，销量榜是销量），前端按同一个模板渲染就行
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DishRankVO implements Serializable {

    private static final long serialVersionUID = 1L;

    //名次，从 1 开始
    private Integer rank;

    //菜品id
    private Long dishId;

    //菜品名称
    private String dishName;

    //菜品图片
    private String dishImage;

    //菜品单价
    private BigDecimal price;

    //分值：人气榜=点赞数，销量榜=销量
    private Integer score;

    //当前用户是否给这道菜点过赞（人气榜和销量榜都带上，方便列表里直接显示 ♥）
    private Boolean liked;
}
