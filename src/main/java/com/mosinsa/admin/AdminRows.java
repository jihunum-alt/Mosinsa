package com.mosinsa.admin;

import java.time.LocalDateTime;

/**
 * 관리자 화면 조회 결과 (여러 테이블을 JOIN 한 결과라 엔티티 대신 record 로 받음)
 *   record : 값만 담는 읽기 전용 클래스. 필드 이름이 곧 getter 이름 (예: row.orderNo())
 */
public final class AdminRows {

    private AdminRows() {
    }

    /** 결제 목록 한 줄 (PAYMENTS + ORDERS + USERS) */
    public record PaymentRow(long paymentId, String orderNo, String loginId, String userName,
                             long amount, String status, String cardCompany, String cardNumberMasked,
                             int installmentMonths, String approvalNo, LocalDateTime approvedAt,
                             long canceledAmount, String failMessage, LocalDateTime createdAt) {

        public String statusLabel() {
            return AdminLabels.paymentStatus(status);
        }

        /** 실제로 받은 금액 (결제 금액 - 취소 금액, 완료/부분취소일 때만) */
        public long netAmount() {
            return "PAID".equals(status) || "PARTIAL_CANCELED".equals(status) ? amount - canceledAmount : 0;
        }
    }

    /** 결제 상단 요약 */
    public record PaymentSummary(long paidCount, long netAmount, long canceledCount, long failedCount) {
    }

    /** 로그인 이력 한 줄 (LOGIN_HISTORY + USERS) */
    public record LoginHistoryRow(long historyId, String loginId, String userName, boolean success,
                                  String failReason, String ipAddress, String userAgent, LocalDateTime loginAt) {

        public String failReasonLabel() {
            return AdminLabels.loginFailReason(failReason);
        }
    }

    /** 로그인 상단 요약 */
    public record LoginSummary(long todaySuccess, long todayFail, long lockedUsers) {
    }

    /** 잠긴 계정 (잠금 해제 버튼용) */
    public record LockedUserRow(long userId, String loginId, String name, int failCount, LocalDateTime updatedAt) {
    }

    /** 문의 목록 한 줄 (INQUIRIES + USERS + PRODUCTS + ORDERS) */
    public record InquiryRow(long inquiryId, String type, String title, String loginId, String userName,
                             String productName, String orderNo, String status,
                             LocalDateTime createdAt, LocalDateTime answeredAt) {

        public String typeLabel() {
            return AdminLabels.inquiryType(type);
        }

        public String statusLabel() {
            return AdminLabels.inquiryStatus(status);
        }

        public boolean isWaiting() {
            return "WAITING".equals(status);
        }
    }

    /** 문의 상세 */
    public record InquiryDetail(long inquiryId, String type, String title, String content,
                                String loginId, String userName, String email,
                                Long productId, String productName, String orderNo,
                                String status, String answer, String answeredByName,
                                LocalDateTime createdAt, LocalDateTime answeredAt) {

        public String typeLabel() {
            return AdminLabels.inquiryType(type);
        }

        public String statusLabel() {
            return AdminLabels.inquiryStatus(status);
        }

        public boolean isWaiting() {
            return "WAITING".equals(status);
        }
    }

    /** 문의 상단 요약 */
    public record InquirySummary(long waiting, long answered) {
    }
}
