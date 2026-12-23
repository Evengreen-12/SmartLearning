package com.zhixing.smartlearning.live.ws;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zhixing.smartlearning.live.security.AuthUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 直播间弹幕 WebSocket 处理器：
 * 连接地址 ws://host:port/ws/live/{roomId}，握手阶段完成 JWT 与课程权限校验；
 * 新弹幕通过 REST 写入数据库后由本处理器广播给同房间所有在线连接。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LiveWebSocketHandler extends TextWebSocketHandler {

    public static final String ATTR_ROOM_ID = "roomId";
    public static final String ATTR_USER = "authUser";

    private final ObjectMapper objectMapper;
    private final ConcurrentHashMap<String, Set<WebSocketSession>> roomSessions = new ConcurrentHashMap<>();

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        String roomId = (String) session.getAttributes().get(ATTR_ROOM_ID);
        if (roomId == null) {
            safeClose(session);
            return;
        }
        roomSessions.computeIfAbsent(roomId, key -> ConcurrentHashMap.newKeySet()).add(session);
        broadcastOnline(roomId);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        String roomId = (String) session.getAttributes().get(ATTR_ROOM_ID);
        if (roomId == null) {
            return;
        }
        Set<WebSocketSession> sessions = roomSessions.get(roomId);
        if (sessions != null) {
            sessions.remove(session);
            if (sessions.isEmpty()) {
                roomSessions.remove(roomId);
            }
        }
        broadcastOnline(roomId);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        safeClose(session);
    }

    /** 将新弹幕广播给指定直播间内的所有 WebSocket 连接。 */
    public void broadcast(String roomId, Object payload) {
        Set<WebSocketSession> sessions = roomSessions.get(roomId);
        if (sessions == null || sessions.isEmpty()) {
            return;
        }
        String json;
        try {
            json = objectMapper.writeValueAsString(payload);
        } catch (IOException e) {
            log.warn("序列化直播弹幕失败: {}", e.getMessage());
            return;
        }
        TextMessage message = new TextMessage(json);
        for (WebSocketSession session : sessions) {
            if (!session.isOpen()) {
                sessions.remove(session);
                continue;
            }
            try {
                synchronized (session) {
                    session.sendMessage(message);
                }
            } catch (IOException | IllegalStateException e) {
                sessions.remove(session);
                safeClose(session);
            }
        }
    }

    /** 当前直播间在线学生数（按学生 userId 去重，教师不计入）。 */
    public int studentOnlineCount(String roomId) {
        Set<WebSocketSession> sessions = roomSessions.get(roomId);
        if (sessions == null || sessions.isEmpty()) {
            return 0;
        }
        Set<Long> students = new HashSet<>();
        for (WebSocketSession session : sessions) {
            if (!session.isOpen()) {
                continue;
            }
            Object attr = session.getAttributes().get(ATTR_USER);
            if (attr instanceof AuthUser user && user.isStudent() && user.id() != null) {
                students.add(user.id());
            }
        }
        return students.size();
    }

    /** 在线人数变化时向房间内所有人推送 ONLINE 事件（只统计学生）。 */
    private void broadcastOnline(String roomId) {
        int online = studentOnlineCount(roomId);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("type", "ONLINE");
        payload.put("roomId", roomId);
        payload.put("online", online);
        broadcast(roomId, payload);
    }

    private void safeClose(WebSocketSession session) {
        try {
            if (session.isOpen()) {
                session.close();
            }
        } catch (IOException ignored) {
            // 忽略关闭异常
        }
    }
}
