package com.qanvor.kaka.security.rate;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.Duration;
import java.util.Map;

/** 对公开认证端点按 IP 做第一层限流；账号/邮箱维度在 AuthService 内补充。 */
@Component
@RequiredArgsConstructor
public class RateLimitInterceptor implements HandlerInterceptor {

    private final RateLimiter rateLimiter;

    private static final Map<String, LimitRule> RULES = Map.of(
            "/auth/captcha", new LimitRule(30, Duration.ofMinutes(1)),
            "/auth/login", new LimitRule(10, Duration.ofMinutes(1)),
            "/auth/email-code", new LimitRule(5, Duration.ofMinutes(1)),
            "/auth/register", new LimitRule(5, Duration.ofMinutes(1))
    );

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String uri = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath)) {
            uri = uri.substring(contextPath.length());
        }
        LimitRule rule = RULES.get(uri);
        if (rule == null) {
            return true;
        }
        rateLimiter.check("ip:" + uri, clientIp(request), rule.max(), rule.window());
        return true;
    }

    private String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        return request.getRemoteAddr();
    }

    private record LimitRule(int max, Duration window) {
    }
}
