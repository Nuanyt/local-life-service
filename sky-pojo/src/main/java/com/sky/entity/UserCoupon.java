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
 * 用户领取的优惠券
 * <p>
 * 表上有 (coupon_id, user_id) 唯一索引，作为「一人一券」的数据库兜底
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("user_coupon")
public class UserCoupon implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    //优惠券模板id
    private Long couponId;

    //用户id
    private Long userId;

    //状态 0未使用 1已使用 2已过期
    private Integer status;

    //使用的订单id
    private Long orderId;

    //使用时间
    private LocalDateTime usedTime;

    //领取时间
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
