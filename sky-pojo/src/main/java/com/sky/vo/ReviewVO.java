package com.sky.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 评价展示对象
 * <p>
 * 评分不在这里，在 {@link #dishReviews} 里逐菜给出；
 * {@link #avgScore} 是这些菜品评分的平均分，给列表展示星级用的
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    //订单id
    private Long orderId;

    //订单号（商家端按订单查看时显示用）
    private String orderNumber;

    //评价人id
    private Long userId;

    //整单评价内容（可选）
    private String content;

    //晒单图片（数据库里存的原样：多张用逗号分隔）
    private String images;

    //晒单图片（已经拆成列表，前端直接遍历渲染，不用自己 split）
    private List<String> imageList;

    //这一单点了哪些菜，逗号拼好的
    private String dishNames;

    //参与评分的菜品数
    private Integer dishCount;

    //平均分：这些菜品评分的平均值（保留一位小数）
    private Double avgScore;

    //按菜品分开的评分与评价
    private List<ReviewDishVO> dishReviews;

    //点赞数
    private Integer likeCount;

    //当前用户是否已点赞
    private Boolean liked;

    //评价时间
    private LocalDateTime createTime;
}
