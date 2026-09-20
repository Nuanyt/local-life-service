package com.sky.annotation;

import com.sky.constant.MessageConstant;
import com.sky.constant.RedisConstant;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 接口幂等注解
 * <p>
 * 加在「不允许重复提交」的方法上，由 {@code IdempotentAspect} 负责校验：
 * 方法执行前先从请求头里取出 token，去 Redis 里「校验并删除」，
 * 删得到才放行，删不到说明这次是重复提交，直接抛出业务异常。
 * <p>
 * 用它的接口需要先让前端调一次「申领 token」的接口（本项目的 /user/order/idempotentToken）
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Idempotent {

    /**
     * Redis Key 前缀，不同接口用不同前缀，各自的 token 不会串用
     */
    String prefix() default RedisConstant.IDEMPOTENT_PREFIX;

    /**
     * 携带 token 的请求头名
     */
    String header() default "idempotent-token";

    /**
     * 判定为重复提交时抛出的提示语
     */
    String message() default MessageConstant.REPEAT_SUBMIT;

    /**
     * token 没带时是否直接拦掉
     * <p>
     * 默认 false：没带 token 就放行，这样旧版本前端（还没改成带 token 的）不会被直接打死；
     * 需要强制走幂等的接口可以设成 true
     */
    boolean required() default false;
}
