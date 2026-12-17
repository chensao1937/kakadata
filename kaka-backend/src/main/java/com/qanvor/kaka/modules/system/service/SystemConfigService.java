package com.qanvor.kaka.modules.system.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mybatisflex.core.query.QueryWrapper;
import com.qanvor.kaka.modules.system.entity.SysConfig;
import com.qanvor.kaka.modules.system.entity.SystemConfig;
import com.qanvor.kaka.modules.system.mapper.SysConfigMapper;
import com.qanvor.kaka.modules.system.mapper.SystemConfigMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 系统配置读写。系统配置页面的每个表单项在 {@code t_system_config} 中都有独立字段，
 * 不再把整包配置塞进单个 JSON 列；读取时兼容旧版 JSON 配置，避免历史设置丢失。
 */
@Service
@RequiredArgsConstructor
public class SystemConfigService {

    public static final String CONFIG_KEY = "system";
    private static final long CACHE_TTL_MS = 3000L;
    private static final Map<String, Object> DEFAULTS = new LinkedHashMap<>();
    private static final Map<String, Object> PUBLIC_KEYS = new LinkedHashMap<>();

    private volatile Map<String, Object> cachedConfig;
    private volatile long cachedAt;

    static {
        DEFAULTS.put("systemName", "KakaData 发卡平台");
        DEFAULTS.put("siteName", "");
        DEFAULTS.put("logo", "");
        DEFAULTS.put("siteLogo", "");
        DEFAULTS.put("themeStyle", "light");
        DEFAULTS.put("primaryColor", "#4f46e5");
        DEFAULTS.put("onlinePaymentEnabled", true);
        DEFAULTS.put("fundPoolEnabled", true);
        DEFAULTS.put("coinPayEnabled", false);
        DEFAULTS.put("coinPurchaseUrl", "");
        DEFAULTS.put("allowShopApplication", true);
        DEFAULTS.put("servicePhone", "");
        DEFAULTS.put("complaintPhone", "");
        DEFAULTS.put("serviceEmail", "");
        DEFAULTS.put("icpNo", "");
        DEFAULTS.put("policeNo", "");
        DEFAULTS.put("wechatQr", "");
        DEFAULTS.put("miniProgramQr", "");

        PUBLIC_KEYS.put("systemName", "");
        PUBLIC_KEYS.put("siteName", "");
        PUBLIC_KEYS.put("logo", "");
        PUBLIC_KEYS.put("siteLogo", "");
        PUBLIC_KEYS.put("onlinePaymentEnabled", true);
        PUBLIC_KEYS.put("fundPoolEnabled", true);
        PUBLIC_KEYS.put("coinPayEnabled", false);
        PUBLIC_KEYS.put("coinPurchaseUrl", "");
        PUBLIC_KEYS.put("allowShopApplication", true);
        PUBLIC_KEYS.put("servicePhone", "");
        PUBLIC_KEYS.put("complaintPhone", "");
        PUBLIC_KEYS.put("serviceEmail", "");
        PUBLIC_KEYS.put("icpNo", "");
        PUBLIC_KEYS.put("policeNo", "");
        PUBLIC_KEYS.put("wechatQr", "");
        PUBLIC_KEYS.put("miniProgramQr", "");
    }

    private final SystemConfigMapper configMapper;
    private final SysConfigMapper legacyMapper;
    private final ObjectMapper objectMapper;

    /** 高频读取配置走短时缓存，保存配置时会主动失效。 */
    public Map<String, Object> get() {
        Map<String, Object> snapshot = cachedConfig;
        if (snapshot != null && System.currentTimeMillis() - cachedAt < CACHE_TTL_MS) {
            return new LinkedHashMap<>(snapshot);
        }
        Map<String, Object> config = loadConfig();
        cachedConfig = new LinkedHashMap<>(config);
        cachedAt = System.currentTimeMillis();
        return config;
    }

    public void invalidateCache() {
        cachedConfig = null;
        cachedAt = 0L;
    }

    private Map<String, Object> loadConfig() {
        Map<String, Object> config = new LinkedHashMap<>(DEFAULTS);
        SystemConfig row = findRow();
        if (row != null) {
            applyRow(config, row);
        } else {
            applyLegacy(config);
        }
        normalizeFlags(config);
        return config;
    }

    private SystemConfig findRow() {
        return configMapper.selectOneByQuery(QueryWrapper.create()
                .where(SystemConfig::getDeleted).eq(false)
                .orderBy(SystemConfig::getId).asc());
    }

    /** 兼容尚未迁移的历史配置：旧数据仍存在 t_sys_config 的整包 JSON 中。 */
    private void applyLegacy(Map<String, Object> config) {
        try {
            SysConfig record = legacyMapper.selectOneByQuery(QueryWrapper.create()
                    .where(SysConfig::getConfigKey).eq(CONFIG_KEY)
                    .and(SysConfig::getDeleted).eq(false));
            if (record == null || record.getConfigValue() == null || record.getConfigValue().isBlank()) {
                return;
            }
            Map<String, Object> saved = objectMapper.readValue(
                    record.getConfigValue(), new TypeReference<LinkedHashMap<String, Object>>() {});
            saved.forEach((key, value) -> {
                if (value != null && config.containsKey(key)) {
                    config.put(key, value);
                }
            });
        } catch (Exception ignored) {
            // 旧配置解析失败时沿用默认值，避免影响后台与前台加载
        }
    }

