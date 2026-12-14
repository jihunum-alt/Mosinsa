package com.mosinsa.controller;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@WebMvcTest(PortalCon.class)
@Import(GlobalModelAdvice.class)
class PortalConTest {

    @Autowired
    MockMvc mockMvc;

    @ParameterizedTest
    @ValueSource(strings = {"/portal", "/portal/", "/portal/portal.do"})
    void portalPageRenders(String path) throws Exception {
        mockMvc.perform(get(path).session(TestSessions.guest()))
                .andExpect(status().isOk())
                .andExpect(view().name("portal/portal"));
    }

    /** 공통 헤더 조각과 카테고리 메뉴가 포탈에 들어가는지 */
    @Test
    void portalHasHeaderAndCategoryMenu() throws Exception {
        mockMvc.perform(get("/portal/portal.do").session(TestSessions.guest()))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("class=\"menu-toggle\""),
                        containsString("id=\"category-menu\""),
                        containsString("href=\"/product/list.do?category=SHORT_SLEEVE\">반팔</a>"),
                        containsString("href=\"/product/list.do?category=JEANS\">청바지</a>"),
                        containsString("class=\"smooth-scroll\""),
                        containsString("menu.js"))));
    }
}
