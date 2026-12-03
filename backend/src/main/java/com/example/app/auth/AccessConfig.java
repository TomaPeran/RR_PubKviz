package com.example.app.auth;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Uključuje provjeru pristupa ({@link AccessInterceptor}) za sve API pozive. */
@Configuration
public class AccessConfig implements WebMvcConfigurer {

    private final AccessInterceptor accessInterceptor;

    public AccessConfig(AccessInterceptor accessInterceptor) {
        this.accessInterceptor = accessInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(accessInterceptor).addPathPatterns("/api/**");
    }
}
