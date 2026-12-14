package com.mosinsa.user;

/**
 * 로그인 실패 사유 (LOGIN_HISTORY.FAIL_REASON 에 이름 그대로 저장)
 */
public enum LoginFailReason {

    // 아이디가 없는 경우와 비밀번호가 틀린 경우는 같은 메시지를 보여줌
    // (어떤 아이디가 가입돼 있는지 외부에서 알아내지 못하게)
    NO_USER("아이디 또는 비밀번호가 올바르지 않습니다."),
    BAD_PASSWORD("아이디 또는 비밀번호가 올바르지 않습니다."),
    LOCKED("로그인 실패가 " + User.MAX_FAIL_COUNT + "회 누적되어 계정이 잠겼습니다. 관리자에게 문의하세요."),
    WITHDRAWN("탈퇴한 계정입니다.");

    private final String message;

    LoginFailReason(String message) {
        this.message = message;
    }

    public String getMessage() {
        return message;
    }
}
