package com.qanvor.kaka.security;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 当前登录用户上下文，基于 ThreadLocal 在请求生命周期内传递。
 */
public class UserContext {

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    public static void set(LoginUser user) {
        HOLDER.set(user);
    }

    public static LoginUser get() {
        return HOLDER.get();
    }

    public static Long currentUserId() {
        LoginUser u = HOLDER.get();
        return u == null ? null : u.getUserId();
    }

    public static String currentRole() {
        LoginUser u = HOLDER.get();
        return u == null ? null : u.getRole();
    }

    public static void clear() {
        HOLDER.remove();
    }

    @Data
    @AllArgsConstructor
    public static class LoginUser {
        private Long userId;
        private String account;
        /** 角色：ADMIN / MERCHANT / BUYER */
        private String role;
    }
}
