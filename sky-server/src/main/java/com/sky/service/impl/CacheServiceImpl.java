package com.sky.service.impl;

import com.sky.constant.RedisConstant;
import com.sky.service.CacheService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.Set;

/**
 * 缓存清理业务层实现
 */
@Service
@Slf4j
public class CacheServiceImpl implements CacheService {

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    @Override
    public void cleanDishCache(Long categoryId) {
        delete(RedisConstant.DISH_CACHE_PREFIX + categoryId);
    }

    @Override
    public void cleanAllDishCache() {
        delete(RedisConstant.DISH_CACHE_PATTERN);
    }

    @Override
    public void cleanSetmealCache() {
        delete(RedisConstant.SETMEAL_CACHE_PATTERN);
    }

    @Override
    public void cleanCategoryCache() {
        delete(RedisConstant.CATEGORY_CACHE_PATTERN);
    }

    /**
     * 按 Key 或通配符删除缓存
     * 传普通 Key 时只会删这一个；传通配符（如 dish:cache:*）时会删掉一整片，没有匹配到就直接返回
     *
     * @param pattern Key 或通配符
     */
    private void delete(String pattern) {
        Set<String> keys = redisTemplate.keys(pattern);
        if (keys == null || keys.isEmpty()) {
            return;
        }
        redisTemplate.delete(keys);
        log.info("已清理缓存：{}，共{}个Key", pattern, keys.size());
    }
}
