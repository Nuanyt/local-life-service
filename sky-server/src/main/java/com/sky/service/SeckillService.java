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

    /* ==================== 定时任务 ==================== */

    /**
     * 处理支付超时的秒杀订单：取消订单，并把占用的库存还回去
     * <p>
     * 秒杀订单超时不付款，用户既没拿到东西，Redis 里的库存和「已下单」标记却已经被占住了。
     * 不还回去的话这份库存就永远卖不出去，用户也没法重新抢 —— 这个方法就是做这件事
     *
     * @return 本次处理的订单数
     */
    int cancelTimeoutOrder();
}
