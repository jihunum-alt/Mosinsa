package com.mosinsa.chat;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mosinsa.chat.ChatMessageStore.ConversationSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 실시간 상담의 중심: 누가 접속해 있는지 기억하고, 메시지를 알맞은 사람에게 보냄
 *
 *   고객  → 자기 대화방(자기 회원 번호)에만 메시지를 보낼 수 있고, 자기 대화만 받음
 *   상담원(관리자) → 모든 대화방 목록을 보고, 고른 고객에게 답장
 *
 * 대화 내용은 DB(CHAT_MESSAGES)에 저장 → 서버를 재시작해도 남아 있음 (ChatMessageStore)
 * 접속 정보(누가 연결돼 있는지)만 메모리에 둠
 *   - 접속 정보는 여러 스레드가 동시에 바꿀 수 있어서 Concurrent 컬렉션 사용
 *   - DB 저장/조회는 잠금(lock) 밖에서 해서, DB 가 느려도 다른 대화가 멈추지 않게 함
 *   - 웹소켓 전송은 ChatWebSocketHandler 가 동시 전송에 안전한 세션으로 감싸서 넘겨줌
 */
@Component
public class ChatHub {

    private static final Logger log = LoggerFactory.getLogger(ChatHub.class);

    /** 대화방을 열 때 불러오는 최근 메시지 수 */
    static final int MAX_HISTORY = 100;
    /** 상담원 화면 목록에 보여줄 대화방 수 */
    static final int MAX_CONVERSATIONS = 50;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    /** 고객 회원 번호 → 그 고객이 연 웹소켓들 (탭을 여러 개 열 수 있음) */
    private final Map<Long, Set<WebSocketSession>> customerSessions = new ConcurrentHashMap<>();
    /** 접속 중인 고객 정보 (아직 메시지를 안 보낸 고객도 상담원 목록에 보이게) */
    private final Map<Long, ChatUser> onlineCustomers = new ConcurrentHashMap<>();
    /** 접속 중인 상담원 웹소켓들 */
    private final Set<WebSocketSession> adminSessions = ConcurrentHashMap.newKeySet();

    private final ChatHours hours;
    private final ChatMessageStore store;
    private final ObjectMapper objectMapper;

    public ChatHub(ChatHours hours, ChatMessageStore store, ObjectMapper objectMapper) {
        this.hours = hours;
        this.store = store;
        this.objectMapper = objectMapper;
    }

    // =================================================================
    // 접속 / 종료
    // =================================================================

    public void connected(WebSocketSession session, ChatUser user) {
        if (user.admin()) {
            adminSessions.add(session);
            send(session, status());
            send(session, conversationList());
            broadcastToCustomers(status());   // 고객 화면에 "상담원 접속 중" 표시
        } else {
            customerSessions.computeIfAbsent(user.userId(), id -> ConcurrentHashMap.newKeySet()).add(session);
            onlineCustomers.put(user.userId(), user);
            send(session, status());
            send(session, history(user.userId(), user.name()));
            broadcastToAdmins(conversationList());   // 상담원 목록에 "접속 중" 표시
        }
    }

    public void disconnected(WebSocketSession session, ChatUser user) {
        if (user.admin()) {
            adminSessions.remove(session);
            if (adminSessions.isEmpty()) {
                broadcastToCustomers(status());
            }
        } else {
            // 이 고객의 마지막 탭이 닫혔을 때만 "접속 안 함"으로
            customerSessions.computeIfPresent(user.userId(), (id, sessions) -> {
                sessions.remove(session);
                if (sessions.isEmpty()) {
                    onlineCustomers.remove(id);
                    return null;   // null 을 돌려주면 Map 에서 지워짐
                }
                return sessions;
            });
            broadcastToAdmins(conversationList());
        }
    }

    // =================================================================
    // 메시지
    // =================================================================

