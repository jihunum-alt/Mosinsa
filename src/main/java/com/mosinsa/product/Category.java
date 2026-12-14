package com.mosinsa.product;

import java.util.Arrays;
import java.util.Optional;

/**
 * 상품 카테고리
 *   이름(SHORT_SLEEVE 등)이 PRODUCTS.CATEGORY 컬럼과 URL 의 category 값으로 그대로 쓰임
 *   메뉴 순서 = 선언 순서
 */
public enum Category {

    SHORT_SLEEVE("반팔", SizeType.TOP),
    LONG_SLEEVE("긴팔", SizeType.TOP),
    PANTS("바지", SizeType.BOTTOM),
    SWEATER("스웨터", SizeType.TOP),
    JACKET("자켓", SizeType.TOP),
    FIELD_JACKET("야상", SizeType.TOP),
    DRESS("원피스", SizeType.DRESS),
    JEANS("청바지", SizeType.BOTTOM);

    private final String label;
    private final SizeType sizeType;

    Category(String label, SizeType sizeType) {
        this.label = label;
        this.sizeType = sizeType;
    }

    public String getLabel() {
        return label;
    }

    /** 상세 페이지에서 어떤 사이즈표를 보여줄지 */
    public SizeType getSizeType() {
        return sizeType;
    }

    public enum SizeType { TOP, BOTTOM, DRESS }

    /** URL 값(대소문자 무시)으로 카테고리 찾기. 없는 값이면 empty */
    public static Optional<Category> from(String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        return Arrays.stream(values())
                .filter(c -> c.name().equalsIgnoreCase(code.trim()))
                .findFirst();
    }
}
