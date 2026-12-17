package com.qanvor.kaka.common.util;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;

/**
 * 敏感信息加解密工具。
 * 新数据使用 AES-GCM + 随机 IV，密文以 "GCM:" 标识；
 * 历史 AES/ECB 数据通过 KAKA_AES_LEGACY_KEY 兼容解密，密钥一律来自环境变量。
 */
public final class AesUtil {

    private static final String ALGORITHM = "AES";
    private static final String GCM_TRANSFORMATION = "AES/GCM/NoPadding";
    private static final String LEGACY_TRANSFORMATION = "AES/ECB/PKCS5Padding";
    private static final String GCM_PREFIX = "GCM:";
    private static final int IV_LENGTH = 12;
    private static final int TAG_BITS = 128;

    private static final String NEW_KEY_ENV = "KAKA_AES_KEY";
    private static final String LEGACY_KEY_ENV = "KAKA_AES_LEGACY_KEY";
    /** 仓库自带历史演示数据使用的旧密钥，仅用于兼容读取，不用于新数据加密。 */
    private static final String HISTORICAL_DEMO_KEY = "kaka-demo-aes-16";

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private AesUtil() {
    }

    public static String encrypt(String plain) {
        if (plain == null) {
            return null;
        }
        try {
            SecretKeySpec key = newKey();
            byte[] iv = new byte[IV_LENGTH];
            SECURE_RANDOM.nextBytes(iv);
            Cipher cipher = Cipher.getInstance(GCM_TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] payload = new byte[iv.length + encrypted.length];
            System.arraycopy(iv, 0, payload, 0, iv.length);
            System.arraycopy(encrypted, 0, payload, iv.length, encrypted.length);
            return GCM_PREFIX + Base64.getEncoder().encodeToString(payload);
        } catch (Exception e) {
            throw new IllegalStateException("数据加密失败：请检查 KAKA_AES_KEY 配置", e);
        }
    }

    public static String decrypt(String cipherText) {
        if (cipherText == null) {
            return null;
        }
        if (cipherText.startsWith(GCM_PREFIX)) {
            return decryptGcm(cipherText.substring(GCM_PREFIX.length()));
        }
        return decryptLegacyEcb(cipherText);
    }

    public static String decryptOrNull(String cipherText) {
        if (cipherText == null || cipherText.isBlank()) {
            return cipherText;
        }
        try {
            return decrypt(cipherText);
        } catch (RuntimeException e) {
            return null;
        }
    }

    public static String maskIdCard(String cipherText) {
        String plain = decryptOrNull(cipherText);
        if (plain == null || plain.isBlank()) {
            return plain;
        }
        if (plain.length() < 8) {
            return "****";
        }
        int prefixLength = Math.min(6, plain.length() - 4);
        int maskLength = Math.max(4, plain.length() - prefixLength - 4);
        return plain.substring(0, prefixLength)
                + "*".repeat(maskLength)
                + plain.substring(plain.length() - 4);
    }

    private static String decryptGcm(String payloadBase64) {
        try {
            byte[] payload = Base64.getDecoder().decode(payloadBase64);
            if (payload.length <= IV_LENGTH) {
                throw new IllegalArgumentException("密文长度非法");
            }
            byte[] iv = Arrays.copyOfRange(payload, 0, IV_LENGTH);
            byte[] encrypted = Arrays.copyOfRange(payload, IV_LENGTH, payload.length);
            Cipher cipher = Cipher.getInstance(GCM_TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, newKey(), new GCMParameterSpec(TAG_BITS, iv));
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("数据解密失败", e);
        }
    }

    /** 兼容历史 ECB 密文：优先使用 KAKA_AES_LEGACY_KEY，再尝试仓库历史演示密钥。 */
    private static String decryptLegacyEcb(String cipherText) {
        byte[] payload;
        try {
            payload = Base64.getDecoder().decode(cipherText);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("历史数据密文格式非法", e);
        }
        String configured = System.getenv(LEGACY_KEY_ENV);
        if (configured == null || configured.isBlank()) {
            configured = System.getProperty(LEGACY_KEY_ENV);
        }
        List<String> candidates = new ArrayList<>();
        if (configured != null && !configured.isBlank()) {
            candidates.add(configured);
        }
        candidates.add(HISTORICAL_DEMO_KEY);
        Exception lastError = null;
        for (String candidate : candidates) {
            try {
                SecretKeySpec key = parseKey(candidate);
                Cipher cipher = Cipher.getInstance(LEGACY_TRANSFORMATION);
                cipher.init(Cipher.DECRYPT_MODE, key);
                return new String(cipher.doFinal(payload), StandardCharsets.UTF_8);
            } catch (Exception e) {
                lastError = e;
            }
        }
        throw new IllegalStateException("历史数据解密失败", lastError);
    }

    private static SecretKeySpec newKey() {
        String raw = System.getenv(NEW_KEY_ENV);
        if (raw == null || raw.isBlank()) {
            raw = System.getProperty(NEW_KEY_ENV);
        }
        if (raw == null || raw.isBlank()) {
            throw new IllegalStateException("KAKA_AES_KEY 未配置，拒绝加解密敏感数据");
        }
        return parseKey(raw);
    }

    /** 支持 Base64 编码的 16/24/32 字节密钥，或等长的原始 ASCII 串。 */
    private static SecretKeySpec parseKey(String raw) {
        byte[] keyBytes = null;
        try {
            byte[] decoded = Base64.getDecoder().decode(raw);
            if (isValidLength(decoded.length)) {
                keyBytes = decoded;
            }
        } catch (IllegalArgumentException ignored) {
            // 非 Base64，按原始字节处理
        }
        if (keyBytes == null) {
            keyBytes = raw.getBytes(StandardCharsets.UTF_8);
        }
        if (!isValidLength(keyBytes.length)) {
            throw new IllegalStateException("AES 密钥长度必须为 16/24/32 字节");
        }
        return new SecretKeySpec(keyBytes, ALGORITHM);
    }

    private static boolean isValidLength(int length) {
        return length == 16 || length == 24 || length == 32;
    }
}
