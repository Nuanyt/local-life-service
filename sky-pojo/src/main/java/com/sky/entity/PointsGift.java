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
import java.time.LocalDateTime;

/**
 * 积分兑换奖励配置
 * <p>
 * type = 1 小礼品 / 2 折扣券 / 3 菜品；target_id 按类型指向 coupon.id / dish.id（礼品为空）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("points_gift")
public class PointsGift implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    //奖励名称
    private String name;

    //类型 1小礼品 2折扣券 3菜品
    private Integer type;

    //兑换所需积分
    private Integer points;

    //库存，-1 表示不限量
    private Integer stock;

    //状态 1启用 0停用
    private Integer status;

    //关联id：券id / 菜品id（礼品为空）
    private Long targetId;

    //说明
    private String description;

    //创建时间
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    //更新时间
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
