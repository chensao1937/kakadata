package com.qanvor.kaka.common.init;

import com.mybatisflex.core.query.QueryWrapper;
import com.qanvor.kaka.modules.auth.entity.User;
import com.qanvor.kaka.modules.auth.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 首次启动初始化：若不存在平台管理员，则根据环境变量 KAKA_ADMIN_PASSWORD 创建。
 * 未设置口令时跳过创建并给出 WARN，绝不写入默认弱口令或打印明文。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    @Value("${KAKA_ADMIN_PASSWORD:}")
    private String adminPassword;

    @Override
    public void run(String... args) {
        try {
            Long adminCount = userMapper.selectCountByQuery(
                    QueryWrapper.create().where(User::getRole).eq("ADMIN"));
            if (adminCount != null && adminCount > 0) {
                return;
            }
            if (adminPassword == null || adminPassword.isBlank()) {
                log.warn("未设置环境变量 KAKA_ADMIN_PASSWORD，跳过默认管理员创建；请手动初始化管理员账号");
                return;
            }
            LocalDateTime now = LocalDateTime.now();
            User admin = new User();
            admin.setAccount("admin");
            admin.setPasswordHash(passwordEncoder.encode(adminPassword));
            admin.setNickname("平台管理员");
            admin.setRole("ADMIN");
            admin.setStatus("ENABLE");
            admin.setTokenVersion(0);
            admin.setCreateTime(now);
            admin.setUpdateTime(now);
            admin.setDeleted(false);
            userMapper.insert(admin);
            log.info("已初始化管理员账号 admin，口令来自环境变量 KAKA_ADMIN_PASSWORD");
        } catch (Exception e) {
            log.warn("跳过管理员初始化（数据库或表尚未就绪）：{}", e.getMessage());
        }
    }
}
