package com.mosinsa.payment;

import com.mosinsa.order.DeliveryInfo;
import com.mosinsa.order.OrderItem;
import com.mosinsa.order.OrderOwner;
import com.mosinsa.order.ShopOrder;
import com.mosinsa.order.ShopOrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/** 승인/취소 규칙 (DB, 토스는 가짜) */
class PaymentServiceTest {

    ShopOrderRepository orders = mock(ShopOrderRepository.class);
    PaymentRepository payments = mock(PaymentRepository.class);
    PaymentRecorder recorder = mock(PaymentRecorder.class);
    TossPaymentsClient toss = mock(TossPaymentsClient.class);
    PaymentService service = new PaymentService(orders, payments, recorder, toss);

    ShopOrder order;
    Payment payment;

    static final TossPayment APPROVED = new TossPayment("pk_1", "MS1", "DONE", "카드", 32000, 32000,
            "2026-12-14T15:40:49+09:00", new TossPayment.Card("41", "4330****", 0, "0001"), null);

    @BeforeEach
    void setUp() {
        order = new ShopOrder("MS1", 1L, 29000, 3000,
                DeliveryInfo.of("김민준", "010-1111-0001", "04524", "서울", null, null));
        order.addItem(new OrderItem(5L, "반팔 티셔츠", "M", 29000, 1));
        ReflectionTestUtils.setField(order, "id", 100L);
        payment = Payment.ready(100L, 32000);
        ReflectionTestUtils.setField(payment, "id", 200L);
        given(orders.findByOrderNo("MS1")).willReturn(Optional.of(order));
        given(payments.findFirstByOrderIdOrderByIdDesc(100L)).willReturn(Optional.of(payment));
        given(payments.findById(200L)).willReturn(Optional.of(payment));
    }

    @Test
    void approveConfirmsWithServerAmountAndRecords() {
        given(toss.confirm("pk_1", "MS1", 32000)).willReturn(APPROVED);

        assertThat(service.approve(OrderOwner.member(1L), "pk_1", "MS1", 32000)).isEqualTo("MS1");
        verify(recorder).markPaid(100L, 200L, APPROVED);
    }

    @Test
    void tamperedAmountIsNeverSentToToss() {
        // 주소의 amount 를 1원으로 바꿔 보냄
        assertThatThrownBy(() -> service.approve(OrderOwner.member(1L), "pk_1", "MS1", 1))
                .isInstanceOf(PaymentService.PaymentFailedException.class)
                .hasMessageContaining("금액");
        verify(toss, never()).confirm(anyString(), anyString(), anyLong());
        verify(recorder).markFailed(eq(100L), eq(200L), eq("AMOUNT_MISMATCH"), anyString());
    }

    @Test
    void otherUsersOrderCannotBeApproved() {
        assertThatThrownBy(() -> service.approve(OrderOwner.member(2L), "pk_1", "MS1", 32000))
                .hasMessage("주문을 찾을 수 없습니다.");
        verify(toss, never()).confirm(anyString(), anyString(), anyLong());
    }

    @Test
    void guestOrderCanBePaidOnlyFromItsOwnSession() {
        ShopOrder guestOrder = new ShopOrder("MS2", null, 29000, 3000,
                DeliveryInfo.of("비회원", "010-1111-0001", "04524", "서울", null, null));
        ReflectionTestUtils.setField(guestOrder, "id", 100L);
        given(orders.findByOrderNo("MS2")).willReturn(Optional.of(guestOrder));
        given(toss.confirm("pk_2", "MS2", 32000)).willReturn(APPROVED);

        // 주문번호를 알아도 다른 비회원 / 회원은 결제할 수 없음
        assertThatThrownBy(() -> service.approve(OrderOwner.guest(Set.of("MS9")), "pk_2", "MS2", 32000))
                .hasMessage("주문을 찾을 수 없습니다.");
        assertThatThrownBy(() -> service.approve(OrderOwner.member(1L), "pk_2", "MS2", 32000))
                .hasMessage("주문을 찾을 수 없습니다.");
        verify(toss, never()).confirm(anyString(), anyString(), anyLong());

        assertThat(service.approve(OrderOwner.guest(Set.of("MS2")), "pk_2", "MS2", 32000)).isEqualTo("MS2");
        // 반대로 비회원이 회원 주문을 결제할 수도 없음
        assertThatThrownBy(() -> service.approve(OrderOwner.guest(Set.of("MS2")), "pk_1", "MS1", 32000))
                .hasMessage("주문을 찾을 수 없습니다.");
    }

