package com.sky.service.impl;

import com.sky.service.SessionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Collections;
import java.util.Map;
import java.util.Set;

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

    @Override
    public void addTokenToOwner(String indexPrefix, Long ownerId, String token, Duration ttl) {
        String indexKey = indexPrefix + ownerId;
        redisTemplate.opsForSet().add(indexKey, token);
        //索引的存活时间与会话保持一致，会话都过期了索引也就没有意义了
        redisTemplate.expire(indexKey, ttl);
    }

    @Override
    public void removeTokenFromOwner(String indexPrefix, Long ownerId, String token) {
        redisTemplate.opsForSet().remove(indexPrefix + ownerId, token);
    }

    @Override
    public void deleteOwnerSessions(String sessionKeyPrefix, String indexPrefix, Long ownerId) {
        String indexKey = indexPrefix + ownerId;
        Set<Object> tokens = redisTemplate.opsForSet().members(indexKey);

        int count = 0;
        if (tokens != null) {
            for (Object token : tokens) {
                redisTemplate.delete(sessionKeyPrefix + token);
                count++;
            }
        }
        redisTemplate.delete(indexKey);
        log.info("已清理用户{}名下的{}个会话", ownerId, count);
    }
}
