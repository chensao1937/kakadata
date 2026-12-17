package com.qanvor.kaka.security;

import com.mybatisflex.core.query.QueryWrapper;
import com.qanvor.kaka.common.BusinessException;
import com.qanvor.kaka.common.ResultCode;
import com.qanvor.kaka.modules.auth.entity.User;
import com.qanvor.kaka.modules.auth.mapper.UserMapper;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Arrays;
import java.util.Set;

/** 登录校验：签名 + jti 黑名单 + 数据库实时状态/角色/版本校验。 */
@Component
@RequiredArgsConstructor
public class LoginInterceptor implements HandlerInterceptor {

    /** 可选登录接口：无 token 时允许匿名访问，有有效 token 时仍注入 UserContext。 */
    private static final Set<String> OPTIONAL_AUTH_PATHS = Set.of("/consents");

    private final JwtUtil jwtUtil;
    private final UserMapper userMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        boolean optionalAuth = OPTIONAL_AUTH_PATHS.contains(relativePath(request));
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            if (optionalAuth) {
                UserContext.clear();
                return true;
            }
            throw new BusinessException(ResultCode.UNAUTHORIZED, "未登录或登录已过期");
        }
        String token = header.substring(7).trim();
        JwtUtil.TokenParseResult parsed;
        try {
            parsed = jwtUtil.parseResult(token);
        } catch (JwtException | IllegalArgumentException e) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "登录状态无效，请重新登录");
        }

        if (jwtUtil.isBlacklisted(parsed.jti())) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "登录状态已失效，请重新登录");
        }

        User user = userMapper.selectOneByQuery(QueryWrapper.create()
                .where(User::getId).eq(parsed.user().getUserId())
                .and(User::getDeleted).eq(false));
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "账号不存在或已被删除");
        }
        if (!"ENABLE".equals(user.getStatus())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "账号已被禁用");
        }
        // 角色以数据库为准，禁止使用 token 中的旧角色提权
        String dbRole = user.getRole();
        if (dbRole == null || !dbRole.equals(parsed.user().getRole())) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "登录状态已变更，请重新登录");
        }
        int dbTokenVersion = user.getTokenVersion() == null ? 0 : user.getTokenVersion();
        if (dbTokenVersion != parsed.tokenVersion()) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "登录状态已变更，请重新登录");
        }

        // 注入数据库的真实角色，避免 token 中声明的角色被信任
        UserContext.LoginUser trustedUser =
                new UserContext.LoginUser(user.getId(), user.getAccount(), dbRole);
        UserContext.set(trustedUser);

        RequireRole requireRole = handlerMethod.getMethodAnnotation(RequireRole.class);
        if (requireRole != null) {
            boolean matched = Arrays.asList(requireRole.value()).contains(trustedUser.getRole());
            if (!matched) {
                throw new BusinessException(ResultCode.FORBIDDEN, "无权限执行该操作");
            }
        }
        return true;
    }

    private String relativePath(HttpServletRequest request) {
        String path = request.getRequestURI();
        String contextPath = request.getContextPath();
        if (contextPath != null && !contextPath.isEmpty() && path.startsWith(contextPath)) {
            return path.substring(contextPath.length());
        }
        return path;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        UserContext.clear();
    }
}
