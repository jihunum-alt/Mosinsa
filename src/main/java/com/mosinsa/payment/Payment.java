package com.mosinsa.payment;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * 결제 (PAYMENTS 테이블, 카드 전용, 토스페이먼츠)
 *   카드번호 전체/유효기간/CVC 는 저장하지 않음 (결제창은 토스 화면에서만 입력)
 *   토스가 돌려준 결제 키, 승인번호, 마스킹된 카드번호만 저장
 */
@Entity
@Table(name = "PAYMENTS")
public class Payment {

    public enum Status { READY, PAID, FAILED, PARTIAL_CANCELED, CANCELED }

    public static final String PROVIDER_TOSS = "TOSS";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "PAYMENT_ID")
    private Long id;

    @Column(name = "ORDER_ID", nullable = false)
    private Long orderId;

    @Column(name = "PAY_METHOD", nullable = false, length = 20)
    private String payMethod;

    @Column(name = "AMOUNT", nullable = false)
    private long amount;

    @Enumerated(EnumType.STRING)
    @Column(name = "STATUS", nullable = false, length = 20)
    private Status status;

    @Column(name = "PG_PROVIDER", nullable = false, length = 30)
    private String pgProvider;

    @Column(name = "PG_PAYMENT_KEY", length = 200, unique = true)
    private String pgPaymentKey;

    @Column(name = "CARD_COMPANY", length = 30)
    private String cardCompany;

    @Column(name = "CARD_NUMBER_MASKED", length = 30)
    private String cardNumberMasked;

    @Column(name = "INSTALLMENT_MONTHS", nullable = false)
    private int installmentMonths;

    @Column(name = "APPROVAL_NO", length = 30)
    private String approvalNo;

    @Column(name = "APPROVED_AT")
    private LocalDateTime approvedAt;

    @Column(name = "CANCELED_AMOUNT", nullable = false)
    private long canceledAmount;

    @Column(name = "CANCELED_AT")
    private LocalDateTime canceledAt;

    @Column(name = "CANCEL_REASON", length = 200)
    private String cancelReason;

    @Column(name = "FAIL_CODE", length = 50)
    private String failCode;

    @Column(name = "FAIL_MESSAGE", length = 500)
    private String failMessage;

    @Column(name = "RECEIPT_URL", length = 500)
    private String receiptUrl;

    @Column(name = "CREATED_AT", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "UPDATED_AT", nullable = false)
    private LocalDateTime updatedAt;

    protected Payment() {
    }

    /** 결제창을 열기 직전에 만듦 (READY) */
    public static Payment ready(Long orderId, long amount) {
        Payment p = new Payment();
        LocalDateTime now = LocalDateTime.now();
        p.orderId = orderId;
        p.payMethod = "CARD";
        p.amount = amount;
        p.status = Status.READY;
        p.pgProvider = PROVIDER_TOSS;
        p.createdAt = now;
        p.updatedAt = now;
        return p;
    }

    /** 승인 완료 (토스 승인 응답 값으로 채움) */
    public void markPaid(String paymentKey, String cardCompany, String cardNumberMasked, int installmentMonths,
                         String approvalNo, LocalDateTime approvedAt, String receiptUrl) {
        this.status = Status.PAID;
        this.pgPaymentKey = paymentKey;
        this.cardCompany = cut(cardCompany, 30);
        this.cardNumberMasked = cut(cardNumberMasked, 30);
        this.installmentMonths = Math.max(0, Math.min(36, installmentMonths));
        this.approvalNo = cut(approvalNo, 30);
        this.approvedAt = approvedAt;
        this.receiptUrl = cut(receiptUrl, 500);
        this.updatedAt = LocalDateTime.now();
    }

    /** 결제 실패 (결제창 실패, 금액 불일치, 승인 거절 등) */
    public void markFailed(String code, String message) {
        this.status = Status.FAILED;
        this.failCode = cut(code, 50);
        this.failMessage = cut(message, 500);
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 취소 기록: 토스가 알려 준 "취소 후 남은 금액"으로 맞춤 (남은 금액이 0 이면 전체 취소)
     *   직접 더하지 않는 이유: 같은 취소 응답이 두 번 와도(버튼 두 번 클릭 등) 결과가 같게
     */
    public void markCanceled(long balanceAfterCancel, String reason) {
        this.canceledAmount = amount - Math.max(0, Math.min(amount, balanceAfterCancel));
        this.status = canceledAmount >= amount ? Status.CANCELED : Status.PARTIAL_CANCELED;
        this.canceledAt = LocalDateTime.now();
        this.cancelReason = cut(reason, 200);
        this.updatedAt = this.canceledAt;
    }

    /** 아직 취소할 수 있는 금액 */
    public long balance() {
        return amount - canceledAmount;
    }

    public boolean isCancelable() {
        return (status == Status.PAID || status == Status.PARTIAL_CANCELED) && pgPaymentKey != null && balance() > 0;
    }

    private static String cut(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }

    public Long getId() { return id; }
    public Long getOrderId() { return orderId; }
    public long getAmount() { return amount; }
    public Status getStatus() { return status; }
    public String getPgPaymentKey() { return pgPaymentKey; }
    public String getCardCompany() { return cardCompany; }
    public String getCardNumberMasked() { return cardNumberMasked; }
    public int getInstallmentMonths() { return installmentMonths; }
    public String getApprovalNo() { return approvalNo; }
    public LocalDateTime getApprovedAt() { return approvedAt; }
    public long getCanceledAmount() { return canceledAmount; }
    public String getCancelReason() { return cancelReason; }
    public String getFailCode() { return failCode; }
    public String getFailMessage() { return failMessage; }
    public String getReceiptUrl() { return receiptUrl; }
}
