package com.qanvor.kaka.modules.auth.service;

import com.qanvor.kaka.common.BusinessException;
import com.qanvor.kaka.common.ResultCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 登录算术人机验证：服务端生成一次性挑战，追问答案由客户端提交。 */
@Service
@RequiredArgsConstructor
public class LoginCaptchaService {

    private static final String KEY_PREFIX = "kaka:auth:login:captcha:";
    private static final Duration TTL = Duration.ofMinutes(5);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final StringRedisTemplate redisTemplate;

    /** 生成算术挑战，返回 challengeId 与 question，不返回答案。 */
    public Map<String, Object> create() {
        String challengeId = UUID.randomUUID().toString().replace("-", "");
        int a = 1 + RANDOM.nextInt(20);
        int b = 1 + RANDOM.nextInt(20);
        boolean add = RANDOM.nextBoolean();
        int answer = add ? a + b : a - b;
        if (answer < 0) {
            int tmp = a;
            a = b;
            b = tmp;
            answer = a - b;
        }
        String question = a + (add ? " + " : " - ") + b + " = ?";
        try {
            redisTemplate.opsForValue().set(KEY_PREFIX + challengeId, String.valueOf(answer), TTL);
        } catch (Exception e) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "验证码服务暂不可用，请稍后重试");
        }
        Map<String, Object> result = new HashMap<>();
        result.put("challengeId", challengeId);
        // 兼容旧前端字段：captchaId 与 challengeId 同值
        result.put("captchaId", challengeId);
        result.put("question", question);
        result.put("expiresIn", TTL.toSeconds());
        return result;
    }

    /** 校验一次性挑战答案；校验后立即销毁，防止重放。 */
    public void verify(String challengeId, String captchaAnswer) {
        if (challengeId == null || !challengeId.matches("[a-f0-9]{32}")
                || captchaAnswer == null || captchaAnswer.isBlank()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "请先完成人机验证");
        }
        String expected;
        try {
            expected = redisTemplate.opsForValue().getAndDelete(KEY_PREFIX + challengeId);
        } catch (Exception e) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "验证码服务暂不可用，请稍后重试");
        }
        if (expected == null || !expected.equals(captchaAnswer.trim())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "人机验证答案错误或已失效，请重试");
        }
    }
}
