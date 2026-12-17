package com.sky.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sky.entity.PointsGift;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface PointsGiftMapper extends BaseMapper<PointsGift> {

    /**
     * 扣减奖励库存（条件更新：库存为 0 时影响行数为 0，天然防超兑）
     * <p>
     * stock = -1 表示不限量，不扣减、恒成功
     *
     * @param id 奖励配置id
     * @return 影响行数，0 表示已兑完
     */
    @Update("update points_gift set stock = stock - 1 where id = #{id} and stock > 0")
    int deductStock(@Param("id") Long id);

    /**
     * 回补库存（兑换发放失败时把库存还回去）
     */
    @Update("update points_gift set stock = stock + 1 where id = #{id} and stock >= 0")
    int returnStock(@Param("id") Long id);
}
