package com.mosinsa.order;

import java.util.regex.Pattern;

/**
 * 주문서에서 입력받는 배송 정보 (입력값 검사 포함)
 */
public record DeliveryInfo(String receiverName, String receiverPhone, String zipCode,
                           String address, String addressDetail, String deliveryMemo) {

    private static final Pattern PHONE = Pattern.compile("^0\\d{1,2}-?\\d{3,4}-?\\d{4}$");
    private static final Pattern ZIP = Pattern.compile("^\\d{5}$");

    /** 앞뒤 공백을 지우고, 빈 값은 null 로 */
    public static DeliveryInfo of(String receiverName, String receiverPhone, String zipCode,
                                  String address, String addressDetail, String deliveryMemo) {
        return new DeliveryInfo(clean(receiverName), clean(receiverPhone), clean(zipCode),
                clean(address), clean(addressDetail), clean(deliveryMemo));
    }

    /** 잘못된 값이 있으면 IllegalArgumentException (메시지는 화면에 그대로 보여줌) */
    public void validate() {
        require(receiverName != null && receiverName.length() <= 50, "받는 분 이름을 확인해 주세요. (50자 이내)");
        require(receiverPhone != null && PHONE.matcher(receiverPhone).matches(), "연락처를 확인해 주세요. (예: 010-1234-5678)");
        require(zipCode != null && ZIP.matcher(zipCode).matches(), "우편번호 5자리를 확인해 주세요.");
        require(address != null && address.length() <= 200, "주소를 입력해 주세요. (200자 이내)");
        require(addressDetail == null || addressDetail.length() <= 200, "상세 주소는 200자 이내로 입력해 주세요.");
        require(deliveryMemo == null || deliveryMemo.length() <= 200, "배송 요청사항은 200자 이내로 입력해 주세요.");
    }

    private static void require(boolean ok, String message) {
        if (!ok) {
            throw new IllegalArgumentException(message);
        }
    }

    private static String clean(String value) {
        if (value == null) {
            return null;
        }
        String s = value.strip();
        return s.isEmpty() ? null : s;
    }
}
