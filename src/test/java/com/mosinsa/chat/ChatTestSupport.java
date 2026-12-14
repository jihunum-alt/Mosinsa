package com.mosinsa.chat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.mockito.ArgumentCaptor;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.verify;

/** 상담 테스트 공통: 가짜 웹소켓 세션 만들기 / 받은 메시지 꺼내기 */
final class ChatTestSupport {

    static final ObjectMapper MAPPER = new ObjectMapper();

    static final ChatUser CUSTOMER_1 = new ChatUser(1, "user01", "김민준", false);
    static final ChatUser CUSTOMER_2 = new ChatUser(2, "user02", "이서연", false);
    static final ChatUser ADMIN = new ChatUser(7, "admin", "관리자", true);

    private ChatTestSupport() {
    }

    static WebSocketSession session(String id, ChatUser user) {
        WebSocketSession s = mock(WebSocketSession.class);
        Map<String, Object> attributes = new HashMap<>();
        attributes.put(ChatUser.ATTRIBUTE, user);
        given(s.getId()).willReturn(id);
        given(s.isOpen()).willReturn(true);
        given(s.getAttributes()).willReturn(attributes);
        return s;
    }

    /** 이 세션이 받은 메시지들 (JSON) */
    static List<JsonNode> received(WebSocketSession s) throws Exception {
        if (mockingDetails(s).getInvocations().stream().noneMatch(i -> i.getMethod().getName().equals("sendMessage"))) {
            return List.of();
        }
        ArgumentCaptor<TextMessage> captor = ArgumentCaptor.forClass(TextMessage.class);
        verify(s, atLeast(1)).sendMessage(captor.capture());
        return captor.getAllValues().stream().map(m -> {
            try {
                return MAPPER.readTree(m.getPayload());
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }).toList();
    }

    /** 받은 메시지 중 type 이 같은 것만 */
    static List<JsonNode> received(WebSocketSession s, String type) throws Exception {
        return received(s).stream().filter(j -> type.equals(j.path("type").asText())).toList();
    }
}
