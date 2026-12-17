package com.sky.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 待评价的订单（已完成、还没有评价过）
 * <p>
 * 写评价页先把它列出来；{@link #dishes} 是这一单的菜品清单，
 * 用户从中挑几道菜分别打分，没挑的就不参与评分
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PendingReviewVO implements Serializable {

    private static final long serialVersionUID = 1L;

    //订单id
    private Long orderId;

    //订单号
    private String number;

    //下单时间
    private LocalDateTime orderTime;

    //订单金额
    private BigDecimal amount;

    //这一单点了哪些菜，逗号拼好的
    private String dishNames;

    //取第一个菜的图片给卡片当缩略图
    private String dishImage;

    //这一单的菜品清单（挑菜打分用）
    private List<OrderDishVO> dishes;
}
