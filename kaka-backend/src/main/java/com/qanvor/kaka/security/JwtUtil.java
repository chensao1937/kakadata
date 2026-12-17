package com.qanvor.kaka.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Date;
import java.util.UUID;

/** JWT 签发与解析：密钥强制校验、jti 防重放、Redis 黑名单。 */
@Component
@RequiredArgsConstructor
public class JwtUtil {

    private static final String BLACKLIST_PREFIX = "kaka:auth:jti-blacklist:";

    private final StringRedisTemplate redisTemplate;

    @Value("${kaka.jwt.secret:}")
    private String secret;

    @Value("${kaka.jwt.access-token-minutes:720}")
    private long accessTokenMinutes;

    @PostConstruct
    public void validateSecret() {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("JWT_SECRET 缺失或不足 32 字节，拒绝启动");
        }
    }

    private SecretKey key() {
        validateSecret();
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    /** 签发访问令牌，附带 jti 与 tokenVersion。 */
    public String generate(Long userId, String account, String role, Integer tokenVersion) {
        Date now = new Date();
        Date expire = new Date(now.getTime() + accessTokenMinutes * 60_000L);
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("account", account)
                .claim("role", role)
                .claim("tokenVersion", tokenVersion == null ? 0 : tokenVersion)
                .id(UUID.randomUUID().toString())
                .issuedAt(now)
                .expiration(expire)
                .signWith(key())
                .compact();
    }

    /** 兼容旧调用：无 tokenVersion 时按 0 处理。 */
    public String generate(Long userId, String account, String role) {
        return generate(userId, account, role, 0);
    }

    /** 仅返回登录用户（向后兼容）。 */
    public UserContext.LoginUser parse(String token) {
        return parseResult(token).user();
    }

    /** 解析完整令牌信息，供拦截器做 DB 校验与黑名单检查。 */
    public TokenParseResult parseResult(String token) {
        Claims claims;
        try {
            claims = Jwts.parser()
                    .verifyWith(key())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (JwtException | IllegalArgumentException e) {
            throw new JwtException("登录状态无效，请重新登录", e);
        }
        Long userId = Long.valueOf(claims.getSubject());
        String account = claims.get("account", String.class);
        String role = claims.get("role", String.class);
        String jti = claims.getId();
        Integer tokenVersion = claims.get("tokenVersion", Integer.class);
        Date expiration = claims.getExpiration();
        return new TokenParseResult(
                new UserContext.LoginUser(userId, account, role),
                jti,
                tokenVersion == null ? 0 : tokenVersion,
                expiration);
    }

    /** 解析并撤销当前 token（登出）。 */
    public void revoke(String token) {
        TokenParseResult parsed = parseResult(token);
        blacklist(parsed.jti(), parsed.expiration());
    }

    /** 将 jti 加入黑名单，有效期到 token 过期为止（至少 1 秒）。 */
    public void blacklist(String jti, Date expiration) {
        if (jti == null) {
            return;
        }
        long ttlSeconds = expiration == null
                ? Duration.ofMinutes(accessTokenMinutes).toSeconds()
                : (expiration.getTime() - System.currentTimeMillis()) / 1000L;
        if (ttlSeconds < 1) {
            ttlSeconds = 1;
        }
        try {
            redisTemplate.opsForValue().set(BLACKLIST_PREFIX + jti, "1", Duration.ofSeconds(ttlSeconds));
        } catch (Exception e) {
            throw new IllegalStateException("登出失败：会话存储暂不可用", e);
        }
    }

    /** 校验 jti 是否已被撤销。 */
    public boolean isBlacklisted(String jti) {
        if (jti == null) {
            return true;
        }
        try {
            return Boolean.TRUE.equals(redisTemplate.hasKey(BLACKLIST_PREFIX + jti));
        } catch (Exception e) {
            // fail-closed：黑名单不可用时拒绝请求
            return true;
        }
    }

    /** 令牌解析结果。 */
    public record TokenParseResult(
            UserContext.LoginUser user,
            String jti,
            Integer tokenVersion,
            Date expiration) {
    }
}
