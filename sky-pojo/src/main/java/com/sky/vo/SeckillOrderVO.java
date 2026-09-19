package com.sky.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 秒杀下单结果
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ApiModel(description = "秒杀下单结果")
public class SeckillOrderVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("订单id")
    private Long orderId;

    @ApiModelProperty("订单号")
    private String orderNumber;

    @ApiModelProperty("秒杀价，也就是该订单的应付金额")
    private BigDecimal amount;

    @ApiModelProperty("是否还在排队落库：true 表示抢到了、订单正在生成，前端提示用户稍后到订单列表查看")
    private Boolean queued;
}
