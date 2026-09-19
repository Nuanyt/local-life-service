package com.sky.dto;

import lombok.Data;

import java.io.Serializable;

@Data
public class SeckillPageQueryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    //页码
    private int page;

    //每页记录数
    private int pageSize;

    //活动名称，模糊查询
    private String name;

    //状态 0未发布 1已发布
    private Integer status;
}
