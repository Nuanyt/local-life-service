package com.sky.utils;

import com.sky.constant.RedisConstant;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Redis 分布式 ID 生成器
 * <p>
 * 把 31 位时间戳（秒）左移 32 位，再与 32 位自增序列号做按位或，拼成一个 64 位 long：
 * <pre>
 * | 符号位（恒为 0） | 31 位时间戳 | 32 位序列号 |
 * </pre>
 * 相比原来的 {@code System.currentTimeMillis()}，好处有三点：
 * <ol>
 *     <li>唯一：同一秒内的并发请求由 Redis 的 INCR 分配不同序列号，跨秒则由时间戳区分；</li>
 *     <li>递增：ID 中内嵌了时间信息，天然按生成时间有序，便于排序和按天统计；</li>
 *     <li>可扩展：不依赖数据库自增主键，后续分库分表也不会发生 ID 冲突。</li>
 * </ol>
 * <p>
 * 序列号 Key 按天分键（id:seq:20260917），每天从 1 重新开始，单个 Key 的体量很小，
 * 因此不额外设置过期时间，避免每次自增都要多发一次 EXPIRE 命令。
 * <p>
 * <b>注意：序列号必须由所有业务共用，不能按业务再分一次键。</b>
 * 否则同一秒内两个不同业务的首个请求会拿到相同的时间戳和相同的序列号 1，
 * 拼出的 ID 完全一样，ID 生成器就失去了「全局唯一」的意义。
 */
public class RedisIdWorker {

    /**
     * 起始时间戳（秒），对应 2026-01-01T00:00:00Z
     * <p>
     * 时间戳部分从该时间点起算而非直接用 Unix 时间戳，可以让 ID 更短；
     * 31 位能表示约 68 年，够用到 2094 年
     */
    private static final long BEGIN_TIMESTAMP = 1767225600L;

    /**
     * 序列号占用的位数
     */
    private static final int COUNT_BITS = 32;

    /**
     * 序列号上限，单个业务单日生成的 ID 超过该数量说明配置或调用异常
     */
    private static final long COUNT_MAX = (1L << COUNT_BITS) - 1;

    /**
     * 序列号 Key 中日期部分的格式
     */
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd");

    /**
     * 允许的时钟回拨容差（秒）
     * <p>
     * 序列号按天分键，如果系统时钟回拨到前一天，那天的序列号 Key 会重新从 1 开始，
     * 与前一天已用掉的序列号重复，拼出来的 ID 也就重复了。所以回拨幅度超过这个容差时直接拒绝生成。
     * 留一点容差是为了避免并发取时间的微小先后差异被误判成回拨
     */
    private static final long CLOCK_BACKWARD_TOLERANCE_SECONDS = 5L;

    private final StringRedisTemplate stringRedisTemplate;

    /**
     * 上一次生成 ID 时的秒级时间戳，用于发现系统时钟回拨
     */
    private final AtomicLong lastTimestamp = new AtomicLong(0L);

    public RedisIdWorker(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }

    /**
     * 生成全局唯一 ID
     *
     * @return 64 位 long 类型的 ID
     */
    public long nextId() {
        //1、时间戳部分：当前秒数减去起始时间戳
        long timestamp = currentSecond() - BEGIN_TIMESTAMP;

        //2、序列号部分：所有业务共用同一个按天分键的计数器，每天自动从 1 重新开始
        String key = RedisConstant.ID_WORKER_KEY_PREFIX + LocalDate.now().format(DATE_FORMATTER);
        long count = stringRedisTemplate.opsForValue().increment(key);
        if (count > COUNT_MAX) {
            throw new IllegalStateException("单日生成的ID数量已超过上限，当前：" + count);
        }

        //3、拼接：时间戳左移 32 位后与序列号做按位或，两部分落在不同的二进制位上互不干扰
        return timestamp << COUNT_BITS | count;
    }

    /**
     * 取当前秒级时间戳，并检查系统时钟是否发生了明显回拨
     *
     * @return 当前秒级时间戳
     */
    private long currentSecond() {
        long now = Instant.now().getEpochSecond();
        long last = lastTimestamp.get();
        if (now < last - CLOCK_BACKWARD_TOLERANCE_SECONDS) {
            throw new IllegalStateException("检测到系统时钟回拨，为避免生成重复ID已拒绝，当前：" + now + "，上次：" + last);
        }
        //记录见过的最大时间戳，保证并发下取到的是单调值
        lastTimestamp.accumulateAndGet(now, Math::max);
        return now;
    }
}
