package com.sky.exception;

/**
 * 接口限流异常
 * <p>
 * 请求频率超过接口的令牌桶阈值时抛出，由全局异常处理器统一转成「请求过于频繁」的响应。
 * 它属于「预期内的保护行为」而不是系统故障，所以全局处理器里按 warn 记日志
 */
public class RateLimitException extends BaseException {

    public RateLimitException(String msg) {
        super(msg);
    }

}
