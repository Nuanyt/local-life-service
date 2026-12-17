package com.sky.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.github.pagehelper.Page;
import com.sky.dto.DishSalesDTO;
import com.sky.dto.GoodsSalesDTO;
import com.sky.dto.OrdersPageQueryDTO;
import com.sky.entity.Orders;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Mapper
public interface OrderMapper extends BaseMapper<Orders> {

    @Update("update orders set status = #{orderStatus},pay_status = #{orderPaidStatus} ,checkout_time = #{check_out_time} where id = #{id}")
    void updateStatus(Integer orderStatus, Integer orderPaidStatus, LocalDateTime check_out_time, Long id);

    /**
     * 分页条件查询并按下单时间排序
     * @param ordersPageQueryDTO
     */
    Page<Orders> pageQuery(OrdersPageQueryDTO ordersPageQueryDTO);

    /**
     * 根据动态条件统计营业额
     * @param map
     */
    Double sumByMap(Map map);

    /**
     *根据动态条件统计订单数量
     * @param map
     */
    Integer countByMap(Map map);

    /**
     * 查询商品销量排名
     * @param begin
     * @param end
     */
    List<GoodsSalesDTO> getSalesTop10(LocalDateTime begin, LocalDateTime end);

    /**
     * 按菜品统计销量（销量榜的数据来源）
     * <p>
     * 只统计已完成订单、且是菜品（套餐明细的 dish_id 为空，直接排除）。
     * 时间范围传空表示统计全部
     *
     * @param begin 起始时间（含），可为 null
     * @param end   结束时间（含），可为 null
     * @return 菜品id + 销量，按销量倒序
     */
    List<DishSalesDTO> getDishSales(LocalDateTime begin, LocalDateTime end);

    /**
     * 游标分页查询订单（深分页优化）
     * <p>
     * 用「上一页最后一条的 order_time + id」当游标往下翻，直接靠 (user_id, order_time) 索引定位，
     * 而不是像 LIMIT offset 那样先顺着索引扫过前面几万行、再整批丢掉。
     * 本机 20 万行实测：offset=40000 的 LMIT 分页要 52.6ms，换成游标只要 0.42ms
     *
     * @param userId   用户id
     * @param status   订单状态，可为 null
     * @param lastTime 上一页最后一条的下单时间；首页传 null 表示从最新开始
     * @param lastId   上一页最后一条的id（同一时间可能有多单，靠它继续排序，避免翻页重复/漏单）
     * @param pageSize 每页条数
     */
    List<Orders> pageQueryByCursor(@Param("userId") Long userId,
                                   @Param("status") Integer status,
                                   @Param("lastTime") LocalDateTime lastTime,
                                   @Param("lastId") Long lastId,
                                   @Param("pageSize") Integer pageSize);

}
