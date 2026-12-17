package com.qanvor.kaka.common.util;

/** 个人信息脱敏工具：列表与概览接口默认只返回脱敏值。 */
public final class PiiUtil {

    private PiiUtil() {
    }

    /** 手机号：138****5678 */
    public static String maskPhone(String phone) {
        if (phone == null || phone.isBlank()) {
            return phone;
        }
        String value = phone.trim();
        if (value.length() <= 4) {
            return "****";
        }
        int prefix = Math.min(3, value.length() - 4);
        return value.substring(0, prefix) + "****" + value.substring(value.length() - 4);
    }

    /** 邮箱：a***@example.com */
    public static String maskEmail(String email) {
        if (email == null || email.isBlank()) {
            return email;
        }
        String value = email.trim();
        int at = value.indexOf('@');
        if (at <= 0) {
            return "***";
        }
        String local = value.substring(0, at);
        String domain = value.substring(at);
        String head = local.substring(0, 1);
        return head + "***" + domain;
    }

    /** 真实姓名：张* / 欧阳** */
    public static String maskRealName(String name) {
        if (name == null || name.isBlank()) {
            return name;
        }
        String value = name.trim();
        if (value.length() == 1) {
            return value;
        }
        return value.substring(0, 1) + "*".repeat(value.length() - 1);
    }
}
