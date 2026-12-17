package com.sky.config;

import com.sky.websocket.WebSocketServer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

/**
 * WebSocket配置类
 * <p>
 * 用 Spring 自己的 {@link WebSocketConfigurer} 注册端点，路径仍然是 {@code /ws/{sid}}，前端无需改动。
 * <p>
 * 这里没有用 {@code ServerEndpointExporter}：那种方式要靠 Servlet 容器扫描
 * {@code @ServerEndpoint} 注解再注册端点，在嵌入式 Tomcat 下没有注册成功，
 * 导致 {@code /ws/{sid}} 一直 404、商家端收不到实时提醒。
 */
@Configuration
@EnableWebSocket
public class WebSocketConfiguration implements WebSocketConfigurer {

    @Autowired
    private WebSocketServer webSocketServer;

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(webSocketServer, "/ws/{sid}")
                //允许跨域，方便前端直接连本机后端调试
                .setAllowedOrigins("*");
    }
}
