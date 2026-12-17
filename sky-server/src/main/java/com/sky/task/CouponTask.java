package com.sky.task;

import com.sky.constant.RedisConstant;
import com.sky.service.CouponService;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 优惠券到期结算任务
 * <p>
 * 优惠券模板的状态原本只有「停用 / 启用」两个值，管理员不手动点就永远不会变。
 * 但券是有有效期的：截止时间一到，这张券事实上已经不能领了，页面上却还显示「启用」，
 * 既容易让运营误判（以为还在投放），用户点下去也会被拦，体验两头都不好。
 * <p>
 * 所以这里加一个每分钟跑一次的任务，把「启用中 + 已过截止时间」的券自动置为「已结束」。
 * 管理端查询列表前还会再兜底调一次（见 CouponServiceImpl#pageQuery），
 * 万一任务还没轮到，打开页面看到的也是对的
 */
@Component
@Slf4j
public class CouponTask {

    @Autowired
    private RedissonClient redissonClient;

    @Autowired
    private CouponService couponService;

    /**
     * 每分钟结算一次到期优惠券
     * <p>
     * 加分布式锁：多实例部署时每个实例都会触发同一个任务，
     * 虽然这个任务做的是幂等的条件更新（重复执行也不会把数据改错），
     * 但没必要让 N 个实例每分钟都去扫一遍同一张表
     */
    @Scheduled(cron = "0 * * * * ?")
    public void finishExpiredCoupons() {
        RLock lock = redissonClient.getLock(RedisConstant.LOCK_TASK_PREFIX + "coupon:finish");
        if (!TaskLockUtil.tryLock(lock, RedisConstant.TASK_LEASE_SECONDS_1MIN)) {
            log.info("优惠券到期结算：其他实例正在执行，跳过本次");
            return;
        }

        try {
            int count = couponService.finishExpiredCoupons();
            //绝大多数周期一张都没有，只在真的结算到券时打日志，免得每分钟刷一行
            if (count > 0) {
                log.info("优惠券到期结算完成，本次置为已结束 {} 张", count);
            }
        } catch (Exception e) {
            //失败不影响其它任务，下个周期自然会重试
            log.error("优惠券到期结算失败，下个周期重试", e);
        }
    }
}
