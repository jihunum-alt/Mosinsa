package com.mosinsa.controller;

import com.mosinsa.address.AddressService;
import com.mosinsa.address.UserAddress;
import com.mosinsa.guest.GuestPolicy;
import com.mosinsa.order.DeliveryInfo;
import com.mosinsa.order.OrderItem;
import com.mosinsa.order.OrderOwner;
import com.mosinsa.order.OrderService;
import com.mosinsa.order.ShopOrder;
import com.mosinsa.payment.PaymentRepository;
import com.mosinsa.payment.PaymentService;
import com.mosinsa.payment.TossProperties;
import com.mosinsa.product.Category;
import com.mosinsa.product.Product;
import com.mosinsa.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({OrderCon.class, PaymentCon.class})
@Import({GlobalModelAdvice.class, TossProperties.class})
@TestPropertySource(properties = {"mosinsa.toss.client-key=test_ck_dummy", "mosinsa.toss.secret-key=test_sk_dummy"})
class OrderAndPaymentConTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean OrderService orderService;
    @MockitoBean PaymentService paymentService;
    @MockitoBean PaymentRepository paymentRepository;
    @MockitoBean UserRepository userRepository;
    @MockitoBean AddressService addressService;

    static MockHttpSession member() {
        MockHttpSession s = new MockHttpSession();
        s.setAttribute(LoginCon.SESSION_USER_ID, 1L);
        s.setAttribute(LoginCon.SESSION_LOGIN_ID, "user01");
        s.setAttribute(LoginCon.SESSION_USER_NAME, "김민준");
        return s;
    }

    private static ShopOrder order(String orderNo, Long userId) {
        ShopOrder order = new ShopOrder(orderNo, userId, 29000, 3000,
                DeliveryInfo.of("이손님", "010-2222-0002", "04524", "서울", null, null));
        order.addItem(new OrderItem(1L, "오버핏 반팔", "M", 29000, 1));
        return order;
    }

    @Test
    void guestCanOrderAndOnlyThatSessionSeesIt() throws Exception {
        ShopOrder order = order("MSG1", null);
        given(orderService.createOrder(isNull(), eq(1L), eq("M"), anyInt(), any())).willReturn(order);
        OrderOwner thisGuest = OrderOwner.guest(Set.of("MSG1"));
        given(orderService.findMyOrder(thisGuest, "MSG1")).willReturn(Optional.of(order));
        given(paymentService.approve(thisGuest, "pk_1", "MSG1", 32000)).willReturn("MSG1");
        MockHttpSession guest = TestSessions.guestStartedAgo(Duration.ofMinutes(9), Duration.ofMinutes(9));

        mockMvc.perform(post("/order/create.do").session(guest).param("productId", "1").param("size", "M").param("qty", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerName").value("이손님"));
        // 주문하면 확인 창은 다시 10분 뒤로 (30분 제한은 그대로)
        assertThat(GuestPolicy.SYSTEM.status(guest).promptInSeconds()).isGreaterThan(590);
        assertThat(GuestPolicy.SYSTEM.status(guest).endsInSeconds()).isLessThanOrEqualTo(21 * 60);

        // 결제하는 사이 30분이 지나도 결제는 끝낼 수 있음
        guest.setAttribute(GuestPolicy.ATTR_STARTED_AT, System.currentTimeMillis() - Duration.ofMinutes(31).toMillis());
        mockMvc.perform(get("/payment/success.do").session(guest)
                        .param("paymentKey", "pk_1").param("orderId", "MSG1").param("amount", "32000"))
                .andExpect(redirectedUrl("/order/complete.do?orderNo=MSG1"));
        mockMvc.perform(get("/order/complete.do").session(guest).param("orderNo", "MSG1"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("주문번호를 꼭 적어 두세요")));
        // 그래도 쇼핑 화면은 끝남
        mockMvc.perform(get("/order/checkout.do").session(guest))
                .andExpect(redirectedUrl("/login.do?guest=expired"));
    }

    @Test
    void othersCannotOpenOrderPages() throws Exception {
        mockMvc.perform(get("/order/complete.do").param("orderNo", "MSG1").session(TestSessions.guest()))
                .andExpect(redirectedUrl("/login.do?guest=payment"));
        mockMvc.perform(get("/payment/success.do").param("orderId", "MSG1").param("paymentKey", "pk").param("amount", "1"))
                .andExpect(redirectedUrl("/login.do?guest=payment"));
        mockMvc.perform(get("/payment/fail.do").param("message", "아무 말"))
                .andExpect(redirectedUrl("/login.do?guest=payment"));
        mockMvc.perform(get("/order/complete.do").param("orderNo", "MSG1").session(member()))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/order/create.do").param("productId", "1").param("size", "M").param("qty", "1"))
                .andExpect(redirectedUrl("/login.do"));                   // 비회원 시작도 안 한 사람
    }

    @Test
    void checkoutListsSavedAddressesForMembersOnly() throws Exception {
        Product p = new Product("오버핏 반팔", "DAILY NOTE", Category.SHORT_SLEEVE, 29000, null, 10, null, Product.Status.ON_SALE);
        ReflectionTestUtils.setField(p, "id", 1L);
        given(orderService.checkout(1L, "M", 1)).willReturn(new OrderService.Checkout(p, "M", 1, 29000, 29000, 3000, 32000, "배송비 안내"));
        UserAddress home = new UserAddress(1L, 1, "우리집", DeliveryInfo.of("김민준", "010-1111-0001", "04524", "서울", "101호", null));
        ReflectionTestUtils.setField(home, "id", 7L);
        given(addressService.list(1L)).willReturn(List.of(home));

        mockMvc.perform(get("/order/checkout.do").param("productId", "1").param("size", "M").session(member()))
                .andExpect(content().string(allOf(containsString("우리집"), containsString("data-zipcode=\"04524\""))));
        mockMvc.perform(get("/order/checkout.do").param("productId", "1").param("size", "M").session(TestSessions.guest()))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(containsString("비회원으로 주문하고 있어요"),
                        containsString("order.js"), not(containsString("우리집")))));
    }

    @Test
    void checkoutShowsServerCalculatedTotalAndTossScript() throws Exception {
        Product p = new Product("오버핏 반팔", "DAILY NOTE", Category.SHORT_SLEEVE, 29000, null, 10, null, Product.Status.ON_SALE);
        ReflectionTestUtils.setField(p, "id", 1L);
        given(orderService.checkout(1L, "M", 1)).willReturn(new OrderService.Checkout(p, "M", 1, 29000, 29000, 3000, 32000, "배송비 안내"));

        mockMvc.perform(get("/order/checkout.do").param("productId", "1").param("size", "M").param("qty", "1").session(member()))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("32,000원 카드 결제하기"),
                        containsString("data-client-key=\"test_ck_dummy\""),
                        containsString("js.tosspayments.com/v2/standard"),
                        containsString("테스트 결제 모드"),
                        not(containsString("test_sk_dummy")))));          // 시크릿 키는 화면에 절대 없음
    }

    @Test
    void createReturnsOrderForPaymentWindow() throws Exception {
        ShopOrder order = new ShopOrder("MS20261214153012-K7QX2P", 1L, 29000, 3000,
                DeliveryInfo.of("김민준", "010-1111-0001", "04524", "서울", null, null));
        order.addItem(new OrderItem(1L, "오버핏 반팔", "M", 29000, 1));
        given(orderService.createOrder(eq(1L), eq(1L), eq("M"), anyInt(), any())).willReturn(order);

        mockMvc.perform(post("/order/create.do").session(member())
                        .param("productId", "1").param("size", "M").param("qty", "1")
                        .param("receiverName", "김민준").param("receiverPhone", "010-1111-0001")
                        .param("zipCode", "04524").param("address", "서울"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderNo").value("MS20261214153012-K7QX2P"))
                .andExpect(jsonPath("$.amount").value(32000))
                .andExpect(jsonPath("$.orderName").value("오버핏 반팔"));
    }

    @Test
    void successApprovesThenShowsComplete() throws Exception {
        given(paymentService.approve(OrderOwner.member(1L), "pk_1", "MS1", 32000)).willReturn("MS1");
        mockMvc.perform(get("/payment/success.do").session(member())
                        .param("paymentKey", "pk_1").param("orderId", "MS1").param("amount", "32000"))
                .andExpect(redirectedUrl("/order/complete.do?orderNo=MS1"));
    }

    @Test
    void failedApprovalShowsMessageSafely() throws Exception {
        given(paymentService.approve(any(), anyString(), anyString(), anyLong()))
                .willThrow(new PaymentService.PaymentFailedException("MS1", "<script>alert(1)</script> 한도 초과"));
        mockMvc.perform(get("/payment/success.do").session(member())
                        .param("paymentKey", "pk_1").param("orderId", "MS1").param("amount", "32000"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("&lt;script&gt;alert(1)&lt;/script&gt; 한도 초과"),
                        not(containsString("<script>alert(1)")))));
    }

    @Test
    void userClosedPaymentWindow() throws Exception {
        mockMvc.perform(get("/payment/fail.do").session(member())
                        .param("code", "PAY_PROCESS_CANCELED").param("message", "사용자가 취소").param("orderId", "MS1"))
                .andExpect(content().string(containsString("결제를 취소했어요.")));
    }
}
