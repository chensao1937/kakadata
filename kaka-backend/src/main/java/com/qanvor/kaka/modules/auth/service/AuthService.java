package com.qanvor.kaka.modules.auth.service;

import com.mybatisflex.core.query.QueryWrapper;
import com.qanvor.kaka.common.BusinessException;
import com.qanvor.kaka.common.ResultCode;
import com.qanvor.kaka.common.util.AesUtil;
import com.qanvor.kaka.common.util.PiiUtil;
import com.qanvor.kaka.config.MailSenderConfig.MailGateway;
import com.qanvor.kaka.modules.auth.dto.ChangePasswordRequest;
import com.qanvor.kaka.modules.auth.dto.ChinaIdCardValidator;
import com.qanvor.kaka.modules.auth.dto.LoginRequest;
import com.qanvor.kaka.modules.auth.dto.ProfileUpdateRequest;
import com.qanvor.kaka.modules.auth.dto.RegisterRequest;
import com.qanvor.kaka.modules.auth.dto.ResetPasswordRequest;
import com.qanvor.kaka.modules.auth.entity.User;
import com.qanvor.kaka.modules.auth.mapper.UserMapper;
import com.qanvor.kaka.modules.shop.entity.ShopApplication;
import com.qanvor.kaka.modules.shop.mapper.ShopApplicationMapper;
import com.qanvor.kaka.modules.system.entity.LoginLog;
import com.qanvor.kaka.modules.system.entity.OperationLog;
import com.qanvor.kaka.modules.system.mapper.LoginLogMapper;
import com.qanvor.kaka.modules.system.mapper.OperationLogMapper;
import com.qanvor.kaka.security.JwtUtil;
import com.qanvor.kaka.security.UserContext;
import com.qanvor.kaka.security.rate.RateLimiter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mail.MailException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import jakarta.servlet.http.HttpServletRequest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
public class AuthService {

    private static final String EMAIL_CODE_PREFIX = "kaka:email-code:";
    private static final String EMAIL_PATTERN = "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$";
    private static final String PHONE_PATTERN = "^1[3-9]\\d{9}$";
    private static final String SCENE_REGISTER = "REGISTER";
    private static final String SCENE_RESET_PASSWORD = "RESET_PASSWORD";

    private static final int MAX_LOGIN_FAILURES = 5;
    private static final Duration LOGIN_LOCK_WINDOW = Duration.ofMinutes(15);

    private final UserMapper userMapper;
    private final ShopApplicationMapper shopApplicationMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final StringRedisTemplate redisTemplate;
    private final MailGateway mailGateway;
    private final RateLimiter rateLimiter;
    private final OperationLogMapper operationLogMapper;
    private final LoginLogMapper loginLogMapper;
    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${kaka.mail.code-ttl-minutes:5}")
    private long codeTtlMinutes;

    @Value("${kaka.mail.app-name:KakaData}")
    private String appName;

    /** 发送验证码：无论账号是否存在均返回成功，消除账号枚举；日志不记录完整邮箱。 */
    public void sendEmailCode(String email, String scene) {
        String normalizedEmail = normalizeEmail(email);
        String normalizedScene = normalizeScene(scene);
        rateLimiter.check("email-code:ip+email", normalizedEmail, 3, Duration.ofMinutes(10));

        boolean eligible = SCENE_REGISTER.equals(normalizedScene)
                ? isEmailAvailable(normalizedEmail)
                : isEmailExisting(normalizedEmail);
        if (!eligible) {
            return;
        }
        String code = String.format("%06d", secureRandom.nextInt(1_000_000));
        String key = emailCodeKey(normalizedScene, normalizedEmail);
        try {
            redisTemplate.opsForValue().set(key, code, Duration.ofMinutes(codeTtlMinutes));
            mailGateway.sendText(normalizedEmail, codeMailSubject(normalizedScene),
                    codeMailText(normalizedScene, code));
        } catch (MailException e) {
            redisTemplate.delete(key);
            // 不记录完整邮箱、SMTP host/port 等敏感信息
            log.warn("验证码邮件发送失败，场景={}，原因={}", normalizedScene, e.getMessage());
        } catch (Exception e) {
            redisTemplate.delete(key);
            log.warn("验证码发送失败，场景={}，原因={}", normalizedScene, e.getMessage());
        }
    }

