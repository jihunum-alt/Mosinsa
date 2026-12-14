package com.mosinsa.chat;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** 테스트용: DB 대신 메모리에 상담 메시지를 저장 (JdbcChatMessageStore 와 같은 규칙) */
class InMemoryChatMessageStore implements ChatMessageStore {

    private record Row(ChatMessage message, long senderId, boolean read) {
    }

    private final List<Row> rows = new ArrayList<>();
    private final Map<Long, Customer> customers = new HashMap<>();

    InMemoryChatMessageStore(ChatUser... users) {
        for (ChatUser u : users) {
            customers.put(u.userId(), new Customer(u.userId(), u.loginId(), u.name()));
        }
    }

    int size() {
        return rows.size();
    }

    @Override
    public synchronized void save(ChatMessage message, long senderId) {
        rows.add(new Row(message, senderId, ChatMessage.ADMIN.equals(message.sender())));
    }

    @Override
    public synchronized List<ChatMessage> findRecent(long userId, int limit) {
        List<ChatMessage> all = rows.stream().filter(r -> r.message.userId() == userId).map(Row::message).toList();
        return all.subList(Math.max(0, all.size() - limit), all.size());
    }

    @Override
    public synchronized List<ConversationSummary> findConversations(int limit) {
        Map<Long, ConversationSummary> last = new HashMap<>();
        for (Row r : rows) {
            long id = r.message.userId();
            Customer c = customers.get(id);
            int unread = (int) rows.stream().filter(x -> x.message.userId() == id
                    && ChatMessage.CUSTOMER.equals(x.message.sender()) && !x.read).count();
            last.put(id, new ConversationSummary(id, c.loginId(), c.name(), r.message.text(), r.message.sentAt(), unread));
        }
        return last.values().stream()
                .sorted(Comparator.comparing(ConversationSummary::lastAt, Comparator.<LocalDateTime>reverseOrder()))
                .limit(limit).toList();
    }

    @Override
    public synchronized boolean hasMessages(long userId) {
        return rows.stream().anyMatch(r -> r.message.userId() == userId);
    }

    @Override
    public synchronized Optional<Customer> findCustomer(long userId) {
        return Optional.ofNullable(customers.get(userId));
    }

    @Override
    public synchronized void markRead(long userId) {
        rows.replaceAll(r -> r.message.userId() == userId && ChatMessage.CUSTOMER.equals(r.message.sender())
                ? new Row(r.message, r.senderId, true) : r);
    }
}
