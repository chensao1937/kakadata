package com.qanvor.kaka.security.audit;

import java.time.LocalDateTime;

import com.qanvor.kaka.modules.system.entity.OperationLog;
import com.qanvor.kaka.modules.system.mapper.OperationLogMapper;
import com.qanvor.kaka.security.UserContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** 读取方法上的 {@link AuditLog} 注解，写入操作审计日志；失败不影响业务响应。 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AuditLogInterceptor implements HandlerInterceptor {

    private final OperationLogMapper operationLogMapper;

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return;
        }
        AuditLog auditLog = handlerMethod.getMethodAnnotation(AuditLog.class);
        if (auditLog == null) {
            return;
        }
        if (!auditLog.includeFailure() && ex != null) {
            return;
        }
        try {
            OperationLog operationLog = new OperationLog();
            operationLog.setUserId(UserContext.currentUserId());
            operationLog.setAction(auditLog.action());
            operationLog.setTarget(auditLog.target());
            operationLog.setDetail(auditLog.detail());
            operationLog.setIp(resolveIp(request));
            operationLog.setCreateTime(LocalDateTime.now());
            operationLog.setUpdateTime(LocalDateTime.now());
            operationLog.setDeleted(false);
            operationLogMapper.insert(operationLog);
        } catch (Exception e) {
            log.warn("审计日志写入失败，action={}", auditLog.action(), e);
        }
    }

    private String resolveIp(HttpServletRequest request) {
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
}
