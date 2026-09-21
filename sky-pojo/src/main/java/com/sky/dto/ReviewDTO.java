package com.sky.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 提交评价
 */
@Data
@ApiModel("提交评价参数")
public class ReviewDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    //订单id
    @ApiModelProperty("订单id")
    private Long orderId;

    //评分 1~5
    @ApiModelProperty("评分 1~5")
    private Integer score;

    //评价内容
    @ApiModelProperty("评价内容")
    private String content;

    //晒单图片URL列表
    @ApiModelProperty("晒单图片URL列表")
    private List<String> images;
}
