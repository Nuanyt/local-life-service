package com.sky.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 评价（晒单）展示对象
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

    //评价人id
    private Long userId;

    //评分 1~5
    private Integer score;

    //评价内容
    private String content;

    //晒单图片（数据库里存的原样：多张用逗号分隔）
    private String images;

    //晒单图片（已经拆成列表，前端直接遍历渲染，不用自己 split）
    private List<String> imageList;

    //这一单点了哪些菜，逗号拼好的，列表卡片上直接显示
    private String dishNames;

    //点赞数
    private Integer likeCount;

    //当前用户是否已点赞
    private Boolean liked;

    //评价时间
    private LocalDateTime createTime;
}
