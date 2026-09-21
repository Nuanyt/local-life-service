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
 * 积分流水
 * <p>
 * type = 1 获得 / 2 消耗；points 恒为正数，含义由 type 决定；balance 是这笔变动之后的余额
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("user_points")
public class UserPoints implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    //用户id
    private Long userId;

    //类型 1获得 2消耗
    private Integer type;

    //变动积分（正数）
    private Integer points;

    //变动后的余额
    private Integer balance;

    //来源：sign签到 / exchange兑换
    private String source;

    //备注
    private String remark;

    //创建时间
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