    /** 고객이 보낸 메시지: 운영 시간에만 받음 */
    public void fromCustomer(WebSocketSession session, ChatUser user, String text) {
        if (!hours.isOpen()) {
            send(session, error("지금은 상담 시간이 아닙니다. (" + hours.label() + ")"));
            send(session, status());
            return;
        }
        ChatMessage message = new ChatMessage(user.userId(), ChatMessage.CUSTOMER, user.name(), text, now());
        if (!save(session, message, user.userId())) {
            return;
        }
        Map<String, Object> payload = messagePayload(message);
        sendToCustomer(user.userId(), payload);
        broadcastToAdmins(payload);
        broadcastToAdmins(conversationList());
    }

    /** 상담원이 보낸 답장: 받는 고객은 상담원이 고른 대화방 (운영 시간이 끝나도 마무리 답장은 가능) */
    public void fromAdmin(WebSocketSession session, ChatUser admin, long toUserId, String text) {
        if (!roomExists(toUserId)) {
            send(session, error("없는 대화방입니다."));
            return;
        }
        ChatMessage message = new ChatMessage(toUserId, ChatMessage.ADMIN, admin.name(), text, now());
        if (!save(session, message, admin.userId())) {
            return;
        }
        markRead(toUserId);   // 답장했으면 고객 메시지는 읽은 것으로 봄

        Map<String, Object> payload = messagePayload(message);
        sendToCustomer(toUserId, payload);
        broadcastToAdmins(payload);
        broadcastToAdmins(conversationList());
    }

    /** 상담원이 대화방을 열었을 때: 지난 대화를 보내 주고 읽음 처리 */
    public void adminOpened(WebSocketSession session, long userId) {
        if (!roomExists(userId)) {
            send(session, error("없는 대화방입니다."));
            return;
        }
        markRead(userId);
        String name = customerName(userId);
        send(session, history(userId, name));
        broadcastToAdmins(conversationList());
    }

    /** 잘못된 요청 등을 그 연결에만 알림 */
    public void sendError(WebSocketSession session, String message) {
        send(session, error(message));
    }

    /** 대화방 = 지금 접속해 있거나, DB 에 대화가 남아 있는 고객 */
    private boolean roomExists(long userId) {
        if (onlineCustomers.containsKey(userId)) {
            return true;
        }
        try {
            return store.hasMessages(userId);
        } catch (DataAccessException e) {
            log.error("상담 대화방 조회 실패", e);
            return false;
        }
    }

    private boolean save(WebSocketSession session, ChatMessage message, long senderId) {
        try {
            store.save(message, senderId);
            return true;
        } catch (DataAccessException e) {
            log.error("상담 메시지 저장 실패 (userId={})", message.userId(), e);
            send(session, error("메시지를 저장하지 못했습니다. 잠시 후 다시 보내 주세요."));
            return false;
        }
    }

    private void markRead(long userId) {
        try {
            store.markRead(userId);
        } catch (DataAccessException e) {
            log.error("상담 읽음 처리 실패 (userId={})", userId, e);
        }
    }

    private String customerName(long userId) {
        ChatUser online = onlineCustomers.get(userId);
        if (online != null) {
            return online.name();
        }
        try {
            return store.findCustomer(userId).map(ChatMessageStore.Customer::name).orElse("고객");
        } catch (DataAccessException e) {
            return "고객";
        }
    }

    // =================================================================
    // 보낼 데이터 (JSON 으로 바뀜)
    // =================================================================

