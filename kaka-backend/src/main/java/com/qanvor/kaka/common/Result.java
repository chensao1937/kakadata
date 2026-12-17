package com.qanvor.kaka.common;

import lombok.Data;

@Data
public class Result<T> {

    private int code;
    private String message;
    private T data;
    private boolean success;

    public static <T> Result<T> ok(T data) {
        Result<T> r = new Result<>();
        r.code = ResultCode.SUCCESS.getCode();
        r.message = ResultCode.SUCCESS.getMessage();
        r.data = data;
        r.success = true;
        return r;
    }

    public static <T> Result<T> ok() {
        return ok(null);
    }

    public static <T> Result<T> fail(ResultCode code, String message) {
        Result<T> r = new Result<>();
        r.code = code.getCode();
        r.message = message == null ? code.getMessage() : message;
        r.success = false;
        return r;
    }

    public static <T> Result<T> fail(ResultCode code) {
        return fail(code, code.getMessage());
    }
}
