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
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(ProductCon.class)
@Import(GlobalModelAdvice.class)
class ProductConTest {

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

    @Test
    void categoryListRendersProducts() throws Exception {
        Product tee = new Product("베이직 코튼 반팔 티셔츠", "MOSINSA STANDARD", Category.SHORT_SLEEVE,
                19000, 15900L, 10, null, Product.Status.ON_SALE);
        Product shirt = new Product("린넨 반팔 셔츠", "CALM HOUSE", Category.SHORT_SLEEVE,
                49000, null, 0, null, Product.Status.SOLD_OUT);
        given(productService.findProducts(Category.SHORT_SLEEVE)).willReturn(List.of(tee, shirt));

        mockMvc.perform(get("/product/list.do").param("category", "SHORT_SLEEVE").session(TestSessions.guest()))
                .andExpect(status().isOk())
                .andExpect(view().name("product/list"))
                .andExpect(model().attribute("category", Category.SHORT_SLEEVE))
                .andExpect(content().string(allOf(
                        containsString("<h1>반팔</h1>"),
                        containsString("베이직 코튼 반팔 티셔츠"),
                        containsString("15,900원"),     // 할인가
                        containsString("19,000원"),     // 정가 (취소선)
                        containsString("16%"),          // 할인율
                        containsString("SOLD OUT"),     // 품절 표시
                        containsString("총 <b>2</b>개"),
                        containsString("category=JEANS") // 햄버거 메뉴, 탭 링크
                )));
    }

    @Test
    void lowercaseCategoryWorks() throws Exception {
        given(productService.findProducts(Category.JEANS)).willReturn(List.of());

        mockMvc.perform(get("/product/list.do").param("category", "jeans").session(TestSessions.guest()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("category", Category.JEANS));
    }

    @Test
    void noOrUnknownCategoryShowsAll() throws Exception {
        given(productService.findProducts(null)).willReturn(List.of());

        mockMvc.perform(get("/product/list.do").session(TestSessions.guest()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("category", nullValue()))
                .andExpect(content().string(allOf(
                        containsString("<h1>전체 상품</h1>"),
                        containsString("등록된 상품이 없습니다."))));

        mockMvc.perform(get("/product/list.do").param("category", "NOT_EXIST").session(TestSessions.guest()))
                .andExpect(status().isOk())
                .andExpect(model().attribute("category", nullValue()))
                .andExpect(content().string(not(containsString("NOT_EXIST"))));
    }
}
