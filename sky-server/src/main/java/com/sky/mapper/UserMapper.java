package com.sky.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sky.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.util.Map;

@Mapper
public interface UserMapper extends BaseMapper<User> {

    /**
     * 根据动态条件统计用户数量
     * @param map
     * @return
     */
    Integer countByMap(Map map);

    /**
     * 扣减积分（条件更新：积分不足时影响行数为 0，天然防并发超扣）
     *
     * @param id     用户id
     * @param points 要扣的积分
     * @return 影响行数，0 表示积分不足
     */
    @Update("update `user` set points = points - #{points} where id = #{id} and points >= #{points}")
    int deductPoints(@Param("id") Long id, @Param("points") int points);

    /**
     * 增加积分
     *
     * @param id     用户id
     * @param points 要加的积分
     * @return 影响行数
     */
    @Update("update `user` set points = points + #{points} where id = #{id}")
    int addPoints(@Param("id") Long id, @Param("points") int points);
}
