package com.sky.task;

import com.sky.constant.RedisConstant;
import com.sky.service.SeckillService;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Date;

/**
 * 秒杀订单的定时任务
 * <p>
 * 和 {@link OrderTask} 的分工：OrderTask 管普通订单（超时只改状态），
 * 这个任务管秒杀订单（超时除了改状态，还要把 Redis 里的库存和「已下单」标记还回去）。
 * 所以 OrderTask 里刻意把秒杀订单排除掉了，两边不会抢同一批订单
 * <p>
 * 同样加了分布式锁：库存回补这种「改库 + 改 Redis」的操作被两个实例各做一遍，
 * 就会出现库存被还回去两次（超卖）
 */
@Component
@Slf4j
public class SeckillOrderTask {

    @Autowired
    private SeckillService seckillService;

    @Autowired
    private RedissonClient redissonClient;

    /**
     * 处理支付超时的秒杀订单：取消订单 + 回补库存
     * <p>
     * 每分钟跑一次，和 OrderTask 的普通订单超时处理同一个节奏。
     * 具体做了哪些事、为什么这么排顺序，看 SeckillServiceImpl#cancelTimeoutOrder
     */
    @Scheduled(cron = "0 * * * * ?")
    public void processTimeoutOrder() {
        //锁按「这一分钟」这个周期持有：同周期的另一个实例一定抢不到，锁到期自动释放
        RLock lock = redissonClient.getLock(RedisConstant.LOCK_TASK_PREFIX + "seckill:timeout");
        if (!TaskLockUtil.tryLock(lock, RedisConstant.TASK_LEASE_SECONDS_1MIN)) {
            log.info("处理支付超时的秒杀订单：其他实例正在执行，跳过本次");
            return;
        }

        log.info("处理支付超时的秒杀订单：{}", new Date());
        seckillService.cancelTimeoutOrder();
    }
}
