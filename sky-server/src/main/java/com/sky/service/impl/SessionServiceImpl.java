package com.sky.service.impl;

import com.sky.service.SessionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Collections;
import java.util.Map;

@Service
@Slf4j
public class SessionServiceImpl implements SessionService {

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    @Override
    public void save(String keyPrefix, String token, Map<String, Object> fields, Duration ttl) {
        String key = keyPrefix + token;
        //整体写入会话内容，再统一设置过期时间
        redisTemplate.opsForHash().putAll(key, fields);
        redisTemplate.expire(key, ttl);
    }

    @Override
    public Map<Object, Object> get(String keyPrefix, String token) {
        String key = keyPrefix + token;
        Map<Object, Object> session = redisTemplate.opsForHash().entries(key);
        //Hash 不存在时 entries 返回空 Map，统一成空 Map 交给调用方判断，避免各处再判 null
        return session == null ? Collections.emptyMap() : session;
    }

    @Override
    public void refresh(String keyPrefix, String token, Duration ttl) {
        redisTemplate.expire(keyPrefix + token, ttl);
    }

    @Override
    public void delete(String keyPrefix, String token) {
        redisTemplate.delete(keyPrefix + token);
        log.info("会话已删除，Key：{}", keyPrefix + token);
    }
}
