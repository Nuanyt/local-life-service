package com.sky.task;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.sky.constant.RedisConstant;
import com.sky.entity.Orders;
import com.sky.mapper.OrderMapper;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;

/**
 * 自定义定时任务，实现订单状态定时处理
 * <p>
 * 两个任务都套了 Redisson 分布式锁：多实例部署时 {@code @Scheduled} 会在每个实例上各触发一次，
 * 没锁的话同一批超时订单会被两个实例同时改成「已取消」，日志也会重复刷。
 * 抢不到锁的实例本次直接跳过，反正下一个周期还会再来
 */
@Component
@Slf4j
public class OrderTask {

    @Autowired
    private OrderMapper orderMapper;

    @Autowired
    private RedissonClient redissonClient;


    /**
     * 处理支付超时订单
     */
    @Scheduled(cron = "0 * * * * ?") // 每分钟触发一次
    public void processTimeoutOrder(){
        //锁按「这一分钟」这个周期持有：同周期的另一个实例一定抢不到，锁到期自动释放，不用主动解锁
        RLock lock = redissonClient.getLock(RedisConstant.LOCK_TASK_PREFIX + "order:timeout");
        if (!TaskLockUtil.tryLock(lock, RedisConstant.TASK_LEASE_SECONDS_1MIN)) {
            log.info("处理支付超时订单：其他实例正在执行，跳过本次");
            return;
        }

        log.info("处理支付超时订单：{}", new Date());

        LocalDateTime time = LocalDateTime.now().plusMinutes(-15);

        // select * from orders where status = 1 and seckill_activity_id is null and order_time < 当前时间-15分钟
        // 秒杀订单交给 SeckillOrderTask 处理：它除了取消订单，还要回补 Redis 里的库存。
        // 这里必须把秒杀订单排除掉，否则两边抢同一批订单，先被这个任务改成「已取消」之后，
        // 秒杀那边就再也捞不到它，那份库存会被白白占死
        List<Orders> ordersList = orderMapper.selectList(new LambdaQueryWrapper<Orders>()
                .isNull(Orders::getSeckillActivityId)
                .eq(Orders::getStatus, Orders.PENDING_PAYMENT)
                .lt(Orders::getOrderTime, time));
        if(ordersList != null && ordersList.size() > 0){
            ordersList.forEach(order -> {
                order.setStatus(Orders.CANCELLED);
                order.setCancelReason("支付超时，自动取消");
                order.setCancelTime(LocalDateTime.now());
                orderMapper.updateById(order);
            });
        }
    }

    /**
     * 处理“派送中”状态的订单
     */
    @Scheduled(cron = "0 0 1 * * ?") // 每晚凌晨1点查看前一天的触发一次
    public void processDeliveryOrder(){
        //一天只跑一次，锁租期给得比较长（半小时），足够把当天这次执行占住
        RLock lock = redissonClient.getLock(RedisConstant.LOCK_TASK_PREFIX + "order:delivery");
        if (!TaskLockUtil.tryLock(lock, RedisConstant.TASK_LEASE_SECONDS_DAILY)) {
            log.info("处理派送中订单：其他实例正在执行，跳过本次");
            return;
        }

        log.info("处理派送中订单：{}", new Date());
        // select * from orders where status = 4 and order_time < 当前时间-1小时
        LocalDateTime time = LocalDateTime.now().plusMinutes(-60);
        List<Orders> ordersList = orderMapper.selectList(new LambdaQueryWrapper<Orders>()
                .eq(Orders::getStatus, Orders.DELIVERY_IN_PROGRESS)
                .lt(Orders::getOrderTime, time));

        if(ordersList != null && ordersList.size() > 0){
            ordersList.forEach(order -> {
                order.setStatus(Orders.COMPLETED);
                orderMapper.updateById(order);
            });
        }
    }



}
