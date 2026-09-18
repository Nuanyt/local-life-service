package com.sky.service;

import java.time.Duration;
import java.util.Map;

/**
 * 登录会话服务
 * <p>
 * 会话以 Redis 的 Hash 结构保存，Key 由「前缀 + 令牌」拼成。用户端和员工端各自使用
 * 不同的前缀（见 {@code RedisConstant}），因此可以共用这一套读写逻辑。
 */
public interface SessionService {

    /**
     * 保存会话
     *
     * @param keyPrefix 会话 Key 前缀，如 login:token:
     * @param token     登录令牌
     * @param fields    会话内容，如用户id、昵称等
     * @param ttl       过期时间
     */
    void save(String keyPrefix, String token, Map<String, Object> fields, Duration ttl);

    /**
     * 读取会话
     *
     * @param keyPrefix 会话 Key 前缀
     * @param token     登录令牌
     * @return 会话内容，会话不存在时返回空 Map
     */
    Map<Object, Object> get(String keyPrefix, String token);

    /**
     * 刷新会话的过期时间，用户持续操作时调用
     *
     * @param keyPrefix 会话 Key 前缀
     * @param token     登录令牌
     * @param ttl       新的过期时间
     */
    void refresh(String keyPrefix, String token, Duration ttl);

    /**
     * 删除会话，用于登出、踢下线、修改密码后强制失效等场景
     *
     * @param keyPrefix 会话 Key 前缀
     * @param token     登录令牌
     */
    void delete(String keyPrefix, String token);
}
