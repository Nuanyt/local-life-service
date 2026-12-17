package com.sky.utils;

import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.util.Collections;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * 自己手写的 Redis 分布式锁，保留下来作为「锁的演进路线」对照
 * <p>
 * 演进路线（面试可以照着讲）：
 * 1、单机：直接 synchronized 或 ReentrantLock。只在同一个 JVM 里互斥，服务一扩成多实例就失效
 * 2、多实例：把锁挪到 Redis 上用 SETNX 抢。多实例都能看到同一把 Key，互斥成立。
 * 但自己写有三个绕不开的问题，这个类里分别做了处理：
 * - 业务没跑完锁就过期了，别的线程拿到锁；前一个线程执行完还会把别人的锁删掉
 * → 值里存一个唯一标识，删之前先比对（下面用的是 UUID）
 * - 比对和删除是两步，比对通过、删除之前锁刚好过期，仍然会误删 → 删除必须用 Lua 一次执行完
 * - 锁不可重入、抢不到只能失败返回、且没有自动续期
 * 3、所以业务代码统一用 Redisson：可重入、看门狗自动续期、加解锁都是 Lua，还提供读写锁/联锁等
 * <p>
 * 注意：本类只做演进对照，业务里不要用（见 {@code SeckillServiceImpl} 的锁实现）
 */
@Slf4j
public class SimpleRedisLock {

    /**
     * 解锁脚本：先比对值是不是自己加的那把锁，是才删
     * <p>
     * 比对 + 删除必须在 Redis 里一次执行完，否则比对通过、下发删除命令之前锁刚好过期，
     * 就会把后来者加的锁给删掉
     */
    private static final DefaultRedisScript<Long> UNLOCK_SCRIPT;

    static {
        UNLOCK_SCRIPT = new DefaultRedisScript<>();
        UNLOCK_SCRIPT.setScriptText("if (redis.call('get', KEYS[1]) == ARGV[1]) then "
                + "return redis.call('del', KEYS[1]) end return 0");
        UNLOCK_SCRIPT.setResultType(Long.class);
    }

    /**
     * 锁的名称，最终拼成 Redis 里的 Key
     */
    private final String name;

    private final StringRedisTemplate stringRedisTemplate;

    /**
     * 锁的值：标识「这把锁是谁加的」，释放时用它比对，避免误删别人的锁
     */
    private final String value = UUID.randomUUID().toString();

    public SimpleRedisLock(String name, StringRedisTemplate stringRedisTemplate) {
        this.name = name;
        this.stringRedisTemplate = stringRedisTemplate;
    }

    /**
     * 尝试加锁，抢不到直接返回 false（不自旋等待）
     *
     * @param timeoutSec 锁的自动过期时间（秒）：服务宕机时锁不会一直挂着
     * @return 是否加锁成功
     */
    public boolean tryLock(long timeoutSec) {
        Boolean success = stringRedisTemplate.opsForValue()
                .setIfAbsent(name, value, timeoutSec, TimeUnit.SECONDS);
        return Boolean.TRUE.equals(success);
    }

    /**
     * 释放锁：值对得上才删
     */
    public void unlock() {
        stringRedisTemplate.execute(UNLOCK_SCRIPT, Collections.singletonList(name), value);
    }
}
