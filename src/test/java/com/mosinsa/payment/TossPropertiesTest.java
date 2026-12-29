package com.mosinsa.payment;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TossPropertiesTest {

    static TossProperties keys(String client, String secret) {
        return new TossProperties(client, secret, "https://api.tosspayments.com");
    }

    @Test
    void apiKeysAreAccepted() {
        assertThat(keys("test_ck_abc", "test_sk_abc").isConfigured()).isTrue();
        assertThat(keys(" test_ck_abc ", "test_sk_abc").isConfigured()).isTrue();   // 앞뒤 공백은 정리
    }

    @Test
    void widgetKeysAreRejectedWithoutLeakingThem() {
        TossProperties widget = keys("test_gck_abc123", "test_gsk_secret123");
        assertThat(widget.isConfigured()).isFalse();
        assertThat(widget.problem()).contains("API 개별 연동 키").doesNotContain("abc123", "secret123");
    }

    @Test
    void emptySwappedOrMixedKeysAreRejected() {
        assertThat(keys("", "").problem()).contains("아직 없어요");
        assertThat(keys("test_sk_abc", "test_ck_abc").isConfigured()).isFalse();      // 두 키를 바꿔 넣음
        assertThat(keys("test_ck_abc", "live_sk_abc").problem()).contains("섞여");
    }
}
