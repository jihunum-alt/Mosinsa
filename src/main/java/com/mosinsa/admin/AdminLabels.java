package com.mosinsa.admin;

/**
 * 관리자 화면에 보여줄 한글 이름
 *   DB 에는 영어 코드(PAID, WAITING 등)로 저장되고, 화면에는 이 한글 이름으로 보여줌
 */
public final class AdminLabels {

    private AdminLabels() {
    }

    /** PAYMENTS.STATUS */
    public static String paymentStatus(String code) {
        if (code == null) return "-";
        return switch (code) {
            case "READY" -> "결제 대기";
            case "PAID" -> "결제 완료";
            case "FAILED" -> "결제 실패";
            case "PARTIAL_CANCELED" -> "부분 취소";
            case "CANCELED" -> "전체 취소";
            default -> code;
        };
    }

    /** LOGIN_HISTORY.FAIL_REASON (LoginFailReason 이름) */
    public static String loginFailReason(String code) {
        if (code == null) return "-";
        return switch (code) {
            case "NO_USER" -> "없는 아이디";
            case "BAD_PASSWORD" -> "비밀번호 틀림";
            case "LOCKED" -> "잠긴 계정";
            case "WITHDRAWN" -> "탈퇴 계정";
            default -> code;
        };
    }

    /** INQUIRIES.INQUIRY_TYPE */
    public static String inquiryType(String code) {
        if (code == null) return "-";
        return switch (code) {
            case "PRODUCT" -> "상품";
            case "DELIVERY" -> "배송";
            case "PAYMENT" -> "결제";
            case "RETURN" -> "취소/반품";
            case "ETC" -> "기타";
            default -> code;
        };
    }

    /** INQUIRIES.STATUS */
    public static String inquiryStatus(String code) {
        if (code == null) return "-";
        return switch (code) {
            case "WAITING" -> "답변 대기";
            case "ANSWERED" -> "답변 완료";
            default -> code;
        };
    }
}
