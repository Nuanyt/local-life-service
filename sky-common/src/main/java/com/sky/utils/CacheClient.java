package com.sky.utils;

import com.sky.constant.RedisConstant;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.UUID;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

/**
 * Redis 缓存工具类，把缓存穿透、缓存击穿的通用防护逻辑封装成可复用的泛型方法
 * <p>
 * 提供四种写入/查询方式：
 * <ul>
 *     <li>{@link #set}：普通写入，带过期时间</li>
 *     <li>{@link #queryWithPassThrough}：空值缓存防穿透，数据库没有数据时写空值标记</li>
 *     <li>{@link #queryWithMutex}：互斥锁防击穿，未命中时只放一个线程查库重建</li>
 *     <li>{@link #queryWithLogicalExpire}：逻辑过期防击穿，热点 Key 永不过期，异步重建</li>
 * </ul>
 * 数据库回源统一通过 {@link Function} 回调交给调用方实现，工具类不关心具体业务。
 */
@Slf4j
public class CacheClient {

    /**
     * 空值标记。数据库中没有对应数据时写入缓存，避免同一个不存在的 id 反复打库
     * <p>
     * 注意：如果业务数据本身可能是空字符串，会与空值标记混淆，此时请改用其他标记值
     */
    private static final String NULL_VALUE = "";

    /**
     * 释放锁的 Lua 脚本：先比对锁的值，只有持有者才能删除，避免误删其他线程的锁
     */
    private static final String UNLOCK_SCRIPT =
            "if redis.call('get', KEYS[1]) == ARGV[1] then return redis.call('del', KEYS[1]) else return 0 end";

    /**
     * 抢锁失败后的重试间隔
     */
    private static final long LOCK_RETRY_INTERVAL_MILLIS = 50L;

    /**
     * 逻辑过期缓存重建使用的线程池，重建过程异步执行，不阻塞当前请求
     */
    private static final AtomicInteger REBUILD_THREAD_INDEX = new AtomicInteger(1);

    private static final ExecutorService CACHE_REBUILD_EXECUTOR = new ThreadPoolExecutor(
            2, 4, 60L, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(500),
            runnable -> {
                Thread thread = new Thread(runnable, "cache-rebuild-" + REBUILD_THREAD_INDEX.getAndIncrement());
                thread.setDaemon(true);
                return thread;
            },
            new ThreadPoolExecutor.CallerRunsPolicy());

    private final RedisTemplate<String, Object> redisTemplate;
    private final StringRedisTemplate stringRedisTemplate;

    public CacheClient(RedisTemplate<String, Object> redisTemplate, StringRedisTemplate stringRedisTemplate) {
        this.redisTemplate = redisTemplate;
        this.stringRedisTemplate = stringRedisTemplate;
    }

    /**
     * 基础过期时间上叠加 1~{@link RedisConstant#CACHE_TTL_RANDOM_MINUTES} 分钟的随机抖动
     * <p>
     * 让同一批写入的缓存 Key 不在同一时刻失效，避免它们集体失效时大量请求同时打到数据库（缓存雪崩）
     *
     * @param baseTtl 基础过期时间
     * @return 叠加随机抖动后的过期时间
     */
    public static Duration randomTtl(Duration baseTtl) {
        long randomMinutes = ThreadLocalRandom.current()
                .nextLong(1, RedisConstant.CACHE_TTL_RANDOM_MINUTES + 1);
        return baseTtl.plusMinutes(randomMinutes);
    }

    /**
     * 将任意对象写入缓存并设置过期时间
     *
     * @param key   缓存 Key
     * @param value 缓存数据
     * @param ttl   过期时间
     */
    public void set(String key, Object value, Duration ttl) {
        redisTemplate.opsForValue().set(key, value, ttl);
    }

