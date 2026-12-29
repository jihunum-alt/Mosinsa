package com.mosinsa.controller;

import com.mosinsa.admin.AdminRows.InquiryDetail;
import com.mosinsa.admin.AdminRows.InquiryRow;
import com.mosinsa.admin.AdminRows.InquirySummary;
import com.mosinsa.admin.AdminRows.LockedUserRow;
import com.mosinsa.admin.AdminRows.LoginHistoryRow;
import com.mosinsa.admin.AdminRows.LoginSummary;
import com.mosinsa.admin.AdminRows.PaymentRow;
import com.mosinsa.admin.AdminRows.PaymentSummary;
import com.mosinsa.admin.AdminService;
import com.mosinsa.admin.AdminInterceptor;
import com.mosinsa.admin.AdminWebConfig;
import com.mosinsa.order.DeliveryPolicy;
import com.mosinsa.order.DeliveryPolicyService;
import com.mosinsa.product.Category;
import com.mosinsa.payment.Payment;
import com.mosinsa.payment.PaymentService;
import com.mosinsa.product.Product;
import com.mosinsa.user.User;
import com.mosinsa.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(AdminCon.class)
@Import({GlobalModelAdvice.class, AdminWebConfig.class, AdminInterceptor.class})
class AdminConTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 28, 14, 30);

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    DeliveryPolicyService deliveryPolicyService;

    @org.junit.jupiter.api.BeforeEach
    void deliveryPolicy() {
        given(deliveryPolicyService.current()).willReturn(new DeliveryPolicy(2500, 40000, 5000));
    }

    @MockitoBean
    AdminService adminService;

    @MockitoBean
    PaymentService paymentService;

    // AdminInterceptor 가 매 요청 DB 에서 권한을 다시 확인하므로 가짜 UserRepository 가 필요
    @MockitoBean
    UserRepository userRepository;

    MockHttpSession admin;

    @BeforeEach
    void setUp() {
        admin = session(1L, "admin", "관리자", "ADMIN");
        given(userRepository.findById(1L)).willReturn(Optional.of(
                new User("admin", "hash", "관리자", "admin@test.com", User.Role.ADMIN, User.Status.ACTIVE)));
        given(userRepository.findById(2L)).willReturn(Optional.of(
                new User("user01", "hash", "김민준", "user01@test.com", User.Role.USER, User.Status.ACTIVE)));

        Product shirt = new Product("오버핏 반팔 티셔츠", "무신사 스탠다드", Category.SHORT_SLEEVE,
                29000, null, 3, null, Product.Status.ON_SALE);
        given(adminService.findAllProducts()).willReturn(List.of(shirt));
        given(adminService.filterProducts(any(), any(), any(), any())).willReturn(List.of(shirt));
        given(adminService.stockSummary(any())).willReturn(new AdminService.StockSummary(1, 0, 1, 0));

        given(adminService.paymentSummary()).willReturn(new PaymentSummary(1, 58000, 0, 0));
        given(adminService.findPayments(any())).willReturn(List.of(new PaymentRow(
                1, "TEST-0001", "user01", "김민준", 58000, "PAID", "신한", "4330-12**-****-1234",
                3, "30001234", NOW, 0, null, NOW)));

        given(adminService.loginSummary()).willReturn(new LoginSummary(4, 2, 1));
        given(adminService.findLockedUsers()).willReturn(List.of(new LockedUserRow(7, "user07", "잠긴회원", 5, NOW)));
        given(adminService.findLoginHistory(any(), any())).willReturn(List.of(
                new LoginHistoryRow(1, "user01", "김민준", true, null, "127.0.0.1", "Mozilla/5.0", NOW),
                new LoginHistoryRow(2, "nobody", null, false, "NO_USER", "127.0.0.1", null, NOW)));

        given(adminService.inquirySummary()).willReturn(new InquirySummary(1, 0));
        given(adminService.findInquiries(any())).willReturn(List.of(new InquiryRow(
                1, "PRODUCT", "사이즈 문의드립니다", "user01", "김민준", "오버핏 반팔 티셔츠", null, "WAITING", NOW, null)));
    }

    private static MockHttpSession session(long userId, String loginId, String name, String role) {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(LoginCon.SESSION_USER_ID, userId);
        session.setAttribute(LoginCon.SESSION_LOGIN_ID, loginId);
        session.setAttribute(LoginCon.SESSION_USER_NAME, name);
        session.setAttribute(LoginCon.SESSION_ROLE, role);
        return session;
    }

    // ===== 접근 제한 (AdminInterceptor) =====

    @ParameterizedTest
    @ValueSource(strings = {"/admin", "/admin/product.do", "/admin/payment.do", "/admin/login-history.do",
            "/admin/inquiry.do", "/admin/inquiry/detail.do?id=1", "/admin/chat.do"})
    void notLoggedInGoesToLogin(String path) throws Exception {
        mockMvc.perform(get(path))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login.do"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/admin/product.do", "/admin/payment.do", "/admin/login-history.do", "/admin/inquiry.do"})
    void normalUserIsForbidden(String path) throws Exception {
        mockMvc.perform(get(path).session(session(2L, "user01", "김민준", "USER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void normalUserCannotChangeStock() throws Exception {
        mockMvc.perform(post("/admin/product/stock.do").param("id", "1").param("stockQty", "100")
                        .session(session(2L, "user01", "김민준", "USER")))
                .andExpect(status().isForbidden());
        verify(adminService, never()).updateStock(1L, 100);
    }

    // ===== 화면 =====

    @Test
    void adminIndexRedirectsToProducts() throws Exception {
        mockMvc.perform(get("/admin").session(admin))
                .andExpect(redirectedUrl("/admin/product.do"));
    }

    @Test
    void productPageShowsStock() throws Exception {
        mockMvc.perform(get("/admin/product.do").session(admin))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/product"))
                .andExpect(content().string(allOf(
                        containsString("오버핏 반팔 티셔츠"),
                        containsString("badge is-warning"),               // 재고 3개 → 재고 부족 표시
                        containsString("action=\"/admin/product/stock.do\""),
                        containsString("action=\"/admin/product/price.do\""),
                        containsString("name=\"fee\" min=\"0\" max=\"10000000\" required value=\"2500\""),
                        containsString("aria-current=\"page\" class=\"is-active\">상품 재고</a>"),
                        containsString("<b>관리자</b>님"))));
    }

    @Test
    void paymentPageShowsPayments() throws Exception {
        mockMvc.perform(get("/admin/payment.do").param("status", "PAID").session(admin))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/payment"))
                .andExpect(content().string(allOf(
                        containsString("TEST-0001"),
                        containsString("4330-12**-****-1234"),
                        containsString("3개월"),
                        containsString("58,000원"),
                        containsString("결제 완료"))));
        verify(adminService).findPayments("PAID");
    }

    @Test
    void unknownPaymentStatusShowsAll() throws Exception {
        mockMvc.perform(get("/admin/payment.do").param("status", "HACK").session(admin))
                .andExpect(status().isOk());
        verify(adminService).findPayments(null);
    }

    @Test
    void loginHistoryPageShowsHistoryAndLockedUsers() throws Exception {
        mockMvc.perform(get("/admin/login-history.do").param("q", "user").param("result", "fail").session(admin))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/login-history"))
                .andExpect(content().string(allOf(
                        containsString("잠긴회원"),
                        containsString("잠금 해제"),
                        containsString("없는 아이디"),
                        containsString("Mozilla/5.0"))));
        verify(adminService).findLoginHistory("user", false);
    }

    @Test
    void inquiryPageShowsInquiries() throws Exception {
        mockMvc.perform(get("/admin/inquiry.do").session(admin))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/inquiry"))
                .andExpect(content().string(allOf(
                        containsString("사이즈 문의드립니다"),
                        containsString("/admin/inquiry/detail.do?id=1"),
                        containsString("답변 대기"))));
    }

    @Test
    void inquiryDetailShowsContentAndAnswer() throws Exception {
        given(adminService.findInquiry(1L)).willReturn(Optional.of(new InquiryDetail(
                1, "RETURN", "환불 문의", "환불은 언제 되나요?\n빨리 부탁드려요.", "user02", "이서연", "user02@test.com",
                null, null, "TEST-0002", "ANSWERED", "영업일 3~5일 소요됩니다.", "관리자", NOW, NOW)));

        mockMvc.perform(get("/admin/inquiry/detail.do").param("id", "1").session(admin))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/inquiry-detail"))
                .andExpect(content().string(allOf(
                        containsString("환불 문의"),
                        containsString("빨리 부탁드려요."),
                        containsString("영업일 3~5일 소요됩니다."),
                        containsString("TEST-0002"))));
    }

    @Test
    void chatConsoleRenders() throws Exception {
        mockMvc.perform(get("/admin/chat.do").session(admin))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/chat"))
                .andExpect(content().string(allOf(
                        containsString("id=\"admin-chat-rooms\""),
                        containsString("admin-chat.js"),
                        containsString("aria-current=\"page\" class=\"is-active\">실시간 상담</a>"))));
    }

    @Test
    void missingInquiryIs404() throws Exception {
        given(adminService.findInquiry(99L)).willReturn(Optional.empty());
        mockMvc.perform(get("/admin/inquiry/detail.do").param("id", "99").session(admin))
                .andExpect(status().isNotFound());
    }

    // ===== 변경 =====

    @Test
    void updateStockKeepsFilters() throws Exception {
        given(adminService.updateStock(1L, 20)).willReturn("오버핏 반팔 티셔츠");

        mockMvc.perform(post("/admin/product/stock.do").session(admin)
                        .param("id", "1").param("stockQty", "20")
                        .param("category", "SHORT_SLEEVE").param("stock", "LOW").param("q", ""))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/product.do?category=SHORT_SLEEVE&stock=LOW&q="))
                .andExpect(flash().attribute("message", "'오버핏 반팔 티셔츠' 재고를 20개로 수정했습니다."));
    }

    @Test
    void updatePriceAndDelivery() throws Exception {
        given(adminService.updatePrice(1L, 30000, 25000L)).willReturn("반팔");
        given(adminService.updatePrice(1L, 30000, null)).willReturn("반팔");
        mockMvc.perform(post("/admin/product/price.do").session(admin).param("id", "1").param("price", "30000").param("salePrice", "25000"))
                .andExpect(flash().attribute("message", "'반팔' 가격을 25,000원으로 수정했습니다."));
        mockMvc.perform(post("/admin/product/price.do").session(admin).param("id", "1").param("price", "30000").param("salePrice", ""))
                .andExpect(flash().attribute("message", "'반팔' 가격을 30,000원으로 수정했습니다."));   // 빈칸 = 할인 없음
        mockMvc.perform(post("/admin/delivery.do").session(admin).param("fee", "2500").param("freeOver", "30000").param("returnFee", "5000"))
                .andExpect(flash().attribute("message", "배송비를 수정했습니다."));
        verify(deliveryPolicyService).update(2500, 30000, 5000);
    }

    @Test
    void normalUserCannotChangePriceOrDelivery() throws Exception {
        MockHttpSession user = session(2L, "user01", "김민준", "USER");
        mockMvc.perform(post("/admin/product/price.do").session(user).param("id", "1").param("price", "1")).andExpect(status().isForbidden());
        mockMvc.perform(post("/admin/delivery.do").session(user).param("fee", "0").param("freeOver", "0").param("returnFee", "0")).andExpect(status().isForbidden());
        verify(adminService, never()).updatePrice(1L, 1, null);
        verify(deliveryPolicyService, never()).update(0, 0, 0);
    }

    @Test
    void invalidStockShowsError() throws Exception {
        given(adminService.updateStock(eq(1L), eq(-1))).willThrow(new IllegalArgumentException("재고는 0 ~ 999999 사이로 입력하세요."));

        mockMvc.perform(post("/admin/product/stock.do").session(admin).param("id", "1").param("stockQty", "-1"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("error", "재고는 0 ~ 999999 사이로 입력하세요."));
    }

    @Test
    void cancelPaymentShowsResult() throws Exception {
        given(paymentService.cancel(1L, 5000L, "차액 환불", "req-12345678")).willReturn(Payment.Status.PARTIAL_CANCELED);
        mockMvc.perform(post("/admin/payment/cancel.do").session(admin)
                        .param("paymentId", "1").param("amount", "5000").param("reason", "차액 환불").param("requestId", "req-12345678"))
                .andExpect(redirectedUrl("/admin/payment.do"))
                .andExpect(flash().attribute("message", "결제 #1 취소 완료 (부분 취소)"));
    }

    @Test
    void paymentPageHasCancelButtonForPaidOnly() throws Exception {
        mockMvc.perform(get("/admin/payment.do").session(admin))
                .andExpect(content().string(containsString("action=\"/admin/payment/cancel.do\"")));
    }

    @Test
    void unlockUser() throws Exception {
        given(adminService.unlockUser(7L)).willReturn("user07");

        mockMvc.perform(post("/admin/user/unlock.do").session(admin).param("userId", "7"))
                .andExpect(redirectedUrl("/admin/login-history.do"))
                .andExpect(flash().attribute("message", "'user07' 계정의 잠금을 해제했습니다."));
    }

    @Test
    void unlockNotLockedUserShowsError() throws Exception {
        given(adminService.unlockUser(1L)).willThrow(new IllegalArgumentException("잠긴 계정이 아닙니다."));

        mockMvc.perform(post("/admin/user/unlock.do").session(admin).param("userId", "1"))
                .andExpect(flash().attribute("error", "잠긴 계정이 아닙니다."));
    }
}
