package com.sky.websocket;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WebSocket服务
 * <p>
 * 用 Spring 的 {@link TextWebSocketHandler} 实现，端点由 Spring MVC 的
 * WebSocketHandlerMapping 统一注册（见 {@code WebSocketConfiguration}），
 * 不再依赖 Servlet 容器去扫描 {@code @ServerEndpoint}。
 * <p>
 * 原来的写法是 {@code @ServerEndpoint("/ws/{sid}")} + {@code ServerEndpointExporter}，
 * 依赖 Tomcat 的 ServletContainerInitializer 去扫描并注册端点，在嵌入式 Tomcat 下端点没有注册成功，
 * 表现为前端连 {@code /ws/{sid}} 一直返回 404，商家端因此收不到「待接单」「催单」提醒。
 * 改成 Spring 自己的注册方式后，路径仍然是 {@code /ws/{sid}}，前端无需改动。
 */
@Component
@Slf4j
public class WebSocketServer extends TextWebSocketHandler {

    /**
     * 存放会话对象，key 是客户端随机生成的 sid
     * <p>
     * 用 ConcurrentHashMap：WebSocket 的回调由容器线程触发，多个客户端同时连接/断开时
     * 普通 HashMap 会有并发问题
     */
    private static final Map<String, WebSocketSession> SESSION_MAP = new ConcurrentHashMap<>();

    /**
     * 连接建立成功调用的方法
     */
    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        String sid = getSid(session);
        SESSION_MAP.put(sid, session);
        log.info("客户端{}建立WebSocket连接，当前在线数：{}", sid, SESSION_MAP.size());
    }

    /**
     * 收到客户端消息后调用的方法
     */
    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        log.info("收到来自客户端{}的信息：{}", getSid(session), message.getPayload());
    }

    /**
     * 连接关闭调用的方法
     */
    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        String sid = getSid(session);
        SESSION_MAP.remove(sid);
        log.info("客户端{}的WebSocket连接已断开，当前在线数：{}", sid, SESSION_MAP.size());
    }

    /**
     * 把消息推给「本节点」连着的所有客户端
     * <p>
     * 它已经不是业务侧的入口了：业务代码统一调
     * {@link com.sky.service.NotifyService#sendToAllClient}，由那条路把消息发到 Redis 频道，
     * 各节点订阅到之后再回到这里，推自己连着的会话（见 {@code RedisListenerConfiguration}）。
     * 这样多实例部署时，商家端连在 A 节点、订单却在 B 节点产生，也能收到提醒
     *
     * @param message
     */
    public void sendToAllClient(String message) {
        Collection<WebSocketSession> sessions = SESSION_MAP.values();
        for (WebSocketSession session : sessions) {
            try {
                //服务器向客户端发送消息
                if (session.isOpen()) {
                    session.sendMessage(new TextMessage(message));
                }
            } catch (IOException e) {
                log.error("向客户端{}推送消息失败", getSid(session), e);
            }
        }
    }

    /**
     * 从连接地址里取出客户端标识，形如 /ws/{sid}
     *
     * @param session
     * @return sid
     */
    private String getSid(WebSocketSession session) {
        String path = session.getUri() == null ? "" : session.getUri().getPath();
        int index = path.lastIndexOf('/');
        return index >= 0 ? path.substring(index + 1) : path;
    }
}
