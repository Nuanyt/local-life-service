package com.sky.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;

@Data
@ApiModel(description = "秒杀下单时传递的数据模型")
public class SeckillOrderDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("秒杀活动id")
    private Long activityId;

    @ApiModelProperty("菜品id")
    private Long dishId;
}
