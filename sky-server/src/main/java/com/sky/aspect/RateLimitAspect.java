package com.sky.aspect;

import com.sky.annotation.RateLimit;
import com.sky.constant.RedisConstant;
import com.sky.context.BaseContext;
import com.sky.exception.RateLimitException;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;
import java.lang.reflect.Method;
import java.util.Collections;

/**
 * 接口限流的切面
 * <p>
 * 被 {@link RateLimit} 标注的接口，在方法执行前先问一次 Redis 的令牌桶：
 * 够令牌就放行并扣掉一个，不够就直接抛 {@code RateLimitException}，**方法体根本不会执行** ——
 * 这正是限流要的效果：把超出的请求挡在业务逻辑（和数据库）之外。
 * <p>
 * 判断与扣减都在 {@code rateLimit.lua} 里原子完成，多个请求并发打进来也不会把令牌扣穿
 */
@Aspect
@Component
@Slf4j
public class RateLimitAspect {

    /**
     * 令牌桶脚本，类加载时读一次，之后 Redis 只按 SHA1 复用（和秒杀脚本一个套路）
     */
    private static final DefaultRedisScript<Long> RATE_LIMIT_SCRIPT;

    static {
        RATE_LIMIT_SCRIPT = new DefaultRedisScript<>();
        RATE_LIMIT_SCRIPT.setLocation(new ClassPathResource("lua/rateLimit.lua"));
        RATE_LIMIT_SCRIPT.setResultType(Long.class);
    }

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Around("execution(* com.sky.controller..*(..)) && @annotation(com.sky.annotation.RateLimit)")
    public Object limit(ProceedingJoinPoint joinPoint) throws Throwable {
        //取注解的方式和 IdempotentAspect 保持一致：用 @annotation(全限定名) 定位方法，
        //再拿「最终实现方法」上的注解（JDK 动态代理拿到的是接口方法，接口上没有注解）
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        Method method = AopUtils.getMostSpecificMethod(signature.getMethod(), joinPoint.getTarget().getClass());
        RateLimit rateLimit = method.getAnnotation(RateLimit.class);

        String key = buildKey(rateLimit, method);

        //容量和补充速率都取 qps：允许瞬时突发 qps 个请求，长期平均速率不超过 qps
        Long allowed = stringRedisTemplate.execute(RATE_LIMIT_SCRIPT,
                Collections.singletonList(key),
                String.valueOf(rateLimit.qps()),
                String.valueOf(rateLimit.qps()),
                //当前时间由 Java 传入：Lua 脚本里不用 TIME（非确定性命令之后不允许写命令）
                String.valueOf(System.currentTimeMillis()),
                "1");

        if (allowed == null || allowed == 0L) {
            log.warn("接口触发限流：{}，Key：{}", method.getName(), key);
            throw new RateLimitException(rateLimit.message());
        }

        return joinPoint.proceed();
    }

    /**
     * 按限流维度拼 Key：rate:limit:{维度}:{标识}:{用途}
     */
    private String buildKey(RateLimit rateLimit, Method method) {
        String biz = rateLimit.key().isEmpty() ? method.getName() : rateLimit.key();

        switch (rateLimit.dimension()) {
            case USER_ID:
                Long userId = BaseContext.getCurrentId();
                //登录接口这类还没拿到用户的场景取不到 userId，退化成按 IP 限流，
                //否则所有人会挤进同一个桶，一个账号被刷就把全体用户挡住
                return RedisConstant.RATE_LIMIT_PREFIX + "user:"
                        + (userId == null ? getIp() : userId) + ":" + biz;
            case ALL:
                return RedisConstant.RATE_LIMIT_PREFIX + "all:" + biz;
            default:
                return RedisConstant.RATE_LIMIT_PREFIX + "ip:" + getIp() + ":" + biz;
        }
    }

    /**
     * 取客户端 IP，取不到请求上下文时返回 unknown
     */
    private String getIp() {
        ServletRequestAttributes attributes =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            //定时任务、单测里直接调用的场景没有请求上下文
            return "unknown";
        }
        HttpServletRequest request = attributes.getRequest();
        //经过 nginx 反代后 remoteAddr 是代理机的地址，优先取 X-Forwarded-For
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isEmpty()) {
            return normalizeIp(forwarded.split(",")[0].trim());
        }
        return normalizeIp(request.getRemoteAddr());
    }

    /**
     * 把 IP 里的冒号换成下划线再拼进 Key
     * <p>
     * 客户端可能是 IPv6 —— 本机自测时 Tomcat 拿到的就是 {@code 0:0:0:0:0:0:0:1}，
     * 直接拼进 Key 会变成 {@code ip:0:0:0:0:0:0:0:1:adminLogin}，地址里的冒号和分隔用的冒号混在一起，
     * 排查时完全看不出层级。换成下划线后是 {@code ip:0_0_0_0_0_0_0_1:adminLogin}
     */
    private String normalizeIp(String ip) {
        return ip.replace(':', '_');
    }
}
