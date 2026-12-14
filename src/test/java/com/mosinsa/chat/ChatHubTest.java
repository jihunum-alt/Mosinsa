package com.mosinsa.chat;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.WebSocketSession;

import java.util.List;

import static com.mosinsa.chat.ChatTestSupport.ADMIN;
import static com.mosinsa.chat.ChatTestSupport.CUSTOMER_1;
import static com.mosinsa.chat.ChatTestSupport.CUSTOMER_2;
import static com.mosinsa.chat.ChatTestSupport.MAPPER;
import static com.mosinsa.chat.ChatTestSupport.received;
import static com.mosinsa.chat.ChatTestSupport.session;
import static org.assertj.core.api.Assertions.assertThat;

class ChatHubTest {

    InMemoryChatMessageStore store = new InMemoryChatMessageStore(CUSTOMER_1, CUSTOMER_2);
    ChatHub openHub = new ChatHub(ChatHoursTest.at("10:00:00"), store, MAPPER);
    ChatHub closedHub = new ChatHub(ChatHoursTest.at("20:00:00"), store, MAPPER);

    @Test
    void customerMessageGoesOnlyToSelfAndAdmins() throws Exception {
        WebSocketSession c1 = session("c1", CUSTOMER_1);
        WebSocketSession c2 = session("c2", CUSTOMER_2);
        WebSocketSession admin = session("a", ADMIN);
        openHub.connected(c1, CUSTOMER_1);
        openHub.connected(c2, CUSTOMER_2);
        openHub.connected(admin, ADMIN);

        openHub.fromCustomer(c1, CUSTOMER_1, "사이즈 문의요");

        assertThat(received(c1, "message")).hasSize(1);
        assertThat(received(admin, "message")).extracting(j -> j.path("text").asText()).containsExactly("사이즈 문의요");
        assertThat(received(c2, "message")).isEmpty();   // 다른 고객은 못 받음
    }

    @Test
    void adminReplyGoesToChosenCustomerOnly() throws Exception {
        WebSocketSession c1 = session("c1", CUSTOMER_1);
        WebSocketSession c2 = session("c2", CUSTOMER_2);
        WebSocketSession admin = session("a", ADMIN);
        openHub.connected(c1, CUSTOMER_1);
        openHub.connected(c2, CUSTOMER_2);
        openHub.connected(admin, ADMIN);

        openHub.fromAdmin(admin, ADMIN, 1, "L 사이즈 추천드려요");

        JsonNode msg = received(c1, "message").get(0);
        assertThat(msg.path("sender").asText()).isEqualTo("ADMIN");
        assertThat(msg.path("name").asText()).isEqualTo("관리자");
        assertThat(received(c2, "message")).isEmpty();
    }

    @Test
    void customerCannotSendOutsideHours() throws Exception {
        WebSocketSession c1 = session("c1", CUSTOMER_1);
        WebSocketSession admin = session("a", ADMIN);
        closedHub.connected(c1, CUSTOMER_1);
        closedHub.connected(admin, ADMIN);

        closedHub.fromCustomer(c1, CUSTOMER_1, "늦은 문의");

        assertThat(received(c1, "error").get(0).path("message").asText()).contains("상담 시간이 아닙니다");
        assertThat(received(admin, "message")).isEmpty();
        assertThat(received(c1, "status").get(0).path("open").asBoolean()).isFalse();
        assertThat(store.size()).isZero();   // 시간 외 메시지는 저장도 안 함
    }

    /** 서버를 재시작해도(= ChatHub 를 새로 만들어도) DB 에 저장된 대화가 남아 있음 */
    @Test
    void conversationSurvivesServerRestart() throws Exception {
        WebSocketSession c1 = session("c1", CUSTOMER_1);
        WebSocketSession admin = session("a", ADMIN);
        openHub.connected(c1, CUSTOMER_1);
        openHub.connected(admin, ADMIN);
        openHub.fromCustomer(c1, CUSTOMER_1, "재시작 전 문의");
        openHub.fromAdmin(admin, ADMIN, 1, "재시작 전 답변");

        ChatHub restarted = new ChatHub(ChatHoursTest.at("10:00:00"), store, MAPPER);

        // 고객이 다시 접속하면 지난 대화가 보임
        WebSocketSession again = session("c1b", CUSTOMER_1);
        restarted.connected(again, CUSTOMER_1);
        JsonNode messages = received(again, "history").get(0).path("messages");
        assertThat(messages).extracting(j -> j.path("text").asText()).containsExactly("재시작 전 문의", "재시작 전 답변");
        assertThat(messages.get(1).path("sender").asText()).isEqualTo("ADMIN");

        // 고객이 접속해 있지 않아도 상담원 목록에 대화방이 남아 있고 열 수 있음
        restarted.disconnected(again, CUSTOMER_1);
        WebSocketSession admin2 = session("a2", ADMIN);
        restarted.connected(admin2, ADMIN);
        JsonNode item = received(admin2, "conversations").get(0).path("items").get(0);
        assertThat(item.path("loginId").asText()).isEqualTo("user01");
        assertThat(item.path("online").asBoolean()).isFalse();
        assertThat(item.path("lastText").asText()).isEqualTo("재시작 전 답변");

        restarted.adminOpened(admin2, 1);
        assertThat(received(admin2, "history").get(0).path("name").asText()).isEqualTo("김민준");
    }

