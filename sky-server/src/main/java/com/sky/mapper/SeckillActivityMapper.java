package com.sky.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.github.pagehelper.Page;
import com.sky.dto.SeckillPageQueryDTO;
import com.sky.entity.SeckillActivity;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SeckillActivityMapper extends BaseMapper<SeckillActivity> {

    /**
     * 秒杀活动分页查询
     *
     * @param seckillPageQueryDTO
     * @return
     */
    Page<SeckillActivity> pageQuery(SeckillPageQueryDTO seckillPageQueryDTO);
}
