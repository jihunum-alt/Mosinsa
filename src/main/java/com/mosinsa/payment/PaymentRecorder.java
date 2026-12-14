package com.mosinsa.payment;

import com.mosinsa.order.OrderItem;
import com.mosinsa.order.ShopOrder;
import com.mosinsa.order.ShopOrderRepository;
import com.mosinsa.product.ProductRepository;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 결제 결과를 DB 에 기록 (짧은 트랜잭션들)
 *
 * PaymentService 와 나눈 이유:
 *   토스 API 호출(네트워크)을 DB 트랜잭션 안에서 하면 응답을 기다리는 동안 DB 를 붙잡고 있게 됨
 *   → 토스 호출은 PaymentService 에서, DB 기록은 여기서 짧게
 *   (같은 클래스 안에서 @Transactional 메서드를 부르면 트랜잭션이 안 걸려서 클래스를 나눔)
 */
@Component
public class PaymentRecorder {

    /** 재고 부족으로 승인 내용을 반영할 수 없음 (트랜잭션이 되돌려짐) */
    public static class OutOfStockException extends RuntimeException {
        OutOfStockException(String productName) {
            super(productName);
        }
    }

    public enum PaidResult { PAID_NOW, ALREADY_PAID }

    private final PaymentRepository paymentRepository;
    private final ShopOrderRepository orderRepository;
    private final ProductRepository productRepository;

    public PaymentRecorder(PaymentRepository paymentRepository, ShopOrderRepository orderRepository,
                           ProductRepository productRepository) {
        this.paymentRepository = paymentRepository;
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
    }

    /**
     * 승인 완료 기록: 재고 차감 + 결제 PAID + 주문 PAID (한 트랜잭션)
     *   결제 행을 잠그고(FOR UPDATE) 상태를 보므로, 같은 결제가 동시에 두 번 들어와도 재고는 한 번만 줄어듦
     * @throws OutOfStockException 재고가 모자람 → 아무것도 바뀌지 않음 (호출한 쪽에서 토스 결제를 취소)
     */
    @Transactional
    public PaidResult markPaid(Long orderId, Long paymentId, TossPayment toss) {
        Payment payment = paymentRepository.findByIdForUpdate(paymentId).orElseThrow();
        if (payment.getStatus() == Payment.Status.PAID) {
            return PaidResult.ALREADY_PAID;
        }
        if (payment.getStatus() != Payment.Status.READY) {
            throw new IllegalStateException("결제 대기 상태가 아닙니다: " + payment.getStatus());
        }
        ShopOrder order = orderRepository.findById(orderId).orElseThrow();
        for (OrderItem item : order.getItems()) {
            if (productRepository.decreaseStock(item.getProductId(), item.getQuantity()) == 0) {
                throw new OutOfStockException(item.getProductName());
            }
        }
        TossPayment.Card card = toss.card();
        payment.markPaid(toss.paymentKey(),
                card == null ? null : CardCompanies.name(card.issuerCode()),
                card == null ? null : card.number(),
                card == null ? 0 : card.installmentPlanMonths(),
                card == null ? null : card.approveNo(),
                toss.approvedAtKst(),
                toss.receipt() == null ? null : toss.receipt().url());
        order.markPaid();
        return PaidResult.PAID_NOW;
    }

    /** 결제 실패 기록 (결제 FAILED, 주문 CANCELED) */
    @Transactional
    public void markFailed(Long orderId, Long paymentId, String code, String message) {
        Payment payment = paymentRepository.findByIdForUpdate(paymentId).orElseThrow();
        if (payment.getStatus() != Payment.Status.READY) {
            return;   // 이미 처리된 결제는 건드리지 않음
        }
        payment.markFailed(code, message);
        orderRepository.findById(orderId).ifPresent(ShopOrder::markCanceled);
    }

    /**
     * 취소 기록 (balanceAfterCancel = 토스 취소 응답의 balanceAmount)
     *   남은 금액이 0 이 되면(전체 취소) 주문도 CANCELED, 재고도 되돌림 (한 번만)
     * @return 기록 후 결제 상태
     */
    @Transactional
    public Payment.Status markCanceled(Long paymentId, long balanceAfterCancel, String reason) {
        Payment payment = paymentRepository.findByIdForUpdate(paymentId).orElseThrow();
        payment.markCanceled(balanceAfterCancel, reason);
        if (payment.getStatus() == Payment.Status.CANCELED) {
            orderRepository.findById(payment.getOrderId()).ifPresent(order -> {
                if (order.getStatus() != ShopOrder.Status.CANCELED) {
                    order.markCanceled();
                    for (OrderItem item : order.getItems()) {
                        productRepository.increaseStock(item.getProductId(), item.getQuantity());
                    }
                }
            });
        }
        return payment.getStatus();
    }
}
