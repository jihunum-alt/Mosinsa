package com.mosinsa.order;

import java.util.Set;

/**
 * 주문을 보거나 결제하려는 사람
 *   회원 주문   : 회원 번호가 같아야 내 주문
 *   비회원 주문 : 이 브라우저(세션)에서 만든 주문번호여야 내 주문
 *                → 주문번호를 알아내도 다른 사람은 이름·연락처·주소를 볼 수 없음
 */
public record OrderOwner(Long userId, Set<String> guestOrderNos) {

    public static OrderOwner member(Long userId) {
        return new OrderOwner(userId, Set.of());
    }

    public static OrderOwner guest(Set<String> orderNos) {
        return new OrderOwner(null, orderNos);
    }

    public boolean owns(ShopOrder order) {
        return order.getUserId() != null
                ? order.getUserId().equals(userId)
                : guestOrderNos.contains(order.getOrderNo());
    }

    /** 회원도 아니고 비회원으로 주문한 적도 없음 (세션이 끝난 경우 등) */
    public boolean isNobody() {
        return userId == null && guestOrderNos.isEmpty();
    }
}
