package com.sky.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;

/**
 * 单个菜品的评分与评价
 */
@Data
@ApiModel("菜品评分")
public class ReviewDishDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("菜品id，必须属于这个订单")
    private Long dishId;

    @ApiModelProperty("这个菜的评分 1~5")
    private Integer score;

    @ApiModelProperty("针对这个菜的评价，可选")
    private String content;
}
