package com.sky.service;

import com.sky.dto.SeckillActivityDTO;
import com.sky.dto.SeckillOrderDTO;
import com.sky.dto.SeckillPageQueryDTO;
import com.sky.result.PageResult;
import com.sky.vo.SeckillActivityVO;
import com.sky.vo.SeckillOrderVO;

import java.util.List;

public interface SeckillService {

    /* ==================== 管理端 ==================== */

    /**
     * 新增秒杀活动
     *
     * @param seckillActivityDTO
     */
    void save(SeckillActivityDTO seckillActivityDTO);

    /**
     * 秒杀活动分页查询
     *
     * @param seckillPageQueryDTO
     * @return
     */
    PageResult pageQuery(SeckillPageQueryDTO seckillPageQueryDTO);

    /**
     * 查询活动详情，包含菜品与实时库存
     *
     * @param id
     * @return
     */
    SeckillActivityVO getById(Long id);

    /**
     * 修改秒杀活动
     *
     * @param seckillActivityDTO
     */
    void update(SeckillActivityDTO seckillActivityDTO);

    /**
     * 删除秒杀活动
     *
     * @param id
     */
    void delete(Long id);

    /**
     * 发布活动，把各菜品库存预热到 Redis
     *
     * @param id
     */
    void publish(Long id);

    /* ==================== 用户端 ==================== */

    /**
     * 查询可秒杀的活动（已发布且未结束）
     *
     * @return
     */
    List<SeckillActivityVO> listAvailable();

    /**
     * 查询活动详情
     *
     * @param id
     * @return
     */
    SeckillActivityVO detail(Long id);

    /**
     * 用户端：秒杀下单
     * <p>
     * 库存扣减与一人一单校验在 Lua 脚本里原子完成，这里负责前置校验和订单落库
     *
     * @param seckillOrderDTO
     * @return
     */
    SeckillOrderVO seckillOrder(SeckillOrderDTO seckillOrderDTO);
}
