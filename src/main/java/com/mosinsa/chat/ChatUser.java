package com.mosinsa.chat;

/**
 * 웹소켓에 연결한 사람 (연결할 때 서버가 로그인 세션 + DB 로 확인해서 만듦)
 *   브라우저가 보낸 값으로 만들지 않으므로 다른 사람인 척할 수 없음
 */
public record ChatUser(long userId, String loginId, String name, boolean admin) {

    /** 웹소켓 세션 속성에 저장할 때 쓰는 키 */
    public static final String ATTRIBUTE = "chatUser";
}
