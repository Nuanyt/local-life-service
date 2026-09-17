package com.sky.config;

import com.fasterxml.jackson.annotation.JsonTypeInfo;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.jsontype.impl.LaissezFaireSubTypeValidator;
import com.sky.json.JacksonObjectMapper;
import com.sky.utils.CacheClient;
import com.sky.utils.RedisIdWorker;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;

/**
 * 配置类，用于创建 RedisTemplate 对象
 * <p>
 * 序列化约定：
 * <ul>
 *     <li>key / hashKey 使用 {@link StringRedisSerializer}，Redis 中能直接读到业务 Key，不再出现乱码；</li>
 *     <li>value / hashValue 使用 Jackson 序列化，替代默认 JDK 序列化，Redis 中存的是可读 JSON。</li>
 * </ul>
 * 说明：StringRedisTemplate 由 Spring Boot 的 RedisAutoConfiguration 自动装配，此处无需重复声明。
 */
@Configuration
@Slf4j
public class RedisConfiguration {

    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory redisConnectionFactory) {
        log.info("开始创建redis模版对象...");
        RedisTemplate<String, Object> redisTemplate = new RedisTemplate<>();
        //设置redis的连接工厂对象
        redisTemplate.setConnectionFactory(redisConnectionFactory);

        //key统一采用String序列化，保证redis中的Key可读
        StringRedisSerializer stringRedisSerializer = new StringRedisSerializer();
        redisTemplate.setKeySerializer(stringRedisSerializer);
        redisTemplate.setHashKeySerializer(stringRedisSerializer);

        //value统一采用Jackson序列化
        GenericJackson2JsonRedisSerializer jsonRedisSerializer =
                new GenericJackson2JsonRedisSerializer(buildRedisObjectMapper());
        redisTemplate.setValueSerializer(jsonRedisSerializer);
        redisTemplate.setHashValueSerializer(jsonRedisSerializer);

        redisTemplate.afterPropertiesSet();
        return redisTemplate;
    }

    /**
     * 缓存工具类，封装缓存穿透与缓存击穿的通用防护逻辑
     * <p>
     * 依赖两个模板：redisTemplate 读写业务缓存（Jackson 序列化），
     * stringRedisTemplate 读写互斥锁（纯字符串，便于用 Lua 脚本比对持有者）
     */
    @Bean
    public CacheClient cacheClient(RedisTemplate<String, Object> redisTemplate,
                                   StringRedisTemplate stringRedisTemplate) {
        log.info("开始创建缓存工具类对象...");
        return new CacheClient(redisTemplate, stringRedisTemplate);
    }

    /**
     * 分布式 ID 生成器
     * <p>
     * 底层用 stringRedisTemplate 做自增（纯数字字符串），因此不依赖上面的 redisTemplate
     */
    @Bean
    public RedisIdWorker redisIdWorker(StringRedisTemplate stringRedisTemplate) {
        log.info("开始创建分布式ID生成器对象...");
        return new RedisIdWorker(stringRedisTemplate);
    }

    /**
     * 构建 Redis 专用的对象映射器
     * <p>
     * 复用项目既有的 {@link JacksonObjectMapper}，保证 Redis 与接口返回使用同一套日期格式；
     * 同时必须开启默认类型信息，否则以 Object 读取缓存时无法还原成原始类型，
     * 例如菜品缓存会退化成 LinkedHashMap，取出来做强制类型转换就会报错。
     *
     * @return 开启了类型信息的对象映射器
     */
    private ObjectMapper buildRedisObjectMapper() {
        ObjectMapper objectMapper = new JacksonObjectMapper();
        objectMapper.activateDefaultTyping(
                LaissezFaireSubTypeValidator.instance,
                ObjectMapper.DefaultTyping.NON_FINAL,
                JsonTypeInfo.As.PROPERTY);
        return objectMapper;
    }
}
