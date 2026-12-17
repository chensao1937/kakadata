package com.qanvor.kaka.modules.auth.controller;

import com.qanvor.kaka.common.Result;
import com.qanvor.kaka.modules.auth.dto.ChangePasswordRequest;
import com.qanvor.kaka.modules.auth.dto.EmailCodeRequest;
import com.qanvor.kaka.modules.auth.dto.LoginRequest;
import com.qanvor.kaka.modules.auth.dto.ProfileUpdateRequest;
import com.qanvor.kaka.modules.auth.dto.RegisterRequest;
import com.qanvor.kaka.modules.auth.dto.ResetPasswordRequest;
import com.qanvor.kaka.modules.auth.service.AuthService;
import com.qanvor.kaka.modules.auth.service.LoginCaptchaService;
import com.qanvor.kaka.security.UserContext;
import com.qanvor.kaka.security.audit.AuditLog;
import com.qanvor.kaka.security.JwtUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final LoginCaptchaService loginCaptchaService;
    private final JwtUtil jwtUtil;

    @PostMapping("/email-code")
    public Result<Void> sendEmailCode(@Valid @RequestBody EmailCodeRequest req) {
        authService.sendEmailCode(req.getEmail(), req.getScene());
        // 统一模糊响应，不暴露账号是否存在
        return Result.ok();
    }

    @PostMapping("/reset-password")
    public Result<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest req) {
        authService.resetPassword(req);
        // 统一模糊响应，不暴露账号是否存在
        return Result.ok();
    }

    @PostMapping("/register")
    public Result<Map<String, Object>> register(@Valid @RequestBody RegisterRequest req) {
        return Result.ok(authService.register(req));
    }

    /** 登录算术人机验证挑战（公开），返回 challengeId 与 question */
    @GetMapping("/captcha")
    public Result<Map<String, Object>> captcha() {
        return Result.ok(loginCaptchaService.create());
    }

    @PostMapping("/login")
    public Result<Map<String, Object>> login(@Valid @RequestBody LoginRequest req) {
        loginCaptchaService.verify(req.getCaptchaId(), req.getCaptchaAnswer());
        return Result.ok(authService.login(req));
    }

    /** 登出：将当前 token 的 jti 加入 Redis 黑名单 */
    @PostMapping("/logout")
    public Result<Void> logout(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            String token = header.substring(7).trim();
            JwtUtil.TokenParseResult parsed = jwtUtil.parseResult(token);
            jwtUtil.blacklist(parsed.jti(), parsed.expiration());
        }
        return Result.ok();
    }

    @AuditLog(action = "PII_QUERY", target = "SELF_PROFILE", detail = "查询本人资料")
    @GetMapping("/me")
    public Result<Map<String, Object>> me() {
        return Result.ok(authService.me());
    }

    @AuditLog(action = "PII_QUERY", target = "SELF_CONTACT_PREFILL", detail = "查询本人联系方式用于下单/订单找回回填")
    @GetMapping("/me/contact")
    public Result<Map<String, Object>> contactPrefill() {
        return Result.ok(authService.contactPrefill());
    }

    @PutMapping("/profile")
    public Result<Void> updateProfile(@Valid @RequestBody ProfileUpdateRequest req) {
        authService.updateProfile(UserContext.currentUserId(), req);
        return Result.ok();
    }

    @PostMapping("/change-password")
    public Result<Void> changePassword(@Valid @RequestBody ChangePasswordRequest req) {
        authService.changePassword(UserContext.currentUserId(), req);
        return Result.ok();
    }
}
