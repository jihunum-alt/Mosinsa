package com.mosinsa.payment;

import com.mosinsa.order.OrderOwner;
import com.mosinsa.order.ShopOrder;
import com.mosinsa.order.ShopOrderRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 결제 승인 / 실패 / 취소 (토스페이먼츠)
 *
 * 승인 순서 (결제창 → successUrl 로 돌아온 뒤)
 *   1. 내 주문인지, 결제 대기 중인지 확인
 *   2. 돌아온 amount 가 DB 주문 금액과 같은지 확인  ← 금액 조작 방지 (다르면 승인하지 않음)
 *   3. 토스 승인 API 호출 (시크릿 키, 서버에서만)
 *   4. DB 기록: 재고 차감 + 결제 PAID + 주문 PAID
 *      재고가 그새 떨어졌으면 → 토스 결제를 바로 취소하고 실패 처리
 */
@Service
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);
    private static final Logger securityLog = LoggerFactory.getLogger("SECURITY");

    /** 화면에 보여 줄 실패 (메시지는 사용자용) */
    public static class PaymentFailedException extends RuntimeException {
        private final String orderNo;

        public PaymentFailedException(String orderNo, String message) {
            super(message);
            this.orderNo = orderNo;
        }

        public String getOrderNo() {
            return orderNo;
        }
    }

    private final ShopOrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentRecorder recorder;
    private final TossPaymentsClient toss;

    public PaymentService(ShopOrderRepository orderRepository, PaymentRepository paymentRepository,
                          PaymentRecorder recorder, TossPaymentsClient toss) {
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
        this.recorder = recorder;
        this.toss = toss;
    }

    /**
     * 결제 승인
     * @return 주문번호 (완료 화면으로 이동할 때 사용)
     * @throws PaymentFailedException 승인하지 못함
     */
    public String approve(OrderOwner owner, String paymentKey, String orderNo, long amount) {
        ShopOrder order = orderRepository.findByOrderNo(orderNo)
                .filter(owner::owns)
                .orElseThrow(() -> new PaymentFailedException(orderNo, "주문을 찾을 수 없습니다."));
        Payment payment = paymentRepository.findFirstByOrderIdOrderByIdDesc(order.getId())
                .orElseThrow(() -> new PaymentFailedException(orderNo, "결제 정보를 찾을 수 없습니다."));

        // 새로고침 등으로 같은 승인 주소가 다시 열린 경우 → 이미 끝난 결제로 안내
        if (payment.getStatus() == Payment.Status.PAID && paymentKey != null
                && paymentKey.equals(payment.getPgPaymentKey())) {
            return orderNo;
        }
        if (order.getStatus() != ShopOrder.Status.PENDING || payment.getStatus() != Payment.Status.READY) {
            throw new PaymentFailedException(orderNo, "이미 처리된 주문입니다.");
        }
        if (paymentKey == null || paymentKey.isBlank()) {
            throw new PaymentFailedException(orderNo, "결제 정보가 올바르지 않습니다.");
        }

        // 금액 확인: 브라우저 주소의 amount 는 조작할 수 있으므로 DB 금액과 반드시 비교
        if (amount != order.getTotalAmount()) {
            securityLog.warn("[결제 금액 불일치] 주문 {} | 주문 금액 {} | 요청 금액 {} | userId={}",
                    orderNo, order.getTotalAmount(), amount, order.getUserId());
            recorder.markFailed(order.getId(), payment.getId(), "AMOUNT_MISMATCH", "결제 금액이 주문 금액과 다릅니다.");
            throw new PaymentFailedException(orderNo, "결제 금액이 주문 금액과 달라 결제를 진행하지 않았습니다.");
        }

        TossPayment approved;
        try {
            approved = toss.confirm(paymentKey, orderNo, order.getTotalAmount());
        } catch (TossPaymentException e) {
            if (e.getHttpStatus() != 0) {   // 네트워크 오류가 아니면(토스가 거절) 실패로 기록
                recorder.markFailed(order.getId(), payment.getId(), e.getCode(), e.getMessage());
            }
            throw new PaymentFailedException(orderNo, e.getMessage());
        }

        try {
            recorder.markPaid(order.getId(), payment.getId(), approved);
        } catch (PaymentRecorder.OutOfStockException e) {
            // 결제는 승인됐는데 그 사이 재고가 떨어짐 → 고객 돈을 바로 돌려줌
            log.warn("재고 부족으로 승인 직후 자동 취소 | 주문 {} | 상품 {}", orderNo, e.getMessage());
            try {
                toss.cancel(approved.paymentKey(), null, "재고 부족으로 자동 취소", "out-of-stock-" + orderNo);
                recorder.markFailed(order.getId(), payment.getId(), "OUT_OF_STOCK", "재고 부족으로 자동 취소됨");
            } catch (TossPaymentException cancelError) {
                log.error("[확인 필요] 재고 부족 자동 취소 실패 | 주문 {} | paymentKey {} | {}",
                        orderNo, approved.paymentKey(), cancelError.getMessage());
                recorder.markFailed(order.getId(), payment.getId(), "OUT_OF_STOCK_CANCEL_FAILED",
                        "재고 부족, 자동 취소 실패 (관리자 확인 필요) paymentKey=" + approved.paymentKey());
            }
            throw new PaymentFailedException(orderNo, "'" + e.getMessage() + "' 재고가 부족해 결제를 자동으로 취소했습니다.");
        }
        log.info("결제 승인 | 주문 {} | {}원", orderNo, order.getTotalAmount());
        return orderNo;
    }

    /** 결제창에서 실패/취소하고 돌아온 경우 (failUrl) */
    public void fail(OrderOwner owner, String orderNo, String code, String message) {
        orderRepository.findByOrderNo(orderNo)
                .filter(owner::owns)
                .ifPresent(order -> paymentRepository.findFirstByOrderIdOrderByIdDesc(order.getId())
                        .ifPresent(p -> recorder.markFailed(order.getId(), p.getId(), code, message)));
    }

    /**
     * 결제 취소 (관리자)
     * @param cancelAmount 취소 금액 (null 이면 남은 금액 전부)
     * @param requestId    취소 화면을 열 때 만든 값. 같은 화면에서 버튼을 두 번 눌러도 같은 값이라
     *                     토스 멱등키가 같아져 한 번만 취소됨
     * @return 취소 후 상태
     * @throws IllegalArgumentException 취소할 수 없음 (메시지는 화면에 보여줌)
     */
    public Payment.Status cancel(Long paymentId, Long cancelAmount, String reason, String requestId) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new IllegalArgumentException("결제를 찾을 수 없습니다."));
        if (!payment.isCancelable()) {
            throw new IllegalArgumentException("취소할 수 있는 결제가 아닙니다. (상태: " + payment.getStatus() + ")");
        }
        String why = reason == null ? "" : reason.strip();
        if (why.isEmpty() || why.length() > 200) {
            throw new IllegalArgumentException("취소 사유를 입력해 주세요. (200자 이내)");
        }
        long amount = cancelAmount == null ? payment.balance() : cancelAmount;
        if (amount <= 0 || amount > payment.balance()) {
            throw new IllegalArgumentException("취소 금액은 1원 ~ " + payment.balance() + "원 사이로 입력해 주세요.");
        }
        String request = requestId != null && requestId.matches("[A-Za-z0-9-]{8,64}")
                ? requestId : java.util.UUID.randomUUID().toString();
        String idempotencyKey = "cancel-" + paymentId + "-" + request;

        // 처음부터 전부 취소하면 금액을 보내지 않음(전액 취소), 그 외에는 금액 지정(부분 취소)
        Long sendAmount = amount == payment.balance() && payment.getCanceledAmount() == 0 ? null : amount;
        TossPayment canceled;
        try {
            canceled = toss.cancel(payment.getPgPaymentKey(), sendAmount, why, idempotencyKey);
        } catch (TossPaymentException e) {
            throw new IllegalArgumentException("토스페이먼츠 취소 실패: " + e.getMessage());
        }
        Payment.Status status = recorder.markCanceled(paymentId, canceled.balanceAmount(), why);
        log.info("결제 취소 | paymentId={} | {}원 | 결과 {}", paymentId, amount, status);
        return status;
    }
}
