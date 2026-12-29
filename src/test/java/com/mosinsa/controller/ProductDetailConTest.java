package com.mosinsa.controller;

import com.mosinsa.order.DeliveryPolicy;
import com.mosinsa.order.DeliveryPolicyService;
import com.mosinsa.product.Category;
import com.mosinsa.product.Product;
import com.mosinsa.product.ProductService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(ProductCon.class)
@Import(GlobalModelAdvice.class)
class ProductDetailConTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    DeliveryPolicyService deliveryPolicyService;

    @org.junit.jupiter.api.BeforeEach
    void deliveryPolicy() {
        given(deliveryPolicyService.current()).willReturn(new DeliveryPolicy(2500, 40000, 5000));
    }

    @MockitoBean
    ProductService productService;

    private Product product(long id, String name, Category category, long price, Long sale,
                            int stock, Product.Status status) {
        Product p = new Product(name, "MOSINSA STUDIO", category, price, sale, stock,
                "/images/products/p06-black-blazer.jpg", status);
        ReflectionTestUtils.setField(p, "id", id);   // DB 가 매기는 번호를 테스트에서 직접 지정
        return p;
    }

    @Test
    void detailShowsProductDescriptionSizesAndRelated() throws Exception {
        Product blazer = product(9, "싱글 테일러드 블레이저 블랙", Category.JACKET, 119000, 89000L, 25, Product.Status.ON_SALE)
                .withDescription("출근룩 블레이저입니다.\n[소재] 폴리에스터 <70%>");
        Product hoodie = product(8, "오버핏 후드 집업 블랙", Category.JACKET, 55000, null, 60, Product.Status.ON_SALE);
        given(productService.findProduct(9L)).willReturn(Optional.of(blazer));
        given(productService.findRelated(blazer)).willReturn(List.of(hoodie));

        mockMvc.perform(get("/product/detail.do").param("id", "9").session(TestSessions.guest()))
                .andExpect(status().isOk())
                .andExpect(view().name("product/detail"))
                .andExpect(model().attribute("category", Category.JACKET))
                .andExpect(content().string(allOf(
                        containsString("<h1 class=\"detail-name\">싱글 테일러드 블레이저 블랙</h1>"),
                        containsString("배송비 2,500원 · 40,000원 이상 무료배송"),
                        containsString("5,000원</span>이 부과"),
                        containsString("89,000원"),
                        containsString("119,000원"),
                        containsString("25%"),
                        containsString("최대 890원 (1%)"),
                        containsString("data-price=\"89000\""),
                        containsString("value=\"XL\""),                       // 상의는 S~XL
                        containsString("어깨너비"),                            // 상의 사이즈표
                        containsString("출근룩 블레이저입니다."),
                        containsString("&lt;70%&gt;"),                        // 설명은 HTML 이스케이프 (XSS 방지)
                        containsString("자켓 다른 상품"),
                        containsString("href=\"/product/detail.do?id=8\""),   // 관련 상품 링크
                        containsString("detail.js"))));
    }

    @Test
    void dressUsesDressSizesAndSoldOutDisablesBuying() throws Exception {
        Product dress = product(12, "퍼프 스퀘어넥 미니 원피스 블랙", Category.DRESS, 49900, null, 0, Product.Status.SOLD_OUT);
        given(productService.findProduct(12L)).willReturn(Optional.of(dress));
        given(productService.findRelated(any())).willReturn(List.of());

        mockMvc.perform(get("/product/detail.do").param("id", "12").session(TestSessions.guest()))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("허리단면"),                            // 원피스 사이즈표
                        not(containsString("value=\"XL\"")),                   // 원피스는 S~L
                        containsString("품절된 상품입니다"),
                        not(containsString("바로 구매")),
                        containsString("상품 설명이 준비 중입니다."),          // 설명 없음
                        not(containsString("다른 상품")))));                   // 관련 상품 없음
    }

    @Test
    void missingOrHiddenProductIs404() throws Exception {
        given(productService.findProduct(any())).willReturn(Optional.empty());

        mockMvc.perform(get("/product/detail.do").param("id", "999").session(TestSessions.guest()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/product/detail.do").session(TestSessions.guest()))
                .andExpect(status().isNotFound());
    }

    @Test
    void listCardsLinkToDetail() throws Exception {
        Product tee = product(1, "오버핏 코튼 반팔 티셔츠 화이트", Category.SHORT_SLEEVE, 19900, null, 150, Product.Status.ON_SALE);
        Product slim = product(2, "슬림핏 크루넥 반팔 티셔츠 화이트", Category.SHORT_SLEEVE, 17900, 14900L, 120, Product.Status.ON_SALE);
        given(productService.findProducts(Category.SHORT_SLEEVE)).willReturn(List.of(tee, slim));

        mockMvc.perform(get("/product/list.do").param("category", "SHORT_SLEEVE").session(TestSessions.guest()))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("href=\"/product/detail.do?id=1\""),
                        containsString("href=\"/product/detail.do?id=2\""),
                        containsString("총 <b>2</b>개"))));
    }
}
