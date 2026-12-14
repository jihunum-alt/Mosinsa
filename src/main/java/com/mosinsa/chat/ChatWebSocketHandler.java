package com.mosinsa.chat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * /ws/chat 웹소켓으로 들어오는 메시지를 받아서 ChatHub 에 넘김
 *
 * 브라우저 → 서버 (JSON)
 *   고객   : {"type":"message", "text":"..."}
 *   상담원 : {"type":"message", "to":고객회원번호, "text":"..."}
 *            {"type":"open", "userId":고객회원번호}      (대화방 열기)
 *
 * 누가 보냈는지는 브라우저가 보낸 값이 아니라 연결할 때 확인한 ChatUser 로 판단
 *   → 고객이 "to" 를 넣어 남의 대화방에 보내려 해도 무시됨
 */
@Component
public class ChatWebSocketHandler extends TextWebSocketHandler {

    /** 메시지 최대 글자 수 */
    static final int MAX_TEXT = 500;
    /** 도배 방지: RATE_WINDOW_MS 동안 RATE_LIMIT 개까지 */
    static final int RATE_LIMIT = 5;
    static final long RATE_WINDOW_MS = 5_000;

    private final ChatHub hub;
    private final ObjectMapper objectMapper;

    /**
     * 원래 세션 id → 동시 전송이 안전한 세션
     *   WebSocketSession.sendMessage 는 여러 스레드가 동시에 부르면 안 돼서 Decorator 로 감쌈
     */
    private final Map<String, WebSocketSession> safeSessions = new ConcurrentHashMap<>();
    /** 세션 id → 최근 메시지 보낸 시각들 (도배 방지) */
    private final Map<String, Deque<Long>> sentTimes = new ConcurrentHashMap<>();

    public ChatWebSocketHandler(ChatHub hub, ObjectMapper objectMapper) {
        this.hub = hub;
        this.objectMapper = objectMapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        WebSocketSession safe = new ConcurrentWebSocketSessionDecorator(session, 5_000, 64 * 1024);
        safeSessions.put(session.getId(), safe);
        hub.connected(safe, user(session));
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        WebSocketSession safe = safeSessions.getOrDefault(session.getId(), session);
        ChatUser user = user(session);

        JsonNode json;
        try {
            json = objectMapper.readTree(message.getPayload());
        } catch (Exception e) {
            hub.sendError(safe, "잘못된 요청입니다.");
            return;
        }
        String type = json.path("type").asText("");

        // 상담원이 대화방을 열 때
        if ("open".equals(type) && user.admin()) {
            hub.adminOpened(safe, json.path("userId").asLong(-1));
            return;
        }
        if (!"message".equals(type)) {
            hub.sendError(safe, "잘못된 요청입니다.");
            return;
        }

        String text = json.path("text").asText("").strip();
        if (text.isEmpty()) {
            return;
        }
        if (text.length() > MAX_TEXT) {
            hub.sendError(safe, "메시지는 " + MAX_TEXT + "자까지 보낼 수 있습니다.");
            return;
        }
        if (tooFast(session.getId())) {
            hub.sendError(safe, "메시지를 너무 빠르게 보내고 있습니다. 잠시 후 다시 보내 주세요.");
            return;
        }

        if (user.admin()) {
            hub.fromAdmin(safe, user, json.path("to").asLong(-1), text);
        } else {
            hub.fromCustomer(safe, user, text);
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        WebSocketSession safe = safeSessions.remove(session.getId());
        sentTimes.remove(session.getId());
        if (safe != null) {
            hub.disconnected(safe, user(session));
        }
    }

    private static ChatUser user(WebSocketSession session) {
        return (ChatUser) session.getAttributes().get(ChatUser.ATTRIBUTE);
    }

    /** 최근 RATE_WINDOW_MS 안에 RATE_LIMIT 개를 넘게 보냈는지 */
    private boolean tooFast(String sessionId) {
        long now = System.currentTimeMillis();
        Deque<Long> times = sentTimes.computeIfAbsent(sessionId, id -> new ArrayDeque<>());
        synchronized (times) {
            while (!times.isEmpty() && now - times.peekFirst() > RATE_WINDOW_MS) {
                times.pollFirst();
            }
            if (times.size() >= RATE_LIMIT) {
                return true;
            }
            times.addLast(now);
            return false;
        }
    }
}
