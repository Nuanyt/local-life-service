package com.sky.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 优惠券模板
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("coupon")
public class Coupon implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    //优惠券名称
    private String name;

    //类型 1满减券 2折扣券
    private Integer type;

    //使用门槛金额，0表示无门槛
    private BigDecimal threshold;

    //满减金额，满减券使用
    private BigDecimal discountAmount;

    //折扣率，折扣券使用，如0.85表示85折
    private BigDecimal discountRate;

    //发行总量
    private Integer total;

    //剩余数量
    private Integer stock;

    //可使用开始时间，为空表示不限制
    private LocalDateTime startTime;

    //可使用结束时间，为空表示不限制
    private LocalDateTime endTime;

    //状态 0停用 1启用
    private Integer status;

    //使用说明
    private String description;

    //创建时间
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    //更新时间
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    //创建人
    @TableField(fill = FieldFill.INSERT)
    private Long createUser;

    //修改人
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateUser;
}
