package com.mosinsa.chat;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

/**
 * 상담 메시지를 Oracle CHAT_MESSAGES 테이블에 저장 / 조회 (db/create_chat_messages.sql)
 *   AdminQueryRepository 처럼 SQL 을 직접 씀 (:이름 자리에 값을 넣으므로 SQL 인젝션 걱정 없음)
 */
@Repository
@Transactional
public class JdbcChatMessageStore implements ChatMessageStore {

    private final NamedParameterJdbcTemplate jdbc;

    public JdbcChatMessageStore(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void save(ChatMessage message, long senderId) {
        jdbc.update("""
                INSERT INTO CHAT_MESSAGES (USER_ID, SENDER, SENDER_ID, CONTENT, READ_YN, SENT_AT)
                VALUES (:userId, :sender, :senderId, :content, :readYn, :sentAt)
                """, new MapSqlParameterSource()
                .addValue("userId", message.userId())
                .addValue("sender", message.sender())
                .addValue("senderId", senderId)
                .addValue("content", message.text())
                // 상담원이 보낸 메시지는 처음부터 읽은 것으로
                .addValue("readYn", ChatMessage.ADMIN.equals(message.sender()) ? "Y" : "N")
                .addValue("sentAt", Timestamp.valueOf(message.sentAt())));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ChatMessage> findRecent(long userId, int limit) {
        // 최근 limit 개를 고른 뒤, 화면에는 오래된 것부터 보이도록 다시 정렬
        return jdbc.query("""
                SELECT USER_ID, SENDER, SENDER_NAME, CONTENT, SENT_AT
                  FROM (SELECT m.MESSAGE_ID, m.USER_ID, m.SENDER, s.NAME AS SENDER_NAME, m.CONTENT, m.SENT_AT
                          FROM CHAT_MESSAGES m
                          LEFT JOIN USERS s ON s.USER_ID = m.SENDER_ID
                         WHERE m.USER_ID = :userId
                         ORDER BY m.SENT_AT DESC, m.MESSAGE_ID DESC
                         FETCH FIRST :limit ROWS ONLY)
                 ORDER BY SENT_AT, MESSAGE_ID
                """, new MapSqlParameterSource().addValue("userId", userId).addValue("limit", limit),
                (rs, i) -> new ChatMessage(
                        rs.getLong("USER_ID"),
                        rs.getString("SENDER"),
                        // 보낸 회원이 삭제됐으면 이름이 없으므로 기본 이름으로
                        rs.getString("SENDER_NAME") != null ? rs.getString("SENDER_NAME")
                                : (ChatMessage.ADMIN.equals(rs.getString("SENDER")) ? "상담원" : "고객"),
                        rs.getString("CONTENT"),
                        rs.getTimestamp("SENT_AT").toLocalDateTime()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ConversationSummary> findConversations(int limit) {
        // 대화방마다 가장 최근 메시지 1개(RN = 1) + 안 읽은 고객 메시지 수
        return jdbc.query("""
                SELECT u.USER_ID, u.LOGIN_ID, u.NAME, m.CONTENT, m.SENT_AT,
                       (SELECT COUNT(*) FROM CHAT_MESSAGES r
                         WHERE r.USER_ID = u.USER_ID AND r.SENDER = 'CUSTOMER' AND r.READ_YN = 'N') AS UNREAD
                  FROM (SELECT USER_ID, CONTENT, SENT_AT,
                               ROW_NUMBER() OVER (PARTITION BY USER_ID ORDER BY SENT_AT DESC, MESSAGE_ID DESC) AS RN
                          FROM CHAT_MESSAGES) m
                  JOIN USERS u ON u.USER_ID = m.USER_ID
                 WHERE m.RN = 1
                 ORDER BY m.SENT_AT DESC
                 FETCH FIRST :limit ROWS ONLY
                """, new MapSqlParameterSource("limit", limit),
                (rs, i) -> new ConversationSummary(
                        rs.getLong("USER_ID"),
                        rs.getString("LOGIN_ID"),
                        rs.getString("NAME"),
                        rs.getString("CONTENT"),
                        rs.getTimestamp("SENT_AT").toLocalDateTime(),
                        rs.getInt("UNREAD")));
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasMessages(long userId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM CHAT_MESSAGES WHERE USER_ID = :userId AND ROWNUM = 1",
                new MapSqlParameterSource("userId", userId), Integer.class);
        return count != null && count > 0;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Customer> findCustomer(long userId) {
        return jdbc.query("SELECT USER_ID, LOGIN_ID, NAME FROM USERS WHERE USER_ID = :userId",
                        new MapSqlParameterSource("userId", userId),
                        (rs, i) -> new Customer(rs.getLong("USER_ID"), rs.getString("LOGIN_ID"), rs.getString("NAME")))
                .stream().findFirst();
    }

    @Override
    public void markRead(long userId) {
        jdbc.update("""
                UPDATE CHAT_MESSAGES SET READ_YN = 'Y'
                 WHERE USER_ID = :userId AND SENDER = 'CUSTOMER' AND READ_YN = 'N'
                """, new MapSqlParameterSource("userId", userId));
    }
}
