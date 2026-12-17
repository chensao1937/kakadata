package com.qanvor.kaka.modules.system.controller;

import com.qanvor.kaka.common.BusinessException;
import com.qanvor.kaka.common.Result;
import com.qanvor.kaka.config.FileStorageProperties;
import com.qanvor.kaka.security.RequireRole;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 通用图片上传：存储目录、允许格式与大小上限均由 kaka.file 配置决定。
 * 返回以 / 开头的相对访问路径，可直接存入封面图等字段并用于回显。
 */
@RestController
@RequestMapping("/files")
@RequiredArgsConstructor
public class FileUploadController {

    private static final DateTimeFormatter DATE_DIR = DateTimeFormatter.ofPattern("yyyy/MM/dd");
    private static final int MAGIC_HEADER_LENGTH = 512;

    private static final byte[] JPEG_MAGIC = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PNG_MAGIC = new byte[]{(byte) 0x89, 'P', 'N', 'G', '\r', '\n', (byte) 0x1A, '\n'};
    private static final byte[] GIF87_MAGIC = "GIF87a".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] GIF89_MAGIC = "GIF89a".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] RIFF_MAGIC = "RIFF".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] WEBP_MAGIC = "WEBP".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] ZIP_LOCAL_MAGIC = new byte[]{'P', 'K', 0x03, 0x04};
    private static final byte[] ZIP_EMPTY_MAGIC = new byte[]{'P', 'K', 0x05, 0x06};
    private static final byte[] ZIP_SPANNED_MAGIC = new byte[]{'P', 'K', 0x07, 0x08};
    private static final byte[] GZIP_MAGIC = new byte[]{(byte) 0x1F, (byte) 0x8B};
    private static final byte[] TAR_MAGIC = "ustar".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] SEVEN_Z_MAGIC = new byte[]{0x37, 'z', (byte) 0xBC, (byte) 0xAF, 0x27, 0x1C};
    private static final byte[] RAR4_MAGIC = new byte[]{'R', 'a', 'r', '!', (byte) 0x1A, 0x07, 0x00};
    private static final byte[] RAR5_MAGIC = new byte[]{'R', 'a', 'r', '!', (byte) 0x1A, 0x07, 0x01, 0x00};

    private final FileStorageProperties properties;

    @PostMapping("/upload")
    @RequireRole({"ADMIN", "MERCHANT", "BUYER"})
    public Result<Map<String, String>> upload(@RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("请选择要上传的文件");
        }
        String originalName = file.getOriginalFilename();
        String extension = extension(originalName);
        Set<String> allowed = allowedExtensions();
        if (extension == null || !allowed.contains(extension)) {
            throw new BusinessException("不支持的文件格式，仅支持: " + String.join(", ", allowed));
        }
        long maxBytes = properties.getMaxSizeKb() * 1024L;
        if (file.getSize() > maxBytes) {
            throw new BusinessException("文件大小不能超过 " + properties.getMaxSizeKb() + "KB");
        }
        byte[] header = readHeader(file);
        if (!matchesMagic(extension, header)) {
            throw new BusinessException("文件内容与扩展名不符，拒绝上传伪装文件");
        }
        String datePath = LocalDate.now().format(DATE_DIR);
        String fileName = UUID.randomUUID().toString().replace("-", "") + "." + extension;
        Path root = Paths.get(properties.getStoragePath()).toAbsolutePath().normalize();
        Path targetDir = root.resolve(datePath);
        Path target = targetDir.resolve(fileName).normalize();
        if (!target.startsWith(root)) {
            throw new BusinessException("非法文件路径");
        }
        try {
            Files.createDirectories(targetDir);
            file.transferTo(target);
        } catch (IOException e) {
            throw new BusinessException("文件上传失败：" + e.getMessage());
        }
        Map<String, String> data = new LinkedHashMap<>();
        data.put("url", properties.normalizedUrlPrefix() + "/" + datePath + "/" + fileName);
        data.put("fileName", fileName);
        data.put("originalName", originalName == null ? "" : originalName);
        return Result.ok(data);
    }

    private byte[] readHeader(MultipartFile file) {
        byte[] header = new byte[MAGIC_HEADER_LENGTH];
        try (InputStream in = file.getInputStream()) {
            int total = 0;
            while (total < header.length) {
                int count = in.read(header, total, header.length - total);
                if (count < 0) {
                    break;
                }
                total += count;
            }
            return Arrays.copyOf(header, total);
        } catch (IOException e) {
            throw new BusinessException("文件读取失败：" + e.getMessage());
        }
    }

    private boolean matchesMagic(String extension, byte[] header) {
        switch (extension) {
            case "jpg":
            case "jpeg":
                return startsWith(header, JPEG_MAGIC);
            case "png":
                return startsWith(header, PNG_MAGIC);
            case "gif":
                return startsWith(header, GIF87_MAGIC) || startsWith(header, GIF89_MAGIC);
            case "webp":
                return startsWith(header, RIFF_MAGIC) && matchesAt(header, 8, WEBP_MAGIC);
            case "zip":
                return startsWith(header, ZIP_LOCAL_MAGIC)
                        || startsWith(header, ZIP_EMPTY_MAGIC)
                        || startsWith(header, ZIP_SPANNED_MAGIC);
            case "tar":
                return matchesAt(header, 257, TAR_MAGIC);
            case "gz":
            case "tgz":
                return startsWith(header, GZIP_MAGIC);
            case "7z":
                return startsWith(header, SEVEN_Z_MAGIC);
            case "rar":
                return startsWith(header, RAR4_MAGIC) || startsWith(header, RAR5_MAGIC);
            default:
                return false;
        }
    }

    private boolean startsWith(byte[] header, byte[] magic) {
        return matchesAt(header, 0, magic);
    }

    private boolean matchesAt(byte[] header, int offset, byte[] magic) {
        if (header.length < offset + magic.length) {
            return false;
        }
        for (int i = 0; i < magic.length; i++) {
            if (header[offset + i] != magic[i]) {
                return false;
            }
        }
        return true;
    }

    private Set<String> allowedExtensions() {
        String configured = properties.getAllowedExtensions();
        if (configured == null || configured.isBlank()) {
            return Set.of();
        }
        return Arrays.stream(configured.split(","))
                .map(value -> value.trim().toLowerCase(Locale.ROOT))
                .filter(value -> !value.isEmpty())
                .collect(Collectors.toSet());
    }

    private String extension(String originalName) {
        if (originalName == null || originalName.isBlank()) {
            return null;
        }
        String name = originalName.replace('\\', '/');
        int slash = name.lastIndexOf('/');
        if (slash >= 0) {
            name = name.substring(slash + 1);
        }
        int dot = name.lastIndexOf('.');
        if (dot <= 0 || dot == name.length() - 1) {
            return null;
        }
        return name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}
