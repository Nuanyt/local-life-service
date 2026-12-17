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
 * 订单评价
 * <p>
 * 评分不在这张表上：用户是给「选中的某几道菜」分别打分的，
 * 明细在 {@link ReviewDish}，这里的 content/images 是整单层面的补充（都可以为空）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("review")
public class Review implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    //被评价的订单id（一个订单只能评价一次）
    private Long orderId;

    //评价人
    private Long userId;

    //整单评价内容（可选）
    private String content;

    //晒单图片，多张用逗号分隔
    private String images;

    //状态 1正常 0已隐藏
    private Integer status;

    //公共字段由 MyMetaObjectHandler 自动填充
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableField(fill = FieldFill.INSERT)
    private Long createUser;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateUser;
}
