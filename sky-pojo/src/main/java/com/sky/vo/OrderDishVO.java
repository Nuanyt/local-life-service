package com.sky.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 订单里的一个菜品（还没评价时用它做"挑菜打分"的列表）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderDishVO implements Serializable {

    private static final long serialVersionUID = 1L;

    //菜品id
    private Long dishId;

    //菜品名称
    private String dishName;

    //菜品图片
    private String image;

    //这一单点了几份
    private Integer dishNumber;
}