    @Test
    void refreshAfterPaidDoesNotConfirmTwice() {
        payment.markPaid("pk_1", "신한", "4330****", 0, "0001", null, null);

        assertThat(service.approve(OrderOwner.member(1L), "pk_1", "MS1", 32000)).isEqualTo("MS1");
        verify(toss, never()).confirm(anyString(), anyString(), anyLong());
    }

    @Test
    void rejectedByCardCompanyIsRecordedAsFailed() {
        given(toss.confirm("pk_1", "MS1", 32000))
                .willThrow(new TossPaymentException(403, "REJECT_CARD_COMPANY", "한도 초과"));

        assertThatThrownBy(() -> service.approve(OrderOwner.member(1L), "pk_1", "MS1", 32000)).hasMessage("한도 초과");
        verify(recorder).markFailed(100L, 200L, "REJECT_CARD_COMPANY", "한도 초과");
    }

    @Test
    void outOfStockAfterApprovalCancelsAtToss() {
        given(toss.confirm("pk_1", "MS1", 32000)).willReturn(APPROVED);
        willThrow(new PaymentRecorder.OutOfStockException("반팔 티셔츠")).given(recorder).markPaid(100L, 200L, APPROVED);

        assertThatThrownBy(() -> service.approve(OrderOwner.member(1L), "pk_1", "MS1", 32000)).hasMessageContaining("재고가 부족");
        verify(toss).cancel(eq("pk_1"), isNull(), anyString(), eq("out-of-stock-MS1"));
        verify(recorder).markFailed(eq(100L), eq(200L), eq("OUT_OF_STOCK"), anyString());
    }

    // ===== 취소 =====

    private void paid() {
        payment.markPaid("pk_1", "신한", "4330****", 0, "0001", null, null);
    }

    static TossPayment canceledWithBalance(long balance) {
        return new TossPayment("pk_1", "MS1", balance == 0 ? "CANCELED" : "PARTIAL_CANCELED", "카드", 32000, balance,
                null, null, null);
    }

    @Test
    void fullCancelSendsNoAmount() {
        paid();
        given(toss.cancel("pk_1", null, "고객 변심", "cancel-200-req-0001")).willReturn(canceledWithBalance(0));
        given(recorder.markCanceled(200L, 0, "고객 변심")).willReturn(Payment.Status.CANCELED);

        assertThat(service.cancel(200L, null, "고객 변심", "req-0001")).isEqualTo(Payment.Status.CANCELED);
    }

    @Test
    void partialCancelRecordsBalanceFromToss() {
        paid();
        given(toss.cancel("pk_1", 5000L, "차액 환불", "cancel-200-req-0002")).willReturn(canceledWithBalance(27000));
        given(recorder.markCanceled(200L, 27000, "차액 환불")).willReturn(Payment.Status.PARTIAL_CANCELED);

        assertThat(service.cancel(200L, 5000L, "차액 환불", "req-0002")).isEqualTo(Payment.Status.PARTIAL_CANCELED);
    }

    @Test
    void sameScreenDoubleClickUsesSameIdempotencyKey() {
        paid();
        given(toss.cancel(any(), any(), any(), any())).willReturn(canceledWithBalance(27000));
        service.cancel(200L, 5000L, "차액", "req-same");
        service.cancel(200L, 5000L, "차액", "req-same");
        verify(toss, org.mockito.Mockito.times(2)).cancel("pk_1", 5000L, "차액", "cancel-200-req-same");
        // 두 번 모두 "남은 금액 27,000원"으로 기록 → 두 번 빠지지 않음
        verify(recorder, org.mockito.Mockito.times(2)).markCanceled(200L, 27000, "차액");
    }

    @Test
    void cancelValidations() {
        assertThatThrownBy(() -> service.cancel(200L, null, "사유", "r1234567"))        // 아직 결제 대기 상태
                .hasMessageContaining("취소할 수 있는 결제가 아닙니다");
        paid();
        assertThatThrownBy(() -> service.cancel(200L, 40000L, "사유", "r1234567"))      // 결제 금액보다 큼
                .hasMessageContaining("1원 ~ 32000원");
        assertThatThrownBy(() -> service.cancel(200L, 1000L, "  ", "r1234567"))         // 사유 없음
                .hasMessageContaining("취소 사유");
        verify(toss, never()).cancel(any(), any(), any(), any());
    }
}