    /**
     * 以「逻辑过期」的形式写入缓存，是 {@link #queryWithLogicalExpire} 的配套写入方法
     * <p>
     * 与普通 {@link #set} 不同，这里接收的是 Key 前缀与业务 id（内部拼接），
     * 保证同一份数据预热和查询用的是同一个 Key。
     * Key 不设置物理过期时间，过期时间记在 value 里，由 {@link #queryWithLogicalExpire} 判断
     *
     * @param keyPrefix 缓存 Key 前缀
     * @param id        业务 id
     * @param value     缓存数据
     * @param ttl       逻辑过期时间
     */
    public <ID> void setWithLogicalExpire(String keyPrefix, ID id, Object value, Duration ttl) {
        RedisData redisData = new RedisData();
        redisData.setData(value);
        redisData.setExpireTime(LocalDateTime.now().plus(ttl));
        redisTemplate.opsForValue().set(keyPrefix + id, redisData);
    }

    /**
     * 查询缓存，未命中则回源数据库；数据库没有数据时写入空值缓存，防止缓存穿透
     *
     * @param keyPrefix  缓存 Key 前缀
     * @param id         业务 id
     * @param dbFallback 数据库回源方法
     * @param ttl        缓存过期时间
     * @param <R>        返回类型
     * @param <ID>       id 类型
     * @return 缓存或数据库中的数据，数据库也没有时为 null
     */
    public <R, ID> R queryWithPassThrough(String keyPrefix, ID id, Function<ID, R> dbFallback, Duration ttl) {
        String key = keyPrefix + id;

        //1、先查缓存。命中空值标记说明库里确实没有数据，直接返回，不再打库
        Object cached = getCache(key);
        if (cached != null) {
            return isNullValue(cached) ? null : cast(cached);
        }

        //2、缓存未命中，回源数据库
        R r = dbFallback.apply(id);

        //3、写缓存（空结果会写入空值缓存，见 writeCache）
        writeCache(key, r, ttl);
        return r;
    }

    /**
     * 查询缓存，未命中时用互斥锁保证只有一个线程回源数据库重建缓存，防止缓存击穿
     * <p>
     * 抢不到锁的线程不会立刻去查库，而是边等边看缓存是否已经可用；
     * 只有等待超时（例如持锁线程卡住）才降级为直接查库，保证接口不被拖死
     *
     * @param keyPrefix  缓存 Key 前缀
     * @param id         业务 id
     * @param dbFallback 数据库回源方法
     * @param ttl        缓存过期时间
     * @param <R>        返回类型
     * @param <ID>       id 类型
     * @return 缓存或数据库中的数据，数据库也没有时为 null
     */
    public <R, ID> R queryWithMutex(String keyPrefix, ID id, Function<ID, R> dbFallback, Duration ttl) {
        String key = keyPrefix + id;

        //1、先查缓存
        Object cached = getCache(key);
        if (cached != null) {
            return isNullValue(cached) ? null : cast(cached);
        }

        //2、未命中，在超时时间内不断尝试抢锁
        String lockKey = RedisConstant.CACHE_LOCK_PREFIX + key;
        String token = UUID.randomUUID().toString();
        long deadline = System.currentTimeMillis() + RedisConstant.CACHE_LOCK_WAIT_MILLIS;
        while (System.currentTimeMillis() < deadline) {
            if (tryLock(lockKey, token)) {
                try {
                    //3、抢到锁后做双重检查：可能已被前一个线程重建完成
                    cached = getCache(key);
                    if (cached != null) {
                        return isNullValue(cached) ? null : cast(cached);
                    }

                    //4、仍然没有，回源数据库并写缓存
                    R r = dbFallback.apply(id);
                    writeCache(key, r, ttl);
                    return r;
                } finally {
                    unlock(lockKey, token);
                }
            }

            //5、没抢到锁说明已有线程在重建缓存，稍等一下再试，同时看看缓存是否已经被别人重建好
            sleepQuietly(LOCK_RETRY_INTERVAL_MILLIS);
            cached = getCache(key);
            if (cached != null) {
                return isNullValue(cached) ? null : cast(cached);
            }
        }

        //6、等待超时仍未拿到锁，降级为直接查库，保证接口可用
        log.warn("等待缓存重建超时，降级为直接查询数据库，key：{}", key);
        return dbFallback.apply(id);
    }