    /** DB 저장에 실패하면 상대에게 전달하지 않고 보낸 사람에게 알림 */
    @Test
    void messageIsNotDeliveredWhenSaveFails() throws Exception {
        ChatMessageStore broken = new InMemoryChatMessageStore(CUSTOMER_1) {
            @Override
            public void save(ChatMessage message, long senderId) {
                throw new org.springframework.dao.DataAccessResourceFailureException("DB 연결 끊김");
            }
        };
        ChatHub hub = new ChatHub(ChatHoursTest.at("10:00:00"), broken, MAPPER);
        WebSocketSession c1 = session("c1", CUSTOMER_1);
        WebSocketSession admin = session("a", ADMIN);
        hub.connected(c1, CUSTOMER_1);
        hub.connected(admin, ADMIN);

        hub.fromCustomer(c1, CUSTOMER_1, "저장 안 될 메시지");

        assertThat(received(c1, "error").get(0).path("message").asText()).contains("저장하지 못했습니다");
        assertThat(received(admin, "message")).isEmpty();
        assertThat(received(c1, "message")).isEmpty();
    }

    @Test
    void statusTellsWhetherAdminIsOnline() throws Exception {
        WebSocketSession c1 = session("c1", CUSTOMER_1);
        openHub.connected(c1, CUSTOMER_1);
        WebSocketSession admin = session("a", ADMIN);
        openHub.connected(admin, ADMIN);
        openHub.disconnected(admin, ADMIN);

        List<Boolean> online = received(c1, "status").stream().map(j -> j.path("adminOnline").asBoolean()).toList();
        assertThat(online).containsExactly(false, true, false);   // 처음 → 상담원 접속 → 상담원 나감
    }

    @Test
    void reconnectingCustomerGetsHistory() throws Exception {
        WebSocketSession first = session("c1", CUSTOMER_1);
        openHub.connected(first, CUSTOMER_1);
        openHub.fromCustomer(first, CUSTOMER_1, "첫 메시지");
        openHub.disconnected(first, CUSTOMER_1);

        WebSocketSession again = session("c1b", CUSTOMER_1);
        openHub.connected(again, CUSTOMER_1);

        JsonNode history = received(again, "history").get(0);
        assertThat(history.path("messages")).hasSize(1);
        assertThat(history.path("messages").get(0).path("text").asText()).isEqualTo("첫 메시지");
    }

    @Test
    void adminSeesConversationListWithUnreadCount() throws Exception {
        WebSocketSession c1 = session("c1", CUSTOMER_1);
        WebSocketSession admin = session("a", ADMIN);
        openHub.connected(admin, ADMIN);
        openHub.connected(c1, CUSTOMER_1);
        openHub.fromCustomer(c1, CUSTOMER_1, "하나");
        openHub.fromCustomer(c1, CUSTOMER_1, "둘");

        List<JsonNode> lists = received(admin, "conversations");
        JsonNode item = lists.get(lists.size() - 1).path("items").get(0);
        assertThat(item.path("loginId").asText()).isEqualTo("user01");
        assertThat(item.path("unread").asInt()).isEqualTo(2);
        assertThat(item.path("online").asBoolean()).isTrue();
        assertThat(item.path("lastText").asText()).isEqualTo("둘");

        openHub.adminOpened(admin, 1);   // 대화방을 열면 읽음 처리
        lists = received(admin, "conversations");
        assertThat(lists.get(lists.size() - 1).path("items").get(0).path("unread").asInt()).isZero();
    }

    @Test
    void adminCannotReplyToUnknownRoom() throws Exception {
        WebSocketSession admin = session("a", ADMIN);
        openHub.connected(admin, ADMIN);

        openHub.fromAdmin(admin, ADMIN, 999, "누구세요");

        assertThat(received(admin, "error").get(0).path("message").asText()).isEqualTo("없는 대화방입니다.");
    }

    @Test
    void historyKeepsOnlyRecentMessages() throws Exception {
        WebSocketSession c1 = session("c1", CUSTOMER_1);
        openHub.connected(c1, CUSTOMER_1);
        for (int i = 1; i <= ChatHub.MAX_HISTORY + 20; i++) {
            openHub.fromCustomer(c1, CUSTOMER_1, "메시지 " + i);
        }
        WebSocketSession again = session("c1b", CUSTOMER_1);
        openHub.connected(again, CUSTOMER_1);

        JsonNode messages = received(again, "history").get(0).path("messages");
        assertThat(messages).hasSize(ChatHub.MAX_HISTORY);
        assertThat(messages.get(0).path("text").asText()).isEqualTo("메시지 21");
    }
}
