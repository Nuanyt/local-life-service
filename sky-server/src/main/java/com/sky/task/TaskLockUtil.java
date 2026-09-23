package com.sky.task;

import org.redisson.api.RLock;

import java.util.concurrent.TimeUnit;

/**
 * 定时任务的分布式锁小工具
 * <p>
 * 单机部署时 {@code @Scheduled} 只触发一次，加不加锁都一样；
 * 一旦部署成多实例，每个实例都会各自触发同一个任务，任务体就被重复执行了。
 * 这里用 Redisson 锁保证**同一个周期内只有一个实例真正干活**，其余实例直接跳过
 * （跳过而不是排队等待：定时任务下一周期还会再来，没必要让线程堵在这里）。
 * <p>
 * ⚠️ 本工具**故意只提供抢锁、不提供解锁**：
 * 这类任务跑完只要几毫秒，如果跑完就 unlock，另一个实例晚几毫秒触发时锁早就没了，
 * 照样会重复执行一遍（本地实测踩过：先到的实例 5ms 完成并释放，后到的 7ms 才来，两边都跑了）。
 * 所以锁的租期按「任务周期」来设，让锁把整个周期占住，到期由 Redis 自动释放
 */
public class TaskLockUtil {

    private TaskLockUtil() {
    }

    /**
     * 尝试抢任务锁：不等待，抢不到立刻返回 false
     *
     * @param leaseSeconds 持有时间，按任务周期传（见 {@code RedisConstant.TASK_LEASE_SECONDS_*}）
     * @return true 表示抢到了，可以执行任务体
     */
    public static boolean tryLock(RLock lock, long leaseSeconds) {
        try {
            //waitTime 传 0：不等，抢不到说明别的实例正在执行
            //leaseSeconds：锁持有到租期结束，不主动释放（原因见类注释）
            return lock.tryLock(0, leaseSeconds, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            //被中断就当作没抢到：置回中断标记，让调用方跳过本次
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