    private void applyRow(Map<String, Object> config, SystemConfig row) {
        putIfNotNull(config, "systemName", row.getSystemName());
        putIfNotNull(config, "siteName", row.getSiteName());
        putIfNotNull(config, "logo", row.getLogo());
        putIfNotNull(config, "siteLogo", row.getSiteLogo());
        putIfNotNull(config, "themeStyle", row.getThemeStyle());
        putIfNotNull(config, "primaryColor", row.getPrimaryColor());
        putIfNotNull(config, "onlinePaymentEnabled", row.getOnlinePaymentEnabled());
        putIfNotNull(config, "fundPoolEnabled", row.getFundPoolEnabled());
        putIfNotNull(config, "coinPayEnabled", row.getCoinPayEnabled());
        putIfNotNull(config, "coinPurchaseUrl", row.getCoinPurchaseUrl());
        putIfNotNull(config, "allowShopApplication", row.getAllowShopApplication());
        putIfNotNull(config, "servicePhone", row.getServicePhone());
        putIfNotNull(config, "complaintPhone", row.getComplaintPhone());
        putIfNotNull(config, "serviceEmail", row.getServiceEmail());
        putIfNotNull(config, "icpNo", row.getIcpNo());
        putIfNotNull(config, "policeNo", row.getPoliceNo());
        putIfNotNull(config, "wechatQr", row.getWechatQr());
        putIfNotNull(config, "miniProgramQr", row.getMiniProgramQr());
    }

    public Map<String, Object> getPublic() {
        Map<String, Object> all = get();
        Map<String, Object> publicConfig = new LinkedHashMap<>();
        PUBLIC_KEYS.forEach((key, fallback) -> publicConfig.put(key, all.getOrDefault(key, fallback)));
        return publicConfig;
    }

    public boolean isOnlinePaymentEnabled() {
        return bool(get().get("onlinePaymentEnabled"), true);
    }

    public boolean isFundPoolEnabled() {
        return bool(get().get("fundPoolEnabled"), true);
    }

    public boolean isCoinPayEnabled() {
        return bool(get().get("coinPayEnabled"), false);
    }

    public boolean isShopApplicationAllowed() {
        return bool(get().get("allowShopApplication"), true);
    }

    /**
     * 将表单内容逐字段写入宽表。以当前已保存的配置为基础合并本次提交，
     * 未提供或为 null 的字段保留原值，避免局部提交把开关等字段重置为默认值。
     */
    public void save(Map<String, Object> body) {
        Map<String, Object> config = loadConfig();
        body.forEach((key, value) -> {
            if (value != null && config.containsKey(key)) {
                config.put(key, value);
            }
        });
        normalizeFlags(config);

        LocalDateTime now = LocalDateTime.now();
        SystemConfig row = findRow();
        if (row == null) {
            row = new SystemConfig();
            row.setCreateTime(now);
            row.setDeleted(false);
        }
        applyMap(row, config);
        row.setUpdateTime(now);
        if (row.getId() == null) {
            configMapper.insert(row);
        } else {
            configMapper.update(row);
        }
        invalidateCache();
    }

    private void applyMap(SystemConfig row, Map<String, Object> config) {
        row.setSystemName(text(config.get("systemName")));
        row.setSiteName(text(config.get("siteName")));
        row.setLogo(text(config.get("logo")));
        row.setSiteLogo(text(config.get("siteLogo")));
        row.setThemeStyle(text(config.get("themeStyle")));
        row.setPrimaryColor(text(config.get("primaryColor")));
        row.setOnlinePaymentEnabled(bool(config.get("onlinePaymentEnabled"), true));
        row.setFundPoolEnabled(bool(config.get("fundPoolEnabled"), true));
        row.setCoinPayEnabled(bool(config.get("coinPayEnabled"), false));
        row.setCoinPurchaseUrl(text(config.get("coinPurchaseUrl")));
        row.setAllowShopApplication(bool(config.get("allowShopApplication"), true));
        row.setServicePhone(text(config.get("servicePhone")));
        row.setComplaintPhone(text(config.get("complaintPhone")));
        row.setServiceEmail(text(config.get("serviceEmail")));
        row.setIcpNo(text(config.get("icpNo")));
        row.setPoliceNo(text(config.get("policeNo")));
        row.setWechatQr(text(config.get("wechatQr")));
        row.setMiniProgramQr(text(config.get("miniProgramQr")));
    }

    private void normalizeFlags(Map<String, Object> config) {
        config.put("onlinePaymentEnabled", bool(config.get("onlinePaymentEnabled"), true));
        config.put("fundPoolEnabled", bool(config.get("fundPoolEnabled"), true));
        config.put("coinPayEnabled", bool(config.get("coinPayEnabled"), false));
        config.put("allowShopApplication", bool(config.get("allowShopApplication"), true));
    }

    private static void putIfNotNull(Map<String, Object> config, String key, Object value) {
        if (value != null) {
            config.put(key, value);
        }
    }

    private static String text(Object value) {
        return value == null ? "" : value.toString();
    }

    private boolean bool(Object value, boolean fallback) {
        if (value == null) {
            return fallback;
        }
        if (value instanceof Boolean b) {
            return b;
        }
        String text = value.toString().trim();
        if ("true".equalsIgnoreCase(text) || "1".equals(text) || "on".equalsIgnoreCase(text)) {
            return true;
        }
        if ("false".equalsIgnoreCase(text) || "0".equals(text) || "off".equalsIgnoreCase(text)) {
            return false;
        }
        return fallback;
    }
}
