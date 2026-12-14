package com.mosinsa.guest;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

/** 비로그인 규칙: 30분, 10분마다 확인, 60초 안에 답 */
class GuestPolicyTest {

    static final Instant START = Instant.parse("2026-12-14T05:00:00Z");
    final MockHttpSession session = new MockHttpSession();

    /** 시작 후 minutes 분 seconds 초가 지난 시각의 규칙 */
    static GuestPolicy at(int minutes, int seconds) {
        return new GuestPolicy(Clock.fixed(START.plus(Duration.ofMinutes(minutes).plusSeconds(seconds)), ZoneOffset.UTC));
    }

    @Test
    void notGuestWithoutStart() {
        assertThat(at(0, 0).status(session).state()).isEqualTo(GuestPolicy.State.NONE);
        assertThat(at(0, 0).status(null).state()).isEqualTo(GuestPolicy.State.NONE);
    }

    @Test
    void firstTenMinutesAreFree() {
        at(0, 0).start(session);
        GuestPolicy.Status s = at(3, 0).status(session);
        assertThat(s.state()).isEqualTo(GuestPolicy.State.ACTIVE);
        assertThat(s.promptInSeconds()).isEqualTo(7 * 60);    // 10분까지 7분
        assertThat(s.endsInSeconds()).isEqualTo(27 * 60);     // 30분까지 27분
    }

    @Test
    void asksAtTenMinutesAndGivesSixtySeconds() {
        at(0, 0).start(session);
        GuestPolicy.Status s = at(10, 20).status(session);
        assertThat(s.state()).isEqualTo(GuestPolicy.State.ASKING);
        assertThat(s.answerInSeconds()).isEqualTo(40);
        assertThat(s.canUse()).isTrue();                      // 확인 중에도 화면은 볼 수 있음

        assertThat(at(11, 0).status(session).state()).isEqualTo(GuestPolicy.State.NO_ANSWER);   // 60초 지나면 끝
        assertThat(at(11, 0).status(session).canUse()).isFalse();
    }

    @Test
    void yesGivesTenMoreMinutesButNeverPastThirty() {
        at(0, 0).start(session);
        at(10, 5).confirm(session);                            // 10분 5초에 "예"
        assertThat(at(15, 0).status(session).state()).isEqualTo(GuestPolicy.State.ACTIVE);
        assertThat(at(20, 5).status(session).state()).isEqualTo(GuestPolicy.State.ASKING);   // 다음 확인 20분 5초

        at(20, 30).confirm(session);                           // 20분 30초에 "예"
        GuestPolicy.Status s = at(25, 0).status(session);
        assertThat(s.state()).isEqualTo(GuestPolicy.State.ACTIVE);
        assertThat(s.promptInSeconds()).isEqualTo(-1);         // 30분 전에 확인할 일 없음
        assertThat(at(30, 0).status(session).state()).isEqualTo(GuestPolicy.State.EXPIRED);   // 30분에 끝
    }

    @Test
    void cannotSkipQuestionByAnsweringEarly() {
        at(0, 0).start(session);
        at(5, 0).confirm(session);                             // 확인 창이 뜨기 전에 미리 "예" → 무시
        assertThat(at(10, 0).status(session).state()).isEqualTo(GuestPolicy.State.ASKING);
    }

    @Test
    void cannotExtendAfterNoAnswerOrExpiry() {
        at(0, 0).start(session);
        assertThat(at(12, 0).confirm(session).state()).isEqualTo(GuestPolicy.State.NO_ANSWER);
        assertThat(at(31, 0).confirm(session).state()).isEqualTo(GuestPolicy.State.EXPIRED);
    }

    @Test
    void clearRemovesGuest() {
        at(0, 0).start(session);
        GuestPolicy.clear(session);
        assertThat(GuestPolicy.isGuest(session)).isFalse();
    }
}
