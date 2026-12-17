package com.qanvor.kaka.security.rate;

import com.qanvor.kaka.common.Result;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** 将限流异常映射为业务码 429，避免被通用异常处理器转成 500。 */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
public class RateLimitAdvice {

    @ExceptionHandler(RateLimitException.class)
    public Result<Void> handleRateLimit(RateLimitException e) {
        Result<Void> result = new Result<>();
        result.setCode(e.getCode());
        result.setMessage(e.getMessage());
        result.setSuccess(false);
        return result;
    }
}
