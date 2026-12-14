package com.mosinsa.admin;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** AdminInterceptor 를 /admin 아래 모든 주소에 적용 */
@Configuration
public class AdminWebConfig implements WebMvcConfigurer {

    private final AdminInterceptor adminInterceptor;

    public AdminWebConfig(AdminInterceptor adminInterceptor) {
        this.adminInterceptor = adminInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(adminInterceptor)
                .addPathPatterns("/admin", "/admin/**");
    }
}
