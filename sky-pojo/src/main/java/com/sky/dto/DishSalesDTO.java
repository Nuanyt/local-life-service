package com.sky.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 菜品销量统计结果（按菜品id分组）
 * <p>
 * 和 GoodsSalesDTO 的区别：那个是按菜品**名称**分组、给报表用的；
 * 榜单要往 ZSet 里写 member，必须拿到 dish_id，所以单独来一个
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DishSalesDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    //菜品id
    private Long dishId;

    //销量（已完成订单里该菜品的份数合计）
    private Integer sales;
}
