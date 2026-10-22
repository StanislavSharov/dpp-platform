package com.stanislavsharov.dpp.auth.api;

import com.stanislavsharov.dpp.auth.application.LoginRateLimiter;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class LoginThrottleConfig implements WebMvcConfigurer {
    private final LoginRateLimiter limiter;

    public LoginThrottleConfig(LoginRateLimiter limiter) { this.limiter = limiter; }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new LoginThrottleInterceptor(limiter)).addPathPatterns("/api/auth/login");
    }
}
