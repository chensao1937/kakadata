package com.qanvor.kaka.security.rate;

import com.qanvor.kaka.common.BusinessException;
import com.qanvor.kaka.common.ResultCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * 基于 Redis 固定窗口计数器的限流器。
 * 提供 IP 与账号/邮箱两个维度，超限抛出 {@link RateLimitException}（映射为 429）。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RateLimiter {

    private static final String PREFIX = "kaka:rate:";

    private final StringRedisTemplate redisTemplate;

    /** 尝试获取一次配额；count 超过 max 时返回 false。 */
    public boolean acquire(String dimension, String identity, int max, Duration window) {
        String safeDimension = dimension == null ? "unknown" : dimension.replaceAll("[^A-Za-z0-9_-]", "_");
        String safeIdentity = identity == null ? "unknown" : identity;
        String key = PREFIX + safeDimension + ":" + safeIdentity;
        try {
            Long count = redisTemplate.opsForValue().increment(key);
            if (count == null) {
                return true;
            }
            if (count == 1L) {
                redisTemplate.expire(key, window);
            }
            return count <= max;
        } catch (Exception e) {
            // Redis 不可用时 fail-closed：认证相关端点不允许无限重试
            log.warn("限流存储不可用，拒绝本次请求，key={}", key, e);
            throw new RateLimitException("服务暂不可用，请稍后重试");
        }
    }

    /** 超限直接抛异常，简化调用方代码。 */
    public void check(String dimension, String identity, int max, Duration window) {
        if (!acquire(dimension, identity, max, window)) {
            throw new RateLimitException("操作过于频繁，请稍后再试");
        }
    }

    /** 写入失败计数并返回当前计数（用于登录失败锁定）。 */
    public long incrFailure(String accountIdentity) {
        String key = PREFIX + "login-fail:" + accountIdentity;
        try {
            Long count = redisTemplate.opsForValue().increment(key);
            return count == null ? 0L : count;
        } catch (Exception e) {
            log.warn("登录失败计数存储不可用，account {}", accountIdentity, e);
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "服务暂不可用，请稍后重试");
        }
    }

    /** 设置失败计数键的过期时间（仅在首次失败时设置）。 */
    public void expireFailureIfAbsent(String accountIdentity, Duration window) {
        String key = PREFIX + "login-fail:" + accountIdentity;
        try {
            Long ttl = redisTemplate.getExpire(key);
            if (ttl != null && ttl < 0) {
                redisTemplate.expire(key, window);
            }
        } catch (Exception e) {
            log.warn("登录失败计数过期时间设置失败，account {}", accountIdentity, e);
        }
    }

    /** 登录成功后清除失败计数。 */
    public void clearFailure(String accountIdentity) {
        try {
            redisTemplate.delete(PREFIX + "login-fail:" + accountIdentity);
        } catch (Exception e) {
            log.warn("登录失败计数清理失败，account {}", accountIdentity, e);
        }
    }

    /** 判断失败计数是否达到阈值。 */
    public boolean isLocked(String accountIdentity, int maxFailures) {
        String key = PREFIX + "login-fail:" + accountIdentity;
        try {
            String value = redisTemplate.opsForValue().get(key);
            if (value == null) {
                return false;
            }
            return Long.parseLong(value) >= maxFailures;
        } catch (NumberFormatException e) {
            return false;
        } catch (Exception e) {
            log.warn("登录锁定状态读取失败，account {}", accountIdentity, e);
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "服务暂不可用，请稍后重试");
        }
    }
}
