package com.sky.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 秒杀活动
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ApiModel(description = "秒杀活动")
public class SeckillActivityVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("活动id")
    private Long id;

    @ApiModelProperty("活动名称")
    private String name;

    @ApiModelProperty("秒杀开始时间")
    private LocalDateTime beginTime;

    @ApiModelProperty("秒杀结束时间")
    private LocalDateTime endTime;

    @ApiModelProperty("发布状态 0未发布 1已发布")
    private Integer status;

    @ApiModelProperty("运行状态 0未开始 1进行中 2已结束")
    private Integer runningStatus;

    @ApiModelProperty("活动说明")
    private String description;

    @ApiModelProperty("活动中的菜品")
    private List<SeckillDishVO> dishes;
}
