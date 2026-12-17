package com.qanvor.kaka.config;

import com.qanvor.kaka.security.LoginInterceptor;
import com.qanvor.kaka.security.audit.AuditLogInterceptor;
import com.qanvor.kaka.security.rate.RateLimitInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Paths;

@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    private final LoginInterceptor loginInterceptor;
    private final RateLimitInterceptor rateLimitInterceptor;
    private final AuditLogInterceptor auditLogInterceptor;
    private final FileStorageProperties fileStorageProperties;

    @Value("${kaka.security.allowed-origins:}")
    private String allowedOrigins;

    @Value("${kaka.security.allow-credentials:false}")
    private boolean allowCredentials;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 限流优先，绝不允许无限制访问敏感端点
        registry.addInterceptor(rateLimitInterceptor)
                .addPathPatterns("/auth/captcha", "/auth/login", "/auth/email-code", "/auth/register");

        registry.addInterceptor(loginInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns(
                        "/auth/login",
                        "/auth/captcha",
                        "/auth/register",
                        "/auth/email-code",
                        "/auth/reset-password",
                        "/public/**",
                        "/products/public/**",
                        "/categories/public/**",
                        "/channels/public/**",
                        "/system/announcements/public/**",
                        "/system/public/**",
                        "/orders/guest/**",
                        "/orders/offline/**",
                        "/pay/channels",
                        "/pay/notify/**",
                        "/pay/mock/**",
                        "/uploads/**",
                        "/error"
                );

        // 审计日志后置，保证 UserContext 已由登录拦截器设置
        registry.addInterceptor(auditLogInterceptor)
                .addPathPatterns("/**");
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        if (allowedOrigins == null || allowedOrigins.isBlank()) {
            return;
        }
        CorsRegistration registration = registry.addMapping("/**")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS")
                .allowedHeaders("Authorization", "Content-Type", "Accept", "X-Requested-With", "Cache-Control")
                .maxAge(3600);
        for (String origin : allowedOrigins.split(",")) {
            String trimmed = origin.trim();
            if (!trimmed.isEmpty()) {
                registration.allowedOrigins(trimmed);
            }
        }
        // 仅在显式开启凭据时放行，避免任意来源携带 Cookie
        if (allowCredentials) {
            registration.allowCredentials(true);
        }
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String location = Paths.get(fileStorageProperties.getStoragePath())
                .toAbsolutePath()
                .normalize()
                .toUri()
                .toString();
        if (!location.endsWith("/")) {
            location = location + "/";
        }
        registry.addResourceHandler(fileStorageProperties.normalizedResourcePattern() + "/**")
                .addResourceLocations(location);
    }
}
