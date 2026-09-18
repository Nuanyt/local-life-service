package com.sky.interceptor;

import com.sky.context.BaseContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * 登录校验拦截器
 * <p>
 * 只判断「有没有登录」这一件事：它的 order 比 {@link RefreshTokenInterceptor} 大、执行得更晚，
 * 前一个拦截器已经确认过会话并把用户 id 写进了 {@link BaseContext}，这里只看到底有没有值。
 * <p>
 * 之所以拆成两个拦截器，是因为「刷新会话」和「校验登录」要作用的路径范围不同：
 * 前者需要覆盖用户端所有请求（含免登录的接口），后者只作用于需要登录的接口。
 */
@Component
@Slf4j
public class LoginInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod)) {
            return true;
        }

        //BaseContext 中没有用户id，说明令牌缺失，或令牌对应的会话已经失效
        if (BaseContext.getCurrentId() == null) {
            log.info("当前请求未登录或登录态已失效，请求路径：{}", request.getRequestURI());
            response.setStatus(401);
            return false;
        }

        return true;
    }
}
