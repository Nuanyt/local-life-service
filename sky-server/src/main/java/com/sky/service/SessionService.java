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

    /**
     * 把令牌登记到它所属的用户名下
     * <p>
     * 会话是按令牌存的，想「让某个用户已签发的令牌全部失效」时无法凭用户 id 反查，
     * 所以登录时顺便登记一份索引，一对多的关系用 Redis 的 Set 保存
     *
     * @param indexPrefix 索引 Key 前缀
     * @param ownerId     用户/员工 id
     * @param token       登录令牌
     * @param ttl         索引的过期时间，通常与会话保持一致
     */
    void addTokenToOwner(String indexPrefix, Long ownerId, String token, Duration ttl);

    /**
     * 把某个令牌从用户名下的索引中移除
     * <p>
     * 登出时调用，避免索引里留下已经失效的令牌（虽然索引本身也有过期时间，但早点摘掉更干净）
     *
     * @param indexPrefix 索引 Key 前缀
     * @param ownerId     用户/员工 id
     * @param token       登录令牌
     */
    void removeTokenFromOwner(String indexPrefix, Long ownerId, String token);

    /**
     * 清理某个用户名下的全部会话，并删除索引本身
     * <p>
     * 用于登出全部设备、修改密码后强制失效等「踢下线」场景
     *
     * @param sessionKeyPrefix 会话 Key 前缀
     * @param indexPrefix      索引 Key 前缀
     * @param ownerId          用户/员工 id
     */
    void deleteOwnerSessions(String sessionKeyPrefix, String indexPrefix, Long ownerId);
}
