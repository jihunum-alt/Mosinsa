package com.mosinsa.controller;

import com.mosinsa.order.DeliveryInfo;
import com.mosinsa.order.OrderItem;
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

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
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

    static MockHttpSession member() {
        MockHttpSession s = new MockHttpSession();
        s.setAttribute(LoginCon.SESSION_USER_ID, 1L);
        s.setAttribute(LoginCon.SESSION_LOGIN_ID, "user01");
        s.setAttribute(LoginCon.SESSION_USER_NAME, "김민준");
        return s;
    }

    @Test
    void guestCannotOrder() throws Exception {
        mockMvc.perform(get("/order/checkout.do").param("productId", "1").param("size", "M").session(TestSessions.guest()))
                .andExpect(redirectedUrl("/login.do?guest=order"));
        mockMvc.perform(post("/order/create.do").param("productId", "1").param("size", "M").param("qty", "1")
                        .session(TestSessions.guest()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void checkoutShowsServerCalculatedTotalAndTossScript() throws Exception {
        Product p = new Product("오버핏 반팔", "DAILY NOTE", Category.SHORT_SLEEVE, 29000, null, 10, null, Product.Status.ON_SALE);
        ReflectionTestUtils.setField(p, "id", 1L);
        given(orderService.checkout(1L, "M", 1)).willReturn(new OrderService.Checkout(p, "M", 1, 29000, 29000, 3000, 32000));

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
        given(paymentService.approve(1L, "pk_1", "MS1", 32000)).willReturn("MS1");
        mockMvc.perform(get("/payment/success.do").session(member())
                        .param("paymentKey", "pk_1").param("orderId", "MS1").param("amount", "32000"))
                .andExpect(redirectedUrl("/order/complete.do?orderNo=MS1"));
    }

    @Test
    void failedApprovalShowsMessageSafely() throws Exception {
        given(paymentService.approve(anyLong(), anyString(), anyString(), anyLong()))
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
