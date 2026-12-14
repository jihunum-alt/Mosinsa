package com.mosinsa.chat;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 상담 메시지 저장소
 *   실제로는 JdbcChatMessageStore (Oracle CHAT_MESSAGES 테이블)
 *   테스트에서는 DB 없이 메모리로 바꿔 끼울 수 있게 인터페이스로 분리
 */
public interface ChatMessageStore {

    /** 대화방 목록 한 줄 */
    record ConversationSummary(long userId, String loginId, String name,
                               String lastText, LocalDateTime lastAt, int unread) {
    }

    /** 고객 기본 정보 */
    record Customer(long userId, String loginId, String name) {
    }

    /**
     * 메시지 저장
     * @param senderId 실제로 보낸 회원 번호 (상담원이면 관리자 번호)
     */
    void save(ChatMessage message, long senderId);

    /** 대화방의 최근 메시지 limit 개 (오래된 것부터) */
    List<ChatMessage> findRecent(long userId, int limit);

    /** 최근 대화가 있었던 순서로 대화방 limit 개 */
    List<ConversationSummary> findConversations(int limit);

    /** 대화방(고객)이 있는지: 메시지가 한 번이라도 오갔는지 */
    boolean hasMessages(long userId);

    /** 고객 정보 (USERS) */
    Optional<Customer> findCustomer(long userId);

    /** 이 고객이 보낸 메시지를 모두 읽음 처리 */
    void markRead(long userId);
}
