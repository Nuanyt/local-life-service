package com.sky.config;

import lombok.extern.slf4j.Slf4j;
import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.redisson.config.SingleServerConfig;
import org.springframework.boot.autoconfigure.data.redis.RedisProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

/**
 * Redisson 配置
 * <p>
 * 分布式锁统一用 Redisson 的 RLock：可重入、看门狗自动续期、加锁/解锁都是 Lua 脚本，
 * 比自己用 SETNX 手写的稳（对照实现见 {@code SimpleRedisLock}）
 */
@Slf4j
@Configuration
public class RedissonConfiguration {

    /**
     * Redisson 客户端，单节点模式
     * <p>
     * 连接信息直接复用 spring.redis 那套配置，不用再配一遍
     *
     * @param redisProperties Spring Boot 自动装配好的 redis 配置
     * @return RedissonClient
     */
    @Bean(destroyMethod = "shutdown")
    public RedissonClient redissonClient(RedisProperties redisProperties) {
        String address = "redis://" + redisProperties.getHost() + ":" + redisProperties.getPort();

        Config config = new Config();
        SingleServerConfig singleServerConfig = config.useSingleServer()
                .setAddress(address)
                .setDatabase(redisProperties.getDatabase())
                //超时和重试给短一点：Redis 有问题时快速失败，别把业务线程一直挂在那里
                .setConnectTimeout(3000)
                .setTimeout(3000)
                .setRetryAttempts(2);
        if (StringUtils.hasText(redisProperties.getPassword())) {
            singleServerConfig.setPassword(redisProperties.getPassword());
        }

        log.info("开始初始化 Redisson，地址：{}，database：{}", address, redisProperties.getDatabase());
        return Redisson.create(config);
    }
}
