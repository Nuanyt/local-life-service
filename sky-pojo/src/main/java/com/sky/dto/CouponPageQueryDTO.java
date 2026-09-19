package com.sky.dto;

import lombok.Data;

import java.io.Serializable;

@Data
public class CouponPageQueryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    //页码
    private int page;

    //每页记录数
    private int pageSize;

    //优惠券名称，模糊查询
    private String name;

    //类型 1满减券 2折扣券
    private Integer type;

    //状态 0停用 1启用
    private Integer status;
}
