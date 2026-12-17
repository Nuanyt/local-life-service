package com.sky.interceptor;

import com.sky.constant.RedisConstant;
import com.sky.context.BaseContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * 运营访问统计拦截器（PV / UV）
 * <p>
 * 只挂在用户端 {@code /user/**} 上，每次请求：
 * <ul>
 *     <li><b>PV</b>：对当天的 Key 做一次 INCR，访问一次加一；</li>
 *     <li><b>UV</b>：把访客标识 PFADD 进当天的 HyperLogLog，同一个访客重复访问不会重复计数。
 *     HyperLogLog 不管加多少元素都只占 12KB，标准误差 0.81%，用它统计亿级 UV 也不会把内存撑爆。</li>
 * </ul>
 * 访客标识优先用登录用户 id（{@link BaseContext} 里由刷新会话的拦截器放进去），
 * 没登录的请求（登录、查营业状态这类）退化成用 IP，保证也计入 UV。
 * <p>
 * 统计是「附带的」，任何异常都吞掉：统计挂了不能影响正常业务请求。
 */
@Slf4j
public class VisitStatisticsInterceptor implements HandlerInterceptor {

    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final StringRedisTemplate stringRedisTemplate;

    public VisitStatisticsInterceptor(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        //静态资源等非动态方法不统计
        if (!(handler instanceof HandlerMethod)) {
            return true;
        }

        try {
            String day = LocalDate.now().format(DAY_FMT);

            //1、PV：当天访问次数加一
            String pvKey = RedisConstant.STATS_PV_PREFIX + day;
            Long pv = stringRedisTemplate.opsForValue().increment(pvKey);
            //Key 是刚建出来的（计数为 1）才设过期时间，避免每次请求都多打一次 Redis
            if (pv != null && pv == 1L) {
                stringRedisTemplate.expire(pvKey, RedisConstant.STATS_KEEP_TTL);
            }

            //2、UV：把访客塞进当天的 HyperLogLog，重复访客不会重复计数
            String uvKey = RedisConstant.STATS_UV_PREFIX + day;
            String visitor = resolveVisitor(request);
            Long added = stringRedisTemplate.opsForHyperLogLog().add(uvKey, visitor);
            if (added != null && added == 1L) {
                stringRedisTemplate.expire(uvKey, RedisConstant.STATS_KEEP_TTL);
            }
        } catch (Exception e) {
            //统计失败不影响业务，记一条日志就够了
            log.warn("访问统计失败：{}", e.getMessage());
        }

        return true;
    }

    /**
     * 访客标识：登录用户按用户 id，未登录按 IP
     */
    private String resolveVisitor(HttpServletRequest request) {
        Long userId = BaseContext.getCurrentId();
        if (userId != null) {
            return "u:" + userId;
        }
        return "ip:" + getIp(request);
    }

    /**
     * 取客户端 IP
     * <p>
     * 请求经过 nginx 反向代理，remoteAddr 会变成代理机的地址，所以优先取 X-Forwarded-For
     * （多级代理时第一个才是真实客户端）
     */
    private String getIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isEmpty()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
