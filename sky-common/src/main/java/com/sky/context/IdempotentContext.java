package com.sky.context;

/**
 * 幂等 token 的上下文
 * <p>
 * token 是从请求头里读的，切面读完顺手放在这里，业务层要用（比如写进订单表做唯一索引兜底）
 * 就能直接拿，不用再去碰一次 request。
 * <p>
 * 和 BaseContext 一样是 ThreadLocal：一个请求一个线程，用完必须清掉，
 * 否则线程被复用时会串上下一个请求的值
 */
public class IdempotentContext {

    public static ThreadLocal<String> threadLocal = new ThreadLocal<>();

    public static void setToken(String token) {
        threadLocal.set(token);
    }

    public static String getToken() {
        return threadLocal.get();
    }

    public static void removeToken() {
        threadLocal.remove();
    }

}
