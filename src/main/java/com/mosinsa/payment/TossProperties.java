package com.mosinsa.payment;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 토스페이먼츠 설정 (application.yml 의 mosinsa.toss.*, 값은 프로젝트 루트 .env)
 *   clientKey : 화면(결제창)에서 쓰는 키 (test_ck_... 공개돼도 되는 키)
 *   secretKey : 서버에서 승인/취소할 때 쓰는 키 (test_sk_... 절대 화면이나 git 에 노출 금지)
 */
@Component
public class TossProperties {

    private final String clientKey;
    private final String secretKey;
    private final String apiUrl;

    public TossProperties(@Value("${mosinsa.toss.client-key:}") String clientKey,
                          @Value("${mosinsa.toss.secret-key:}") String secretKey,
                          @Value("${mosinsa.toss.api-url:https://api.tosspayments.com}") String apiUrl) {
        this.clientKey = clientKey.trim();
        this.secretKey = secretKey.trim();
        this.apiUrl = apiUrl.trim();
    }

    /** 두 키가 모두 있어야 결제 가능 */
    public boolean isConfigured() {
        return !clientKey.isEmpty() && !secretKey.isEmpty();
    }

    /** 테스트 키(test_)로 돌고 있는지 - 화면에 "테스트 결제" 표시용 */
    public boolean isTestMode() {
        return clientKey.startsWith("test_");
    }

    public String clientKey() { return clientKey; }
    String secretKey() { return secretKey; }
    public String apiUrl() { return apiUrl; }
}
