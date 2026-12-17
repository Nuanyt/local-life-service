package com.sky.config;

import com.sky.constant.RedisConstant;
import com.sky.websocket.WebSocketServer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

import java.nio.charset.StandardCharsets;

/**
 * 通知消息的 Redis 订阅配置
 * <p>
 * 订阅通知频道，收到消息后推给「本节点」连着的 WebSocket 客户端。
 * 每个应用实例都会注册一个监听容器，因此不管消息是哪个节点发出的，
 * 各节点都会收到同一条广播、各推自己的会话 —— 商家端连在哪个节点都不会漏消息
 */
@Configuration
@Slf4j
public class RedisListenerConfiguration {

    @Autowired
    private WebSocketServer webSocketServer;

    /**
     * 通知频道的监听容器
     * <p>
     * 容器会自己单独占一条连接做订阅，所以这里显式传入 RedisConnectionFactory，
     * 复用业务连接池里的连接来订阅
     */
    @Bean
    public RedisMessageListenerContainer notifyListenerContainer(RedisConnectionFactory redisConnectionFactory) {
        RedisMessageListenerContainer container = new RedisMessageListenerContainer();
        container.setConnectionFactory(redisConnectionFactory);
        container.addMessageListener((message, pattern) -> {
            //发送端用的是 StringRedisTemplate，频道里就是一段普通 JSON 文本
            String body = new String(message.getBody(), StandardCharsets.UTF_8);
            log.info("收到通知频道广播，推送给本节点客户端：{}", body);
            webSocketServer.sendToAllClient(body);
        }, new ChannelTopic(RedisConstant.NOTIFY_CHANNEL));
        log.info("通知频道监听器已注册：{}", RedisConstant.NOTIFY_CHANNEL);
        return container;
    }
}
