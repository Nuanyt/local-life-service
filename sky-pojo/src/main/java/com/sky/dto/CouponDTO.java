package com.sky.dto;

import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@ApiModel(description = "优惠券新增与修改时传递的数据模型")
public class CouponDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("主键，修改时必填")
    private Long id;

    @ApiModelProperty("优惠券名称")
    private String name;

    @ApiModelProperty("类型 1满减券 2折扣券")
    private Integer type;

    @ApiModelProperty("使用门槛金额，0表示无门槛")
    private BigDecimal threshold;

    @ApiModelProperty("满减金额，满减券使用")
    private BigDecimal discountAmount;

    @ApiModelProperty("折扣率，折扣券使用，如0.85表示85折")
    private BigDecimal discountRate;

    @ApiModelProperty("发行总量")
    private Integer total;

    @ApiModelProperty("可使用开始时间，为空表示不限制")
    private LocalDateTime startTime;

    @ApiModelProperty("可使用结束时间，为空表示不限制")
    private LocalDateTime endTime;

    @ApiModelProperty("状态 0停用 1启用")
    private Integer status;

    @ApiModelProperty("使用说明")
    private String description;
}
