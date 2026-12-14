package com.mosinsa.chat;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.List;

import static com.mosinsa.chat.ChatTestSupport.ADMIN;
import static com.mosinsa.chat.ChatTestSupport.CUSTOMER_1;
import static com.mosinsa.chat.ChatTestSupport.CUSTOMER_2;
import static com.mosinsa.chat.ChatTestSupport.MAPPER;
import static com.mosinsa.chat.ChatTestSupport.received;
import static com.mosinsa.chat.ChatTestSupport.session;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * 웹소켓 핸들러: 브라우저가 보낸 JSON 을 검사하고 ChatHub 에 넘기는지
 *   (ConcurrentWebSocketSessionDecorator 가 원래 세션의 sendMessage 를 부르므로 원래 세션으로 확인)
 */
class ChatWebSocketHandlerTest {

    ChatWebSocketHandler handler;
    WebSocketSession c1;
    WebSocketSession c2;
    WebSocketSession admin;

    @BeforeEach
    void setUp() throws Exception {
        handler = new ChatWebSocketHandler(new ChatHub(ChatHoursTest.at("10:00:00"),
                new InMemoryChatMessageStore(CUSTOMER_1, CUSTOMER_2), MAPPER), MAPPER);
        c1 = session("c1", CUSTOMER_1);
        c2 = session("c2", CUSTOMER_2);
        admin = session("a", ADMIN);
        handler.afterConnectionEstablished(c1);
        handler.afterConnectionEstablished(c2);
        handler.afterConnectionEstablished(admin);
    }

    private void send(WebSocketSession s, String json) throws Exception {
        handler.handleTextMessage(s, new TextMessage(json));
    }

    private List<String> errors(WebSocketSession s) throws Exception {
        return received(s, "error").stream().map(j -> j.path("message").asText()).toList();
    }

    @Test
    void customerCannotSendToAnotherCustomersRoom() throws Exception {
        // 고객이 "to" 를 2번(다른 고객)으로 넣어도 자기 대화방으로만 감
        send(c1, "{\"type\":\"message\",\"to\":2,\"text\":\"몰래 보내기\"}");

        assertThat(received(c2, "message")).isEmpty();
        JsonNode toAdmin = received(admin, "message").get(0);
        assertThat(toAdmin.path("userId").asLong()).isEqualTo(1);
        assertThat(toAdmin.path("sender").asText()).isEqualTo("CUSTOMER");
    }

    @Test
    void customerCannotPretendToBeAdmin() throws Exception {
        send(c1, "{\"type\":\"message\",\"sender\":\"ADMIN\",\"name\":\"관리자\",\"text\":\"가짜 공지\"}");

        JsonNode msg = received(admin, "message").get(0);
        assertThat(msg.path("sender").asText()).isEqualTo("CUSTOMER");
        assertThat(msg.path("name").asText()).isEqualTo("김민준");
    }

    @Test
    void customerCannotOpenOtherRooms() throws Exception {
        send(c1, "{\"type\":\"open\",\"userId\":2}");

        assertThat(errors(c1)).containsExactly("잘못된 요청입니다.");
        assertThat(received(c1, "history")).hasSize(1);   // 연결할 때 받은 자기 대화만
    }

    @Test
    void scriptTextIsDeliveredAsPlainText() throws Exception {
        send(c1, "{\"type\":\"message\",\"text\":\"<script>alert(1)</script>\"}");

        // 서버는 글자 그대로 전달하고, 화면(chat.js)은 textContent 로 넣어서 실행되지 않음
        assertThat(received(admin, "message").get(0).path("text").asText()).isEqualTo("<script>alert(1)</script>");
    }

    @Test
    void rejectsInvalidJsonTooLongAndBlank() throws Exception {
        send(c1, "이건 JSON 이 아님");
        send(c1, "{\"type\":\"message\",\"text\":\"" + "가".repeat(ChatWebSocketHandler.MAX_TEXT + 1) + "\"}");
        send(c1, "{\"type\":\"message\",\"text\":\"   \"}");

        assertThat(errors(c1)).containsExactly("잘못된 요청입니다.", "메시지는 500자까지 보낼 수 있습니다.");
        assertThat(received(admin, "message")).isEmpty();
    }

    @Test
    void rateLimitStopsFlooding() throws Exception {
        for (int i = 0; i < ChatWebSocketHandler.RATE_LIMIT + 3; i++) {
            send(c1, "{\"type\":\"message\",\"text\":\"도배 " + i + "\"}");
        }
        assertThat(received(admin, "message")).hasSize(ChatWebSocketHandler.RATE_LIMIT);
        assertThat(errors(c1)).hasSize(3).allMatch(m -> m.contains("너무 빠르게"));
    }

    @Test
    void adminReplyAndDisconnect() throws Exception {
        send(c1, "{\"type\":\"message\",\"text\":\"안녕하세요\"}");
        send(admin, "{\"type\":\"message\",\"to\":1,\"text\":\"네 말씀하세요\"}");

        assertThat(received(c1, "message")).extracting(j -> j.path("text").asText())
                .containsExactly("안녕하세요", "네 말씀하세요");

        handler.afterConnectionClosed(admin, CloseStatus.NORMAL);
        List<JsonNode> statuses = received(c1, "status");
        assertThat(statuses.get(statuses.size() - 1).path("adminOnline").asBoolean()).isFalse();
    }
}