    /** 重置密码：账号不存在时静默返回成功，避免枚举。 */
    public void resetPassword(ResetPasswordRequest req) {
        String normalizedEmail = normalizeEmail(req.getEmail());
        rateLimiter.check("reset:email", normalizedEmail, 3, Duration.ofMinutes(10));
        User user = findUserByEmail(normalizedEmail);
        if (user == null) {
            return;
        }
        String key = emailCodeKey(SCENE_RESET_PASSWORD, normalizedEmail);
        String expected = redisTemplate.opsForValue().get(key);
        if (expected == null || !expected.equals(req.getEmailCode())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "验证码错误或已失效");
        }
        redisTemplate.delete(key);
        String newHash = passwordEncoder.encode(req.getPassword());
        user.setPasswordHash(newHash);
        user.setTokenVersion(currentTokenVersion(user) + 1);
        user.setUpdateTime(LocalDateTime.now());
        userMapper.update(user);
    }

    /** 注册：错误提示统一模糊，不暴露邮箱是否已注册。 */
    public Map<String, Object> register(RegisterRequest req) {
        String normalizedEmail = normalizeEmail(req.getEmail());
        rateLimiter.check("register:email", normalizedEmail, 3, Duration.ofMinutes(10));
        if (!isEmailAvailable(normalizedEmail)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "注册信息校验失败，请检查邮箱验证码");
        }
        String key = emailCodeKey(SCENE_REGISTER, normalizedEmail);
        String storedCode = redisTemplate.opsForValue().get(key);
        String submittedCode = req.getEmailCode() == null ? "" : req.getEmailCode().trim();
        if (storedCode == null || !storedCode.equals(submittedCode)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "注册信息校验失败，请检查邮箱验证码");
        }
        if (req.getPassword() == null || req.getPassword().length() < 8) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "密码长度至少 8 位");
        }
        User user = new User();
        user.setAccount(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(req.getPassword()));
        user.setNickname(normalizedEmail);
        user.setPhone(req.getPhone());
        user.setEmail(normalizedEmail);
        user.setRole("BUYER");
        user.setStatus("ENABLE");
        user.setTokenVersion(0);
        if (req.getIdCard() != null && !req.getIdCard().isBlank()) {
            user.setIdCard(AesUtil.encrypt(req.getIdCard().trim().toUpperCase()));
        }
        LocalDateTime now = LocalDateTime.now();
        user.setCreateTime(now);
        user.setUpdateTime(now);
        user.setDeleted(false);
        userMapper.insert(user);
        redisTemplate.delete(key);
        return buildLoginResult(user);
    }

    /** 登录：账号维度限流 + 失败锁定；响应模糊化，登录日志单独留痕。 */
    public Map<String, Object> login(LoginRequest req) {
        String accountKey = req.getAccount() == null ? "" : req.getAccount().trim().toLowerCase(Locale.ROOT);
        try {
            rateLimiter.check("login:account", accountKey, 10, Duration.ofMinutes(1));
        } catch (BusinessException e) {
            writeLoginLog(null, accountKey, null, "FAIL", e.getMessage() == null ? "请求过于频繁" : e.getMessage());
            throw e;
        }
        if (rateLimiter.isLocked(accountKey, MAX_LOGIN_FAILURES)) {
            writeLoginLog(null, accountKey, null, "FAIL", "账号已锁定");
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "账号或密码错误，请稍后再试");
        }
        User user = userMapper.selectOneByQuery(
                QueryWrapper.create().where(User::getAccount).eq(accountKey).and(User::getDeleted).eq(false));
        if (user == null || !passwordEncoder.matches(req.getPassword(), user.getPasswordHash())) {
            rateLimiter.incrFailure(accountKey);
            rateLimiter.expireFailureIfAbsent(accountKey, LOGIN_LOCK_WINDOW);
            writeLoginLog(user == null ? null : user.getId(), accountKey,
                    user == null ? null : user.getRole(), "FAIL", "账号或密码错误");
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "账号或密码错误，请稍后再试");
        }
        if (!"ENABLE".equals(user.getStatus())) {
            writeLoginLog(user.getId(), accountKey, user.getRole(), "FAIL", "账号已被禁用");
            throw new BusinessException(ResultCode.FORBIDDEN, "账号已被禁用");
        }
        rateLimiter.clearFailure(accountKey);
        writeLoginAudit(user.getId());
        writeLoginLog(user.getId(), user.getAccount(), user.getRole(), "SUCCESS", null);
        return buildLoginResult(user);
    }

    /** 个人信息默认脱敏；如需完整值须由单独的高权限详情接口提供。 */
    public Map<String, Object> me() {
        Long userId = UserContext.currentUserId();
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "未登录或登录已过期");
        }
        User user = userMapper.selectOneById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "账号不存在或已被删除");
        }
        ShopApplication application = latestApprovedApplication(userId);

        Map<String, Object> profile = new LinkedHashMap<>();
        profile.put("userId", user.getId());
        profile.put("account", user.getAccount());
        profile.put("nickname", user.getNickname());
        profile.put("phone", PiiUtil.maskPhone(user.getPhone()));
        profile.put("email", PiiUtil.maskEmail(user.getEmail()));
        profile.put("role", user.getRole());
        profile.put("status", user.getStatus());
        profile.put("merchantId", user.getMerchantId());
        profile.put("bindGuestId", user.getBindGuestId());
        profile.put("createTime", user.getCreateTime());
        profile.put("realName", PiiUtil.maskRealName(currentRealName(user, application)));
        profile.put("idCard", AesUtil.maskIdCard(currentIdCardCipher(user, application)));
        return profile;
    }

    /**
     * 下单与订单找回的联系方式回填：仅返回本人原始联系方式，不用于资料展示。
     * 与 /auth/me 的脱敏资料分开，避免扩大敏感信息暴露面。
     */
    public Map<String, Object> contactPrefill() {
        Long userId = UserContext.currentUserId();
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "未登录或登录已过期");
        }
        User user = userMapper.selectOneById(userId);
        if (user == null || Boolean.TRUE.equals(user.getDeleted())) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "账号不存在或已被删除");
        }
        String email = trimToNull(user.getEmail());
        String phone = trimToNull(user.getPhone());
        String account = trimToNull(user.getAccount());
        String contact = email != null ? email
                : (phone != null ? phone : (account != null && account.contains("@") ? account : ""));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("contact", contact);
        return result;
    }

    @Transactional
    public void updateProfile(Long userId, ProfileUpdateRequest req) {
        User user = userMapper.selectOneById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "登录状态无效，请重新登录");
        }
        String nickname = trimToNull(req.getNickname());
        if (nickname == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "昵称不能为空");
        }
        String phone = trimToNull(req.getPhone());
        if (phone == null || !phone.matches(PHONE_PATTERN)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "手机号格式不正确");
        }
        String idCard = trimToNull(req.getIdCard());
        if (idCard != null && !ChinaIdCardValidator.isValid(idCard)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "身份证号格式或校验位不正确");
        }

        ShopApplication application = latestApprovedApplication(userId);
        if (isBlank(currentRealName(user, application))) {
            String realName = trimToNull(req.getRealName());
            if (realName != null) {
                user.setRealName(realName);
            }
        }
        if (isBlank(currentIdCardCipher(user, application)) && idCard != null) {
            user.setIdCard(AesUtil.encrypt(idCard.toUpperCase()));
        }

        user.setNickname(nickname);
        user.setPhone(phone);
        user.setUpdateTime(LocalDateTime.now());
        userMapper.update(user);
    }

    /** 修改密码后递增 tokenVersion，使历史 token 全部失效。 */
    public void changePassword(Long userId, ChangePasswordRequest req) {
        User user = userMapper.selectOneById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "登录状态无效，请重新登录");
        }
        if (!passwordEncoder.matches(req.getOldPassword(), user.getPasswordHash())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "当前密码不正确");
        }
        if (passwordEncoder.matches(req.getNewPassword(), user.getPasswordHash())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "新密码不能与当前密码相同");
        }
        User update = new User();
        update.setId(userId);
        update.setPasswordHash(passwordEncoder.encode(req.getNewPassword()));
        update.setTokenVersion(currentTokenVersion(user) + 1);
        update.setUpdateTime(LocalDateTime.now());
        userMapper.update(update);
    }

    private ShopApplication latestApprovedApplication(Long userId) {
        List<ShopApplication> applications = shopApplicationMapper.selectListByQuery(
                QueryWrapper.create()
                        .where(ShopApplication::getDeleted).eq(false)
                        .and(ShopApplication::getUserId).eq(userId)
                        .and(ShopApplication::getStatus).eq("APPROVED")
                        .orderBy(ShopApplication::getCreateTime).desc());
        return applications.isEmpty() ? null : applications.get(0);
    }

    private String currentRealName(User user, ShopApplication application) {
        if (!isBlank(user.getRealName())) {
            return user.getRealName();
        }
        return application == null ? null : AesUtil.decryptOrNull(application.getRealName());
    }

    private String currentIdCardCipher(User user, ShopApplication application) {
        if (!isBlank(user.getIdCard())) {
            return user.getIdCard();
        }
        return application == null ? null : application.getIdCard();
    }

    private void writeLoginAudit(Long userId) {
        try {
            OperationLog logEntry = new OperationLog();
            logEntry.setUserId(userId);
            logEntry.setAction("LOGIN");
            logEntry.setTarget("AUTH");
            logEntry.setDetail("登录成功");
            logEntry.setIp(currentIp());
            logEntry.setCreateTime(LocalDateTime.now());
            logEntry.setUpdateTime(LocalDateTime.now());
            logEntry.setDeleted(false);
            operationLogMapper.insert(logEntry);
        } catch (Exception e) {
            log.warn("登录审计日志写入失败，userId={}", userId, e);
        }
    }

    private String currentIp() {
        try {
            if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
                HttpServletRequest request = attrs.getRequest();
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
        } catch (Exception ignored) {
            // 无请求上下文时忽略
        }
        return null;
    }

    private void writeLoginLog(Long userId, String account, String role, String status, String reason) {
        try {
            LocalDateTime now = LocalDateTime.now();
            LoginLog entry = new LoginLog();
            entry.setUserId(userId);
            entry.setAccount(truncate(account, 64));
            entry.setRole(truncate(role, 16));
            entry.setIp(truncate(currentIp(), 64));
            entry.setUserAgent(truncate(currentUserAgent(), 512));
            entry.setStatus(status);
            entry.setReason(truncate(reason, 255));
            entry.setLoginTime(now);
            entry.setCreateTime(now);
            entry.setUpdateTime(now);
            entry.setDeleted(false);
            loginLogMapper.insert(entry);
        } catch (Exception e) {
            log.warn("登录日志写入失败，account={}", account, e);
        }
    }

    private String currentUserAgent() {
        try {
            if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
                return attrs.getRequest().getHeader("User-Agent");
            }
        } catch (Exception ignored) {
            // 无请求上下文时忽略
        }
        return null;
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private String trimToNull(String value) {
        if (isBlank(value)) {
            return null;
        }
        return value.trim();
    }

    private String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "邮箱不能为空");
        }
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        if (!normalized.matches(EMAIL_PATTERN)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "邮箱格式不正确");
        }
        return normalized;
    }

    private String normalizeScene(String scene) {
        if (scene == null || scene.isBlank()) {
            return SCENE_REGISTER;
        }
        String normalized = scene.trim().toUpperCase(Locale.ROOT);
        if (!SCENE_REGISTER.equals(normalized) && !SCENE_RESET_PASSWORD.equals(normalized)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "验证码场景非法");
        }
        return normalized;
    }

    private String emailCodeKey(String scene, String email) {
        return EMAIL_CODE_PREFIX + scene + ":" + email;
    }

    private boolean isEmailAvailable(String email) {
        Long accountCount = userMapper.selectCountByQuery(QueryWrapper.create().where(User::getAccount).eq(email));
        Long emailCount = userMapper.selectCountByQuery(QueryWrapper.create().where(User::getEmail).eq(email));
        return (accountCount == null || accountCount == 0) && (emailCount == null || emailCount == 0);
    }

    private boolean isEmailExisting(String email) {
        Long emailCount = userMapper.selectCountByQuery(QueryWrapper.create().where(User::getEmail).eq(email));
        return emailCount != null && emailCount > 0;
    }

    private User findUserByEmail(String email) {
        return userMapper.selectOneByQuery(QueryWrapper.create()
                .where(User::getEmail).eq(email)
                .and(User::getDeleted).eq(false));
    }

    private int currentTokenVersion(User user) {
        return user.getTokenVersion() == null ? 0 : user.getTokenVersion();
    }

    private String codeMailSubject(String scene) {
        String purpose = codePurpose(scene);
        return (appName == null || appName.isBlank() ? "KakaData" : appName.trim()) + " " + purpose;
    }

    private String codeMailText(String scene, String code) {
        return "您的" + codePurpose(scene) + "是：" + code + "，有效期 "
                + codeTtlMinutes + " 分钟。如非本人操作，请忽略。";
    }

    private static String codePurpose(String scene) {
        return SCENE_RESET_PASSWORD.equals(scene) ? "密码重置验证码" : "注册验证码";
    }

    private Map<String, Object> buildLoginResult(User user) {
        String token = jwtUtil.generate(user.getId(), user.getAccount(), user.getRole(), currentTokenVersion(user));
        Map<String, Object> result = new HashMap<>();
        result.put("token", token);
        Map<String, Object> profile = new HashMap<>();
        profile.put("userId", user.getId());
        profile.put("account", user.getAccount());
        profile.put("nickname", user.getNickname());
        profile.put("role", user.getRole());
        profile.put("merchantId", user.getMerchantId());
        result.put("user", profile);
        return result;
    }
}
