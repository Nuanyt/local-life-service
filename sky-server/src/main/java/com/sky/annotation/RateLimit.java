package com.sky.annotation;

import com.sky.constant.MessageConstant;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 接口限流注解
 * <p>
 * 加在需要防刷的接口上（登录、下单、领券这类），由 {@code RateLimitAspect} 在方法执行前
 * 跑一次 Redis 的令牌桶脚本：够令牌就放行并扣一个，不够就抛 {@code RateLimitException}。
 * 因为判断和扣减写在同一个 Lua 脚本里，多个请求并发进来也不会把令牌扣成负数
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RateLimit {

    /**
     * 每秒放行的请求数
     * <p>
     * 令牌桶的「容量」和「每秒补充的令牌数」都取这个值：允许突发（瞬时最多 qps 个请求），
     * 但长期平均速率不会超过 qps
     */
    int qps() default 10;

    /**
     * 限流维度
     * <p>
     * 登录接口按 IP（同一个 IP 猛刷密码）；下单、领券按用户（同一个人猛点），
     * 全局维度留给「整个接口的整体吞吐」这种场景
     */
    Dimension dimension() default Dimension.IP;

    /**
     * 限流 Key 的用途标识，默认取方法名
     * <p>
     * 同名方法在不同 Controller 里可以显式指定，避免共用同一个桶
     */
    String key() default "";

    /**
     * 触发限流时的提示语
     */
    String message() default MessageConstant.RATE_LIMIT_EXCEEDED;

    /**
     * 限流维度
     */
    enum Dimension {
        /**
         * 按客户端 IP 限流
         */
        IP,

        /**
         * 按登录用户限流（取不到用户时自动退化成按 IP）
         */
        USER_ID,

        /**
         * 整个接口共用一把桶，不区分调用方
         */
        ALL
    }
}
