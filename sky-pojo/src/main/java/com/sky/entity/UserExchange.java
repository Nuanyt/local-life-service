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
 * 积分兑换记录
 * <p>
 * 冗余 name/type/points 快照，奖励以后被下架或改名，历史兑换记录仍能原样显示
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("user_exchange")
public class UserExchange implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.AUTO)
    private Long id;

    //用户id
    private Long userId;

    //兑换的奖励配置id
    private Long giftId;

    //奖励名称快照
    private String giftName;

    //奖励类型快照 1礼品 2折扣券 3菜品
    private Integer giftType;

    //消耗的积分
    private Integer points;

    //发放的券id / 菜品id
    private Long targetId;

    //状态 1已发放 0待发放
    private Integer status;

    //创建时间
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
