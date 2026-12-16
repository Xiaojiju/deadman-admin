package com.mtfm.deadman.plugin.websocket.session;

import java.io.EOFException;
import java.io.IOException;

import com.mtfm.deadman.plugin.websocket.spi.WebSocketPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PingMessage;
import org.springframework.web.socket.PongMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.WebSocketMessage;
import org.springframework.web.socket.WebSocketSession;

/**
 * 通道 WebSocket 处理器：维护会话注册表。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChannelWebSocketHandler implements WebSocketHandler {

    private final WebSocketSessionRegistry sessionRegistry;

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        WebSocketPrincipal principal = (WebSocketPrincipal) session.getAttributes().get(WebSocketHandshakeInterceptor.ATTR_PRINCIPAL);
        if (principal == null) {
            return;
        }
        sessionRegistry.register(principal.channelCode(), principal.userKey(), session);
        log.debug("WebSocket 已连接 channel={} userKey={}", principal.channelCode(), principal.userKey());
    }

    @Override
    public void handleMessage(WebSocketSession session, WebSocketMessage<?> message) throws Exception {
        if (message instanceof PingMessage ping) {
            sendMessage(session, new PongMessage(ping.getPayload()));
            return;
        }
        if (message instanceof TextMessage textMessage && isPingPayload(textMessage.getPayload())) {
            sendMessage(session, new TextMessage("pong"));
        }
    }

    private static boolean isPingPayload(CharSequence payload) {
        return "ping".equalsIgnoreCase(payload.toString().trim());
    }

    private void sendMessage(WebSocketSession session, WebSocketMessage<?> outbound) throws Exception {
        synchronized (session) {
            if (session.isOpen()) {
                session.sendMessage(outbound);
            }
        }
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        // 登录切换、页面刷新、前端 effect cleanup 关闭连接时，对端常直接掐 TCP，
        // Tomcat 会以 EOFException / 连接重置形式上送，属于预期断连而非业务故障。
        if (isBenignDisconnect(exception)) {
            log.debug("WebSocket 对端断开 sessionId={}：{}", session.getId(), exception.toString());
            return;
        }
        log.warn("WebSocket 传输错误 sessionId={}", session.getId(), exception);
    }

    /**
     * 判断是否为客户端正常/半正常断开（无需告警）。
     *
     * @param exception 传输异常
     * @return 是否可降级为 debug
     */
    private static boolean isBenignDisconnect(Throwable exception) {
        Throwable cursor = exception;
        while (cursor != null) {
            if (cursor instanceof EOFException) {
                return true;
            }
            String message = cursor.getMessage();
            if (cursor instanceof IOException && message != null) {
                String lower = message.toLowerCase();
                if (lower.contains("broken pipe")
                        || lower.contains("connection reset")
                        || lower.contains("closed")
                        || lower.contains("forcibly closed")) {
                    return true;
                }
            }
            cursor = cursor.getCause();
        }
        return false;
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus closeStatus) {
        WebSocketPrincipal principal = (WebSocketPrincipal) session.getAttributes().get(WebSocketHandshakeInterceptor.ATTR_PRINCIPAL);
        if (principal != null) {
            sessionRegistry.remove(principal.channelCode(), principal.userKey());
        }
    }

    @Override
    public boolean supportsPartialMessages() {
        return false;
    }
}
