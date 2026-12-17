package com.sky.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 菜品点赞结果
 * <p>
 * 点赞、取消点赞、查询状态三个接口都返回这个结构，
 * 前端拿到的永远是「操作完之后的最新状态」，不用自己猜
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DishLikeVO implements Serializable {

    private static final long serialVersionUID = 1L;

    //菜品id
    private Long dishId;

    //菜品名称
    private String dishName;

    //菜品图片
    private String dishImage;

    //当前用户是否已点赞
    private Boolean liked;

    //这道菜一共有多少人点过赞
    private Integer likeCount;
}
