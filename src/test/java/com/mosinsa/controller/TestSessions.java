package com.mosinsa.controller;

import com.mosinsa.guest.GuestPolicy;
import org.springframework.mock.web.MockHttpSession;

import java.time.Duration;

/**
 * 테스트용 세션 만들기
 *   쇼핑 화면은 로그인 또는 비로그인 세션이 있어야 열리므로(SiteAccessInterceptor) 화면 테스트에서 사용
 */
public final class TestSessions {

    private TestSessions() {
    }

    /** 방금 비로그인을 시작한 세션 */
    public static MockHttpSession guest() {
        return guestStartedAgo(Duration.ZERO, Duration.ZERO);
    }

    /**
     * 비로그인 세션 (시작한 지 startedAgo, 마지막으로 "예"를 누른 지 confirmedAgo 지남)
     *   예) guestStartedAgo(31분, 0분) → 30분 지남
     *       guestStartedAgo(12분, 12분) → 10분 확인 창에 2분째 답 없음
     */
    public static MockHttpSession guestStartedAgo(Duration startedAgo, Duration confirmedAgo) {
        long now = System.currentTimeMillis();
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(GuestPolicy.ATTR_STARTED_AT, now - startedAgo.toMillis());
        session.setAttribute(GuestPolicy.ATTR_CONFIRMED_AT, now - confirmedAgo.toMillis());
        return session;
    }
}
