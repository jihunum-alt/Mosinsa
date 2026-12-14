package com.mosinsa.chat;

import java.time.LocalDateTime;

/**
 * 상담 메시지 한 개
 * @param userId 어느 고객과의 대화인지 (고객 회원 번호)
 * @param sender CUSTOMER(고객) / ADMIN(상담원)
 * @param name   보낸 사람 이름
 */
public record ChatMessage(long userId, String sender, String name, String text, LocalDateTime sentAt) {

    public static final String CUSTOMER = "CUSTOMER";
    public static final String ADMIN = "ADMIN";
}
