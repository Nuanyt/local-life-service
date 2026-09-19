package com.sky.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

@Data
@ApiModel(description = "秒杀活动新增与修改时传递的数据模型")
public class SeckillActivityDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键，修改时必填")
    private Long id;

    @ApiModelProperty("活动名称")
    private String name;

    @ApiModelProperty("秒杀开始时间")
    private LocalDateTime beginTime;

    @ApiModelProperty("秒杀结束时间")
    private LocalDateTime endTime;

    @ApiModelProperty("活动说明")
    private String description;

    @ApiModelProperty("参与秒杀的菜品列表")
    private List<SeckillDishDTO> dishes;
}
