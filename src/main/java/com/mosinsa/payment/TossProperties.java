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

    /** 결제할 수 있는 키가 들어 있는지 */
    public boolean isConfigured() {
        return problem() == null;
    }

    /**
     * 키 설정 문제 (없으면 null). 키 값은 문구에 넣지 않음
     *   토스 키는 종류가 두 가지인데, 결제창(payment)은 "API 개별 연동 키"(ck/sk)만 지원함
     *   "주문서형, 결제창형 연동 키"(gck/gsk)를 넣으면 토스 SDK 가 NOT_SUPPORTED_WIDGET_KEY 로 거절
     */
    public String problem() {
        if (clientKey.isEmpty() || secretKey.isEmpty()) {
            return "결제 설정(토스페이먼츠 키)이 아직 없어요. 프로젝트 루트의 .env 를 확인해 주세요.";
        }
        if (!clientKey.matches("(test|live)_ck_.+") || !secretKey.matches("(test|live)_sk_.+")) {
            return "토스페이먼츠 키 종류가 맞지 않아요. test_ck_ / test_sk_ 로 시작하는 'API 개별 연동 키'를 넣어 주세요.";
        }
        if (clientKey.startsWith("test_") != secretKey.startsWith("test_")) {
            return "토스페이먼츠 테스트 키와 라이브 키가 섞여 있어요.";
        }
        return null;
    }

    /** 테스트 키(test_)로 돌고 있는지 - 화면에 "테스트 결제" 표시용 */
    public boolean isTestMode() {
        return clientKey.startsWith("test_");
    }

    public String clientKey() { return clientKey; }
    String secretKey() { return secretKey; }
    public String apiUrl() { return apiUrl; }
}
