package com.mosinsa.order;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** 배송비 설정 (DELIVERY_POLICY 테이블, 항상 한 줄) */
@Entity
@Table(name = "DELIVERY_POLICY")
public class DeliveryPolicy {

    public static final long ONLY_ID = 1L;
    public static final long MAX_AMOUNT = 10_000_000;

    @Id
    @Column(name = "POLICY_ID")
    private Long id;

    @Column(name = "FEE", nullable = false)
    private long fee;

    @Column(name = "FREE_OVER", nullable = false)
    private long freeOver;

    @Column(name = "RETURN_FEE", nullable = false)
    private long returnFee;

    @Column(name = "UPDATED_AT", nullable = false)
    private LocalDateTime updatedAt;

    protected DeliveryPolicy() {
    }

    public DeliveryPolicy(long fee, long freeOver, long returnFee) {
        this.id = ONLY_ID;
        change(fee, freeOver, returnFee);
    }

    public void change(long fee, long freeOver, long returnFee) {
        for (long amount : new long[]{fee, freeOver, returnFee}) {
            if (amount < 0 || amount > MAX_AMOUNT) {
                throw new IllegalArgumentException("배송비 금액은 0 ~ " + MAX_AMOUNT + "원 사이로 입력하세요.");
            }
        }
        this.fee = fee;
        this.freeOver = freeOver;
        this.returnFee = returnFee;
        this.updatedAt = LocalDateTime.now();
    }

    /** 상품 금액에 맞는 배송비 */
    public long feeFor(long productAmount) {
        return productAmount >= freeOver ? 0 : fee;
    }

    public long getFee() { return fee; }
    public long getFreeOver() { return freeOver; }
    public long getReturnFee() { return returnFee; }

    /** 화면 문구 (예: "배송비 3,000원 · 50,000원 이상 무료배송") */
    public String getLabel() {
        return fee == 0 || freeOver == 0 ? "무료배송"
                : String.format("배송비 %,d원 · %,d원 이상 무료배송", fee, freeOver);
    }
}
