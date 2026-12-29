package com.mosinsa.guest;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * SiteAccessInterceptor 적용 범위
 *   모든 주소에 적용하되, 로그인 없이 열려야 하는 곳은 뺌
 */
@Configuration
public class SiteWebConfig implements WebMvcConfigurer {

    private final SiteAccessInterceptor siteAccessInterceptor;

    public SiteWebConfig(SiteAccessInterceptor siteAccessInterceptor) {
        this.siteAccessInterceptor = siteAccessInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(siteAccessInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns(
                        "/", "/portal.do",                 // 포탈로 보내기만 하는 주소 (포탈에서 검사)
                        "/login", "/login.do",             // 로그인
                        "/logout", "/logout.do",           // 로그아웃
                        "/guest/**",                       // 비로그인 시작 / 연장 / 종료 (GuestCon 이 직접 검사)
                        "/admin", "/admin/**",             // 관리자 (AdminInterceptor 가 따로 검사)
                        "/ws/**", "/chat/token.do",        // 상담 (각자 로그인 검사)
                        // 결제창에서 돌아오는 주소: 결제하는 사이 30분이 지나도 결제를 끝낼 수 있게 (각 컨트롤러가 내 주문인지 직접 검사)
                        "/payment/success.do", "/payment/fail.do", "/order/complete.do",
                        "/story/**", "/images/**", "/favicon.ico",   // CSS, JS, 이미지
                        "/error");
    }
}
