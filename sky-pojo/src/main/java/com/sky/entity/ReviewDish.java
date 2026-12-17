package com.sky.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 订单评价-菜品评分明细
 * <p>
 * 一次评价里，用户只会给「自己选中的那几道菜」打分；
 * 没选的菜在这张表里**没有记录**，这本身就是「不参与评分」，
 * 不用再拿一个字段去标记"未参与"
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("review_dish")
public class ReviewDish implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    //所属的订单评价id
    private Long reviewId;

    //订单id（冗余，便于直接按订单查）
    private Long orderId;

    //菜品id
    private Long dishId;

    //菜品名称（下单时的名称，冗余存一份，菜品改名/删除后历史评价还能原样显示）
    private String dishName;

    //这一单点了几份
    private Integer dishNumber;

    //这个菜的评分 1~5
    private Integer score;

    //针对这个菜的评价
    private String content;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
