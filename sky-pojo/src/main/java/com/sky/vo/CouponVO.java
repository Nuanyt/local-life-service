package com.sky.vo;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 领券中心展示的优惠券
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ApiModel(description = "领券中心展示的优惠券")
public class CouponVO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("优惠券id")
    private Long id;

    @ApiModelProperty("优惠券名称")
    private String name;

    @ApiModelProperty("类型 1满减券 2折扣券")
    private Integer type;

    @ApiModelProperty("使用门槛金额")
    private BigDecimal threshold;

    @ApiModelProperty("满减金额")
    private BigDecimal discountAmount;

    @ApiModelProperty("折扣率")
    private BigDecimal discountRate;

    @ApiModelProperty("剩余数量")
    private Integer stock;

    @ApiModelProperty("可使用开始时间")
    private LocalDateTime startTime;

    @ApiModelProperty("可使用结束时间")
    private LocalDateTime endTime;

    @ApiModelProperty("使用说明")
    private String description;

    @ApiModelProperty("当前用户是否已领取")
    private Boolean received;
}
