package com.mosinsa.order;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 배송비 설정을 DB 에서 읽고 바꿈 (매번 DB 에서 읽으므로 바꾸면 바로 적용됨) */
@Service
public class DeliveryPolicyService {

    private static final Logger log = LoggerFactory.getLogger(DeliveryPolicyService.class);

    private final DeliveryPolicyRepository repository;

    public DeliveryPolicyService(DeliveryPolicyRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public DeliveryPolicy current() {
        return repository.findById(DeliveryPolicy.ONLY_ID).orElseThrow(() ->
                new IllegalStateException("배송비 설정이 없습니다. db/create_delivery_policy.sql 을 실행하세요."));
    }

    /** @throws IllegalArgumentException 금액이 범위를 벗어남 (메시지는 화면에 보여줌) */
    @Transactional
    public void update(long fee, long freeOver, long returnFee) {
        current().change(fee, freeOver, returnFee);
        log.info("배송비 수정: 배송비 {} | 무료 기준 {} | 반품 {}", fee, freeOver, returnFee);
    }
}
