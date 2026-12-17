package com.qanvor.kaka.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "kaka.file")
public class FileStorageProperties {

    /** 本地存储根目录，相对路径按应用工作目录解析 */
    private String storagePath = "./uploads";

    /** 对外访问路径前缀（后端 context-path 为 /api） */
    private String urlPrefix = "/api/uploads";

    /** 允许上传的文件扩展名 */
    private String allowedExtensions = "jpg,jpeg,png,gif,webp";

    /** 单文件大小上限（KB） */
    private long maxSizeKb = 500;

    /** 商品压缩包私有存储目录，不对外做静态映射 */
    private String packageStoragePath = "./private-packages";

    /** 商品压缩包访问路径前缀（仅用于记录相对地址） */
    private String packageUrlPrefix = "/api/packages";

    /** 商品压缩包允许格式 */
    private String packageAllowedExtensions = "zip,tar,gz,tgz,7z,rar";

    /** 商品压缩包大小上限（MB） */
    private long packageMaxSizeMb = 100;

    public String normalizedPackageUrlPrefix() {
        String prefix = packageUrlPrefix == null ? "" : packageUrlPrefix.trim();
        if (prefix.isEmpty()) {
            return "/api/packages";
        }
        if (!prefix.startsWith("/")) {
            prefix = "/" + prefix;
        }
        while (prefix.length() > 1 && prefix.endsWith("/")) {
            prefix = prefix.substring(0, prefix.length() - 1);
        }
        return prefix;
    }

    public String normalizedUrlPrefix() {
        String prefix = urlPrefix == null ? "" : urlPrefix.trim();
        if (prefix.isEmpty()) {
            return "/api/uploads";
        }
        if (!prefix.startsWith("/")) {
            prefix = "/" + prefix;
        }
        while (prefix.length() > 1 && prefix.endsWith("/")) {
            prefix = prefix.substring(0, prefix.length() - 1);
        }
        return prefix;
    }

    /** 资源处理器路径：去掉后端 context-path 的 /api 前缀 */
    public String normalizedResourcePattern() {
        String prefix = normalizedUrlPrefix();
        if (prefix.startsWith("/api/")) {
            return prefix.substring(4);
        }
        if ("/api".equals(prefix)) {
            return "/";
        }
        return prefix;
    }
}
