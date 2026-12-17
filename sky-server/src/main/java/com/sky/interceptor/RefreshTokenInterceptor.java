package com.sky.interceptor;

import com.sky.constant.RedisConstant;
import com.sky.context.BaseContext;
import com.sky.service.SessionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.Map;

/**
 * 刷新登录会话的拦截器
 * <p>
 * 职责有两件事，都不做「拦截」，所以无论有没有登录都会放行：
 * <ol>
 *     <li>会话有效时把当前用户 id 放进 {@link BaseContext}，让后续业务能拿到「当前是谁」；</li>
 *     <li>会话有效时延长它的过期时间，用户只要在持续操作就不会被踢下线。</li>
 * </ol>
 * 是否放行交给后面 order 更大的 {@link LoginInterceptor} 判断。
 * <p>
 * 读取会话时不再解析令牌本身，所以令牌即使到了自身有效期，只要会话还在就依然能正常使用。
 * <p>
 * 用户端和员工端共用这一个类，区别只在构造时传入的「请求头名称、会话 Key 前缀、过期时间」，
 * 在 {@code WebMvcConfiguration} 中分别注册成两个实例。
 */
@Slf4j
public class RefreshTokenInterceptor implements HandlerInterceptor {

    private final SessionService sessionService;

    /**
     * 令牌所在的请求头名称，用户端是 authentication，员工端是 token
     */
    private final String tokenName;

    /**
     * 会话 Key 前缀，用来区分用户端会话与员工端会话
     */
    private final String sessionKeyPrefix;

    /**
     * 会话过期时间，每次请求都会刷新
     */
    private final Duration sessionTtl;

    public RefreshTokenInterceptor(SessionService sessionService, String tokenName,
                                   String sessionKeyPrefix, Duration sessionTtl) {
        this.sessionService = sessionService;
        this.tokenName = tokenName;
        this.sessionKeyPrefix = sessionKeyPrefix;
        this.sessionTtl = sessionTtl;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        //当前拦截到的不是动态方法（比如静态资源），直接放行
        if (!(handler instanceof HandlerMethod)) {
            return true;
        }

        //1、从请求头中获取令牌
        String token = request.getHeader(tokenName);
        if (token == null || token.isEmpty()) {
            //没带令牌，说明本来就没登录，放行给 LoginInterceptor 去拦截
            return true;
        }

        //2、按令牌取出会话
        Map<Object, Object> session = sessionService.get(sessionKeyPrefix, token);
        if (session.isEmpty()) {
            //会话不存在（未登录，或已过期、已登出、已被踢下线），同样放行给 LoginInterceptor 处理
            log.info("令牌对应的登录会话不存在或已失效，会话前缀：{}", sessionKeyPrefix);
            return true;
        }

        //3、会话有效，把用户id放进当前线程上下文，供下游业务读取
        Object userId = session.get(RedisConstant.LOGIN_FIELD_ID);
        if (userId != null) {
            BaseContext.setCurrentId(Long.valueOf(userId.toString()));
        }

        //4、刷新过期时间，实现「持续操作不掉线」
        sessionService.refresh(sessionKeyPrefix, token, sessionTtl);

        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        //请求结束后清理线程上下文。Tomcat 的线程会被复用，不清理会把上一个请求的用户id带到下一个请求
        BaseContext.removeCurrentId();
    }
}
