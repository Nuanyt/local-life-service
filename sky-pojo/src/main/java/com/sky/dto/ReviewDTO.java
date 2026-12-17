package com.sky.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 提交评价
 * <p>
 * 评分是打在菜品上的：用户从这一单的菜品里挑几道，分别给分；
 * 没挑的菜不参与评分，也就没有对应的明细记录
 */
@Data
@ApiModel("提交评价参数")
public class ReviewDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("订单id")
    private Long orderId;

    @ApiModelProperty("选了哪几道菜、分别几分（至少一条）")
    private List<ReviewDishDTO> dishes;

    @ApiModelProperty("整单评价内容，可选")
    private String content;

    @ApiModelProperty("晒单图片URL列表，可选")
    private List<String> images;
}
