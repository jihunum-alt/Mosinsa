package com.mosinsa.payment;

/** 토스페이먼츠 API 가 실패를 돌려준 경우 (code/message 는 토스가 준 값) */
public class TossPaymentException extends RuntimeException {

    private final int httpStatus;
    private final String code;

    public TossPaymentException(int httpStatus, String code, String message) {
        super(message);
        this.httpStatus = httpStatus;
        this.code = code;
    }

    public int getHttpStatus() { return httpStatus; }
    public String getCode() { return code; }
}
