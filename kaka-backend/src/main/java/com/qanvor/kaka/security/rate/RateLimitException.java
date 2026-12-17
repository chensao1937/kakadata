package com.qanvor.kaka.security.rate;

/** 限流异常：由专门的 @RestControllerAdvice 映射为 HTTP 429。 */
public class RateLimitException extends RuntimeException {

    private final int code;

    public RateLimitException(String message) {
        this(429, message);
    }

    public RateLimitException(int code, String message) {
        super(message);
        this.code = code;
    }

    public int getCode() {
        return code;
    }
}
