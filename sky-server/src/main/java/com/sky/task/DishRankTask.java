package com.sky.task;

import com.sky.constant.RedisConstant;
import com.sky.service.DishRankService;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.util.Date;

/**
 * 销量榜同步任务
 * <p>
 * 为什么销量要走定时任务，而不是像人气榜那样查询时现算：
 * 销量得对 order / order_detail 做 group by 聚合，一道菜一道菜地扫订单明细，
 * 而榜单是典型的「读多写少」——每个用户点开榜单都要算一遍就太亏了。
 * 所以定时算一次写进 ZSet，之后所有请求都是 O(logN) 的 ZREVRANGE
 * <p>
 * 代价是数据有延迟（最长一个同步周期），对榜单这种场景完全可以接受
 */
@Component
@Slf4j
public class DishRankTask {

    @Autowired
    private DishRankService dishRankService;

    @Autowired
    private RedissonClient redissonClient;

    /**
     * 服务启动先同步一次
     * <p>
     * 不加这一步的话，刚重启完要等一个同步周期（5 分钟）销量榜才不是空的。
     * 失败只记日志、不能让启动挂掉：榜单纯粹是展示功能，起不来也不该影响点餐
     * <p>
     * 这里刻意**不加分布式锁**：它只在应用启动时执行一次，多实例同时启动各算各的也无所谓
     * （service 里是「先算完再覆盖」，算两遍结果一样），加锁反而会让后启动的实例捞不到锁、
     * 白白错过一次预热
     */
    @PostConstruct
    public void initSalesRank() {
        try {
            int count = dishRankService.syncSalesRank();
            log.info("启动时同步销量榜完成，共写入 {} 条", count);
        } catch (Exception e) {
            log.error("启动时同步销量榜失败，稍后由定时任务重试", e);
        }
    }

    /**
     * 每 5 分钟同步一次销量榜（day / week / all 三个口径一起重算）
     * <p>
     * 加分布式锁：多实例下这个任务会被同时触发，整表聚合算两遍纯属浪费。
     * 锁按 5 分钟的周期持有，同周期的第二个实例抢不到，下一个周期开始时锁已过期
     */
    @Scheduled(cron = "0 */5 * * * ?")
    public void syncSalesRank() {
        RLock lock = redissonClient.getLock(RedisConstant.LOCK_TASK_PREFIX + "dishRank:sales");
        if (!TaskLockUtil.tryLock(lock, RedisConstant.TASK_LEASE_SECONDS_5MIN)) {
            log.info("同步销量榜：其他实例正在执行，跳过本次");
            return;
        }

        try {
            log.info("同步销量榜：{}", new Date());
            int count = dishRankService.syncSalesRank();
            log.info("同步销量榜完成，共写入 {} 条", count);
        } catch (Exception e) {
            //同步失败保留上一版榜单，总比把榜单清空强（service 里也是算完才覆盖）
            log.error("同步销量榜失败，保留上一版数据", e);
        }
    }
}
