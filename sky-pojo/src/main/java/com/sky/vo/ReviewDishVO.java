package com.sky.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 评价里的一条菜品评分（商家端"按订单查看各菜品评分"用的就是它）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewDishVO implements Serializable {

    private static final long serialVersionUID = 1L;

    //菜品id
    private Long dishId;

    //菜品名称（下单时的名称）
    private String dishName;

    //这一单点了几份
    private Integer dishNumber;

    //这个菜的评分 1~5
    private Integer score;

    //针对这个菜的评价内容
    private String content;
}
