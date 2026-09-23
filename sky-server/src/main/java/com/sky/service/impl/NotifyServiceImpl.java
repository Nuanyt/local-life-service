package com.sky.service.impl;

import com.sky.constant.RedisConstant;
import com.sky.service.NotifyService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

/**
 * 消息通知服务实现
 * <p>
 * 关键点：这里**不直接**调用 {@code WebSocketServer.sendToAllClient}，
 * 而是把消息发到 Redis 频道。多实例部署时，产生订单的节点未必就是商家端连着的节点，
 * 直接推本地会话会让另一个节点上的客户端收不到；走频道广播后，
 * 每个节点都能收到消息、各推各的会话，单机和多机的行为也就一致了
 */
@Service
@Slf4j
public class NotifyServiceImpl implements NotifyService {

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Override
    public void sendToAllClient(String message) {
        log.info("向通知频道广播消息：{}", message);
        //StringRedisTemplate 用字符串序列化，频道里就是一段普通 JSON 文本，订阅方直接当字符串读
        stringRedisTemplate.convertAndSend(RedisConstant.NOTIFY_CHANNEL, message);
    }
}
