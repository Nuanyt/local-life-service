package com.sky.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sky.entity.ReviewDish;
import org.apache.ibatis.annotations.Mapper;

/**
 * 评价的菜品评分明细
 * <p>
 * 只有最普通的按条件查/插入，MP 的 BaseMapper 已经够用，不需要额外的 XML
 */
@Mapper
public interface ReviewDishMapper extends BaseMapper<ReviewDish> {
}
