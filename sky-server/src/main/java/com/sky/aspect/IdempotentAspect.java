package com.sky.aspect;

import com.sky.annotation.Idempotent;
import com.sky.constant.MessageConstant;
import com.sky.constant.RedisConstant;
import com.sky.context.BaseContext;
import com.sky.context.IdempotentContext;
import com.sky.exception.BaseException;
import com.sky.exception.RepeatSubmitException;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;
import java.lang.reflect.Method;

/**
 * 接口幂等的切面
 * <p>
 * 流程就三步：从请求头取 token → 去 Redis 里删一下 → 删掉了才放行。
 * <p>
 * 为什么用「删」而不是「先查再删」：Redis 的 DEL 命令会返回「这个 Key 刚才在不在」，
 * 本身就是原子的。如果拆成 GET 判断再 DEL，两个并发请求会同时判断通过、同时放行，
 * 幂等就白做了 —— 这是这个方案里唯一不能省的地方。
 * <p>
 * {@code @Order} 是为了让幂等校验跑在最外层：下单方法上还有 {@code @Transactional}，
 * 两个通知都不指定顺序时谁在外谁在内是不确定的，显式指定更放心
 */
@Aspect
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@Slf4j
public class IdempotentAspect {

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Around("execution(* com.sky..service..*(..)) && @annotation(com.sky.annotation.Idempotent)")
    public Object checkIdempotent(ProceedingJoinPoint joinPoint) throws Throwable {
        //注解从方法签名上取，不用 @annotation(idempotent) 的参数绑定形式：
        //绑定形式依赖 AspectJ 的 JoinPointMatch，实际跑起来会报
        //"Required to bind 2 arguments, but only bound 1"，和 AutoFillAspect 的取法保持一致最稳
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        //必须取「最终实现方法」上的注解：JDK 动态代理拿到的是接口方法，接口上是没有这个注解的
        Method method = AopUtils.getMostSpecificMethod(signature.getMethod(), joinPoint.getTarget().getClass());
        Idempotent idempotent = method.getAnnotation(Idempotent.class);

        String token = currentToken(idempotent.header());

        //1、没带 token 的请求：默认放行（老版本前端还没改过来，不能直接打死）
        if (token == null || token.isEmpty()) {
            if (idempotent.required()) {
                throw new BaseException(MessageConstant.IDEMPOTENT_TOKEN_MISSING);
            }
            return joinPoint.proceed();
        }

        //2、Key 带上用户id：别人的 token 就算被抄走也用不到自己头上
        String key = idempotent.prefix() + BaseContext.getCurrentId() + ":" + token;

        //3、删得掉说明是第一次提交；删不掉说明这个 token 已经被用过了，就是重复提交
        Boolean firstSubmit = stringRedisTemplate.delete(key);
        if (!Boolean.TRUE.equals(firstSubmit)) {
            log.warn("检测到重复提交，已拦截。Key：{}", key);
            throw new RepeatSubmitException(idempotent.message());
        }

        //4、顺手放进上下文，业务层写订单表时要用（唯一索引兜底那一层）
        IdempotentContext.setToken(token);
        try {
            return joinPoint.proceed();
        } catch (RepeatSubmitException e) {
            //重复提交不是「业务失败」，token 不该还回去，否则下一次重复提交又得多跑一遍数据库
            throw e;
        } catch (Throwable e) {
            //业务真的失败了就把 token 还回去：用户改完购物车再点一次提交，不该被上一次的失败挡住
            stringRedisTemplate.opsForValue().set(key, "1", RedisConstant.IDEMPOTENT_TTL);
            throw e;
        } finally {
            IdempotentContext.removeToken();
        }
    }

    /**
     * 从请求头里取 token
     * <p>
     * 放在请求头而不是请求体：切面只跟 HTTP 打交道，不用认识各个业务的 DTO
     */
    private String currentToken(String header) {
        ServletRequestAttributes attributes =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes == null) {
            //定时任务、测试里直接调 service 的情况，没有请求上下文
            return null;
        }
        HttpServletRequest request = attributes.getRequest();
        return request.getHeader(header);
    }
}
