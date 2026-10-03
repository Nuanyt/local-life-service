package com.sky.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.github.pagehelper.Page;
import com.sky.dto.CouponPageQueryDTO;
import com.sky.entity.Coupon;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface CouponMapper extends BaseMapper<Coupon> {

    /**
     * 优惠券分页查询
     *
     * @param couponPageQueryDTO
     * @return
     */
    Page<Coupon> pageQuery(CouponPageQueryDTO couponPageQueryDTO);

    /**
     * 查询当前可领取的优惠券：启用中，且已经到开始时间、还没过结束时间
     *
     * @param now 当前时间
     * @return
     */
    List<Coupon> listAvailable(@Param("now") LocalDateTime now);

    /**
     * 扣减优惠券库存
     * <p>
     * where 里带上 stock &gt; 0 这个条件，由数据库的行级锁保证并发领取时不会超发，
     * 库存已经为 0 时更新影响行数为 0，调用方据此判断是否领完
     *
     * @param id 优惠券id
     * @return 影响行数
     */
    int deductStock(Long id);

    /**
     * 把到期了的启用中优惠券置为「已结束」
     * <p>
     * where 里带上 status = 1，只动还处于启用中的券：
     * 管理员手动停用过的券（status = 0）到点后仍然是停用，不能被这里改掉；
     * 没设结束时间（end_time 为 null）的长期券同样不满足条件
     *
     * @param now 当前时间
     * @return 影响行数
     */
    int finishExpired(@Param("now") LocalDateTime now);
}
