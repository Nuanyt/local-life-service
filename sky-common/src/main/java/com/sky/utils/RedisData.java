package com.sky.utils;

import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 逻辑过期数据的包装类
 * <p>
 * 逻辑过期：Key 本身不设置物理过期时间，而是在 value 里额外记录一个过期时间，由业务代码自行判断。
 * 这样热点 Key 永远不会真正失效，也就不会出现「缓存失效瞬间大量请求同时打库」的情况，
 * 配合 {@link CacheClient#queryWithLogicalExpire} 使用。
 */
@Data
public class RedisData implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 逻辑过期时间，业务代码判断当前时间超过它即视为已过期
     */
    private LocalDateTime expireTime;

    /**
     * 真正的业务数据
     */
    private Object data;
}