    private Map<String, Object> status() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", "status");
        m.put("open", hours.isOpen());
        m.put("hours", hours.label());
        m.put("adminOnline", !adminSessions.isEmpty());
        return m;
    }

    private Map<String, Object> history(long userId, String name) {
        List<ChatMessage> messages;
        try {
            messages = store.findRecent(userId, MAX_HISTORY);
        } catch (DataAccessException e) {
            log.error("상담 기록 조회 실패 (userId={})", userId, e);
            return error("지난 상담 기록을 불러오지 못했습니다.");
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", "history");
        m.put("userId", userId);
        m.put("name", name);
        m.put("messages", messages.stream().map(this::messageFields).toList());
        return m;
    }

    private Map<String, Object> messagePayload(ChatMessage message) {
        Map<String, Object> m = messageFields(message);
        m.put("type", "message");
        return m;
    }

    private Map<String, Object> messageFields(ChatMessage message) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("userId", message.userId());
        m.put("sender", message.sender());
        m.put("name", message.name());
        m.put("text", message.text());
        m.put("time", message.sentAt().format(TIME));
        return m;
    }

    /**
     * 상담원 화면 왼쪽 목록
     *   1) DB 에서 최근 대화 순으로
     *   2) 지금 접속해 있지만 아직 메시지를 안 보낸 고객은 맨 위에 추가
     */
    private Map<String, Object> conversationList() {
        if (adminSessions.isEmpty()) {
            return null;   // 받을 상담원이 없으면 DB 조회도 안 함
        }
        List<ConversationSummary> rows;
        try {
            rows = store.findConversations(MAX_CONVERSATIONS);
        } catch (DataAccessException e) {
            log.error("상담 목록 조회 실패", e);
            return error("상담 목록을 불러오지 못했습니다.");
        }

        List<Map<String, Object>> items = new ArrayList<>();
        Set<Long> listed = new HashSet<>();
        for (ConversationSummary row : rows) {
            listed.add(row.userId());
        }
        for (ChatUser online : onlineCustomers.values()) {
            if (!listed.contains(online.userId())) {
                items.add(item(online.userId(), online.loginId(), online.name(), "", null, 0));
            }
        }
        for (ConversationSummary row : rows) {
            items.add(item(row.userId(), row.loginId(), row.name(), row.lastText(), row.lastAt(), row.unread()));
        }

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", "conversations");
        m.put("items", items);
        return m;
    }

    private Map<String, Object> item(long userId, String loginId, String name, String lastText,
                                     LocalDateTime lastAt, int unread) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("userId", userId);
        item.put("loginId", loginId);
        item.put("name", name);
        item.put("online", onlineCustomers.containsKey(userId));
        item.put("unread", unread);
        item.put("lastText", lastText == null ? "" : lastText);
        item.put("lastTime", lastAt == null ? "" : formatLastAt(lastAt));
        return item;
    }

    /** 오늘이면 시:분, 아니면 월/일 */
    private static String formatLastAt(LocalDateTime at) {
        return at.toLocalDate().equals(now().toLocalDate())
                ? at.format(TIME) : at.format(DateTimeFormatter.ofPattern("MM/dd"));
    }

    private static Map<String, Object> error(String message) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("type", "error");
        m.put("message", message);
        return m;
    }

    // =================================================================
    // 보내기
    // =================================================================

    private void sendToCustomer(long userId, Map<String, Object> payload) {
        for (WebSocketSession s : customerSessions.getOrDefault(userId, Set.of())) {
            send(s, payload);
        }
    }

    private void broadcastToAdmins(Map<String, Object> payload) {
        for (WebSocketSession s : adminSessions) {
            send(s, payload);
        }
    }

    private void broadcastToCustomers(Map<String, Object> payload) {
        for (Set<WebSocketSession> sessions : customerSessions.values()) {
            for (WebSocketSession s : sessions) {
                send(s, payload);
            }
        }
    }

    private void send(WebSocketSession session, Map<String, Object> payload) {
        if (payload == null || !session.isOpen()) {
            return;
        }
        try {
            session.sendMessage(new TextMessage(objectMapper.writeValueAsString(payload)));
        } catch (JsonProcessingException e) {
            log.error("상담 메시지 변환 실패", e);
        } catch (IOException | IllegalStateException e) {
            log.debug("상담 메시지 전송 실패 (연결 끊김): {}", e.getMessage());
        }
    }

    private static LocalDateTime now() {
        return LocalDateTime.now(ChatHours.ZONE);
    }
}