    /**
     * 查询逻辑过期的缓存，已过期时开启独立线程异步重建，当前请求先返回旧数据，防止热点 Key 击穿
     * <p>
     * 注意：逻辑过期方案要求数据已提前预热进缓存；未命中时直接返回 null，不做数据库回源
     *
     * @param keyPrefix  缓存 Key 前缀
     * @param id         业务 id
     * @param dbFallback 数据库回源方法，用于异步重建缓存
     * @param ttl        缓存过期时间
     * @param <R>        返回类型
     * @param <ID>       id 类型
     * @return 缓存中的数据，未命中时为 null
     */
    public <R, ID> R queryWithLogicalExpire(String keyPrefix, ID id, Function<ID, R> dbFallback, Duration ttl) {
        String key = keyPrefix + id;

        //1、读取逻辑过期数据
        Object cached = getCache(key);
        if (cached == null) {
            log.info("逻辑过期缓存未命中（该方案需提前预热），key：{}", key);
            return null;
        }

        //2、命中缓存，判断是否逻辑过期
        RedisData redisData = (RedisData) cached;
        R r = cast(redisData.getData());
        LocalDateTime expireTime = redisData.getExpireTime();
        if (expireTime != null && expireTime.isAfter(LocalDateTime.now())) {
            //未过期，直接返回
            return r;
        }

        //3、已过期，尝试获取互斥锁，只让一个线程去重建缓存
        String lockKey = RedisConstant.CACHE_LOCK_PREFIX + key;
        String token = UUID.randomUUID().toString();
        if (tryLock(lockKey, token)) {
            //4、开启独立线程异步重建，当前请求先把旧数据返回，不被阻塞
            CACHE_REBUILD_EXECUTOR.submit(() -> {
                try {
                    R fresh = dbFallback.apply(id);
                    if (fresh != null) {
                        setWithLogicalExpire(keyPrefix, id, fresh, ttl);
                        log.info("逻辑过期缓存已异步重建，key：{}", key);
                    }
                } catch (Exception e) {
                    log.error("异步重建缓存失败，key：{}", key, e);
                } finally {
                    unlock(lockKey, token);
                }
            });
        }
        return r;
    }

    /**
     * 写缓存：空结果统一按空值缓存处理，避免不存在的 id 反复打库
     * <p>
     * 列表查询返回空集合与单条查询返回 null 都要按空值处理，否则防穿透会失效
     */
    private void writeCache(String key, Object value, Duration ttl) {
        if (value == null) {
            set(key, NULL_VALUE, RedisConstant.CACHE_NULL_TTL);
        } else if (value instanceof Collection && ((Collection<?>) value).isEmpty()) {
            set(key, value, RedisConstant.CACHE_NULL_TTL);
        } else {
            set(key, value, ttl);
        }
    }

    /**
     * 从缓存读取数据
     */
    private Object getCache(String key) {
        return redisTemplate.opsForValue().get(key);
    }

    /**
     * 判断读到的值是不是空值标记
     */
    private boolean isNullValue(Object cached) {
        return NULL_VALUE.equals(cached);
    }

    /**
     * 尝试获取互斥锁：SETNX 加过期时间，不做等待，拿不到就交给调用方决定后续策略
     *
     * @param lockKey 锁 Key
     * @param token   锁的值，用于标识持有者
     * @return 是否成功拿到锁
     */
    private boolean tryLock(String lockKey, String token) {
        Boolean success = stringRedisTemplate.opsForValue()
                .setIfAbsent(lockKey, token, RedisConstant.CACHE_LOCK_TTL);
        return Boolean.TRUE.equals(success);
    }

    /**
     * 休眠指定毫秒，被中断时恢复中断标记并直接返回，交由上层决定是否继续
     */
    private void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * 释放互斥锁，用 Lua 脚本保证「比对持有者」与「删除」两步是原子的
     */
    private void unlock(String lockKey, String token) {
        try {
            stringRedisTemplate.execute(new DefaultRedisScript<>(UNLOCK_SCRIPT, Long.class),
                    Collections.singletonList(lockKey), token);
        } catch (Exception e) {
            //释放锁失败不影响业务，等锁自动过期即可
            log.error("释放缓存重建锁失败，key：{}", lockKey, e);
        }
    }

    /**
     * 缓存中的值读回来就是原始类型（序列化时写入了类型信息），这里直接转换即可
     */
    @SuppressWarnings("unchecked")
    private <R> R cast(Object value) {
        return (R) value;
    }
}
