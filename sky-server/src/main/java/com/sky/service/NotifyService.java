package com.sky.service;

/**
 * 消息通知服务
 * <p>
 * 商家端的「来单提醒」「客户催单」都从这里发出去
 */
public interface NotifyService {

    /**
     * 给所有商家端客户端群发消息
     * <p>
     * 只是「把消息投到 Redis 频道」，并不关心本节点有没有客户端连着：
     * 各节点都订阅了这个频道，收到后各自推给自己的会话，见 {@code RedisListenerConfiguration}
     *
     * @param message 消息内容（JSON 字符串）
     */
    void sendToAllClient(String message);
}
