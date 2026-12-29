package com.mosinsa.order;

import com.mosinsa.payment.Payment;
import com.mosinsa.payment.PaymentRepository;
import com.mosinsa.product.Category;
import com.mosinsa.product.Product;
import com.mosinsa.product.ProductRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class OrderServiceTest {

    ProductRepository products = mock(ProductRepository.class);
    ShopOrderRepository orders = mock(ShopOrderRepository.class);
    PaymentRepository payments = mock(PaymentRepository.class);
    DeliveryPolicyService delivery = mock(DeliveryPolicyService.class);
    OrderService service = new OrderService(products, orders, payments, delivery);

    @org.junit.jupiter.api.BeforeEach
    void deliveryPolicy() {
        given(delivery.current()).willReturn(new DeliveryPolicy(3000, 50000, 6000));
    }

    static Product product(long id, long price, Long sale, int stock, Product.Status status, Category category) {
        Product p = new Product("오버핏 반팔", "DAILY NOTE", category, price, sale, stock, null, status);
        ReflectionTestUtils.setField(p, "id", id);
        return p;
    }

    static final DeliveryInfo DELIVERY = DeliveryInfo.of("김민준", "010-1111-0001", "04524", "서울 중구", "101호", null);

    @Test
    void amountUsesSalePriceAndDeliveryFeeRule() {
        given(products.findById(1L)).willReturn(Optional.of(product(1, 19900, 14900L, 10, Product.Status.ON_SALE, Category.SHORT_SLEEVE)));

        OrderService.Checkout two = service.checkout(1L, "M", 2);            // 29,800원 → 배송비 3,000
        assertThat(two.productAmount()).isEqualTo(29800);
        assertThat(two.deliveryFee()).isEqualTo(3000);
        assertThat(two.totalAmount()).isEqualTo(32800);

        OrderService.Checkout four = service.checkout(1L, "M", 4);           // 59,600원 → 무료배송
        assertThat(four.deliveryFee()).isZero();

        // 관리자가 배송비를 바꾸면 다음 주문부터 바로 적용
        given(delivery.current()).willReturn(new DeliveryPolicy(2500, 20000, 5000));
        assertThat(service.checkout(1L, "M", 1).deliveryFee()).isEqualTo(2500);
        assertThat(service.checkout(1L, "M", 2).deliveryFee()).isZero();
    }

    @Test
    void rejectsBadRequests() {
        given(products.findById(1L)).willReturn(Optional.of(product(1, 10000, null, 3, Product.Status.ON_SALE, Category.DRESS)));
        given(products.findById(2L)).willReturn(Optional.of(product(2, 10000, null, 0, Product.Status.ON_SALE, Category.PANTS)));
        given(products.findById(3L)).willReturn(Optional.of(product(3, 10000, null, 5, Product.Status.HIDDEN, Category.PANTS)));

        assertThatThrownBy(() -> service.checkout(1L, "XL", 1)).hasMessage("사이즈를 선택해 주세요.");   // 원피스는 XL 없음
        assertThatThrownBy(() -> service.checkout(1L, "M", 11)).hasMessageContaining("1~10개");
        assertThatThrownBy(() -> service.checkout(1L, "M", 4)).hasMessageContaining("재고가 부족");
        assertThatThrownBy(() -> service.checkout(2L, "M", 1)).hasMessage("품절된 상품입니다.");
        assertThatThrownBy(() -> service.checkout(3L, "M", 1)).hasMessage("상품을 찾을 수 없습니다.");
        assertThatThrownBy(() -> service.checkout(99L, "M", 1)).hasMessage("상품을 찾을 수 없습니다.");
    }

    @Test
    void createOrderSavesOrderAndReadyPaymentWithServerAmount() {
        given(products.findById(1L)).willReturn(Optional.of(product(1, 29000, null, 10, Product.Status.ON_SALE, Category.SHORT_SLEEVE)));

        ShopOrder order = service.createOrder(7L, 1L, "L", 1, DELIVERY);

        assertThat(order.getOrderNo()).matches("MS\\d{14}-[A-Z2-9]{6}");
        assertThat(order.getTotalAmount()).isEqualTo(32000);
        assertThat(order.getStatus()).isEqualTo(ShopOrder.Status.PENDING);
        assertThat(order.getItems()).singleElement()
                .satisfies(i -> assertThat(i.getOptionText()).isEqualTo("L"));
        ArgumentCaptor<Payment> saved = ArgumentCaptor.forClass(Payment.class);
        verify(payments).save(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo(Payment.Status.READY);
        assertThat(saved.getValue().getAmount()).isEqualTo(32000);
    }

    @Test
    void deliveryInfoValidation() {
        assertThatThrownBy(() -> DeliveryInfo.of("", "010-1111-0001", "04524", "서울", null, null).validate())
                .hasMessageContaining("받는 분");
        assertThatThrownBy(() -> DeliveryInfo.of("김민준", "123", "04524", "서울", null, null).validate())
                .hasMessageContaining("연락처");
        assertThatThrownBy(() -> DeliveryInfo.of("김민준", "01011110001", "4524", "서울", null, null).validate())
                .hasMessageContaining("우편번호");
        DeliveryInfo.of(" 김민준 ", "01011110001", "04524", "서울", " ", null).validate();   // 공백은 정리됨
    }
}
