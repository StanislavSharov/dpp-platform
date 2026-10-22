package com.stanislavsharov.dpp.auth.api;

import com.stanislavsharov.dpp.auth.application.LoginRateLimiter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.HandlerInterceptor;

public class LoginThrottleInterceptor implements HandlerInterceptor {
    private final LoginRateLimiter limiter;

    public LoginThrottleInterceptor(LoginRateLimiter limiter) { this.limiter = limiter; }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("POST".equals(request.getMethod())) {
            // Never trust caller-supplied X-Forwarded-For headers.
            limiter.checkIp(request.getRemoteAddr());
        }
        return true;
    }
}
