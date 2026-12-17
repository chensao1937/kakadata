package com.qanvor.kaka.modules.system.controller;

import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.qanvor.kaka.common.BusinessException;
import com.qanvor.kaka.common.PageResult;
import com.qanvor.kaka.common.Result;
import com.qanvor.kaka.modules.system.entity.Announcement;
import com.qanvor.kaka.modules.system.entity.LoginLog;
import com.qanvor.kaka.modules.system.entity.OperationLog;
import com.qanvor.kaka.modules.system.entity.SysConfig;
import com.qanvor.kaka.modules.system.mapper.AnnouncementMapper;
import com.qanvor.kaka.modules.system.mapper.LoginLogMapper;
import com.qanvor.kaka.modules.system.mapper.OperationLogMapper;
import com.qanvor.kaka.modules.system.mapper.SysConfigMapper;
import com.qanvor.kaka.modules.system.service.SystemConfigService;
import com.qanvor.kaka.security.RequireRole;
import com.qanvor.kaka.security.audit.AuditLog;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@RestController
@RequestMapping("/system")
@RequiredArgsConstructor
public class SystemController {

    private final AnnouncementMapper announcementMapper;
    private final SysConfigMapper configMapper;
    private final OperationLogMapper logMapper;
    private final LoginLogMapper loginLogMapper;
    private final SystemConfigService systemConfigService;

    @GetMapping("/announcements/public")
    public Result<List<Announcement>> publicAnnouncements() {
        List<Announcement> list = announcementMapper.selectListByQuery(
                QueryWrapper.create().where(Announcement::getDeleted).eq(false)
                        .and(Announcement::getStatus).eq("ENABLE")
                        .orderBy(Announcement::getSort).asc());
        return Result.ok(list);
    }

    @RequireRole({"ADMIN"})
    @GetMapping("/announcements")
    public Result<PageResult<Announcement>> announcementList(@RequestParam(defaultValue = "1") long page,
                                                             @RequestParam(defaultValue = "20") long size) {
        Page<Announcement> p = announcementMapper.paginate(Page.of(page, size),
                QueryWrapper.create().where(Announcement::getDeleted).eq(false)
                        .orderBy(Announcement::getCreateTime).desc());
        return Result.ok(new PageResult<>(p.getRecords(), p.getTotalRow(), page, size));
    }

    @RequireRole({"ADMIN"})
    @PostMapping("/announcements")
    public Result<Announcement> createAnnouncement(@RequestBody Announcement announcement) {
        announcement.setCreateTime(LocalDateTime.now());
        announcement.setUpdateTime(LocalDateTime.now());
        announcement.setDeleted(false);
        announcementMapper.insert(announcement);
        return Result.ok(announcement);
    }

    @RequireRole({"ADMIN"})
    @PutMapping("/announcements")
    public Result<Announcement> updateAnnouncement(@RequestBody Announcement announcement) {
        announcement.setUpdateTime(LocalDateTime.now());
        announcementMapper.update(announcement);
        return Result.ok(announcement);
    }

    @RequireRole({"ADMIN"})
    @DeleteMapping("/announcements/{id}")
    public Result<Void> deleteAnnouncement(@PathVariable Long id) {
        Announcement announcement = announcementMapper.selectOneById(id);
        if (announcement != null) {
            announcement.setDeleted(true);
            announcement.setUpdateTime(LocalDateTime.now());
            announcementMapper.update(announcement);
        }
        return Result.ok();
    }

    @RequireRole({"ADMIN"})
    @GetMapping("/configs")
    public Result<List<SysConfig>> configs() {
        return Result.ok(configMapper.selectListByQuery(
                QueryWrapper.create().where(SysConfig::getDeleted).eq(false)));
    }

    @RequireRole({"ADMIN"})
    @PutMapping("/configs")
    public Result<Void> saveConfig(@RequestBody SysConfig config) {
        SysConfig exist = configMapper.selectOneByQuery(
                QueryWrapper.create().where(SysConfig::getConfigKey).eq(config.getConfigKey()));
        if (exist == null) {
            config.setCreateTime(LocalDateTime.now());
            config.setUpdateTime(LocalDateTime.now());
            config.setDeleted(false);
            configMapper.insert(config);
        } else {
            exist.setConfigValue(config.getConfigValue());
            exist.setRemark(config.getRemark());
            exist.setUpdateTime(LocalDateTime.now());
            configMapper.update(exist);
        }
        systemConfigService.invalidateCache();
        return Result.ok();
    }

    @GetMapping("/public/config")
    public Result<Map<String, Object>> publicConfig() {
        return Result.ok(systemConfigService.getPublic());
    }

    @RequireRole({"ADMIN"})
    @GetMapping("/config/detail")
    public Result<Map<String, Object>> systemConfig() {
        return Result.ok(systemConfigService.get());
    }

    @RequireRole({"ADMIN"})
    @PutMapping("/config/detail")
    public Result<Void> saveSystemConfig(@RequestBody Map<String, Object> body) {
        Object name = body.get("systemName");
        if (name == null || name.toString().isBlank()) {
            throw new BusinessException("系统名称不能为空");
        }
        Object siteName = body.get("siteName");
        if (siteName == null || siteName.toString().isBlank()) {
            throw new BusinessException("网站名称不能为空");
        }
        body.put("systemName", name.toString().trim());
        body.put("siteName", siteName.toString().trim());
        Object coinPurchaseUrl = body.get("coinPurchaseUrl");
        if (coinPurchaseUrl != null) {
            String url = coinPurchaseUrl.toString().trim();
            body.put("coinPurchaseUrl", url.matches("(?i)^https?://.+") ? url : "");
        }
        for (String key : List.of("servicePhone", "complaintPhone", "serviceEmail",
                "icpNo", "policeNo", "wechatQr", "miniProgramQr")) {
            Object value = body.get(key);
            if (value != null) {
                body.put(key, value.toString().trim());
            }
        }
        String themeStyle = String.valueOf(body.getOrDefault("themeStyle", "light"));
        if (!"light".equals(themeStyle) && !"dark".equals(themeStyle)) {
            body.put("themeStyle", "light");
        }
        String primaryColor = String.valueOf(body.getOrDefault("primaryColor", ""));
        if (!primaryColor.matches("^#[0-9a-fA-F]{6}$")) {
            body.put("primaryColor", "#4f46e5");
        }
        systemConfigService.save(body);
        return Result.ok();
    }

    @AuditLog(action = "LOG_QUERY", target = "SECURITY_LOG", detail = "查询操作日志")
    @RequireRole({"ADMIN"})
    @GetMapping("/logs")
    public Result<PageResult<OperationLog>> logs(@RequestParam(defaultValue = "1") long page,
                                                 @RequestParam(defaultValue = "20") long size,
                                                 @RequestParam(required = false) String action,
                                                 @RequestParam(required = false) Long userId,
                                                 @RequestParam(required = false) String ip,
                                                 @RequestParam(required = false) String startTime,
                                                 @RequestParam(required = false) String endTime) {
        QueryWrapper qw = QueryWrapper.create().where(OperationLog::getDeleted).eq(false);
        if (action != null && !action.isBlank()) {
            qw.and(OperationLog::getAction).like(action.trim());
        }
        if (userId != null) {
            qw.and(OperationLog::getUserId).eq(userId);
        }
        if (ip != null && !ip.isBlank()) {
            qw.and(OperationLog::getIp).like(ip.trim());
        }
        LocalDateTime start = parseTime(startTime);
        LocalDateTime end = parseTime(endTime);
        if (start != null) {
            qw.and(OperationLog::getCreateTime).ge(start);
        }
        if (end != null) {
            qw.and(OperationLog::getCreateTime).le(end);
        }
        qw.orderBy(OperationLog::getCreateTime).desc();
        Page<OperationLog> p = logMapper.paginate(Page.of(page, size), qw);
        return Result.ok(new PageResult<>(p.getRecords(), p.getTotalRow(), page, size));
    }

    @AuditLog(action = "LOG_QUERY", target = "SECURITY_LOGIN_LOG", detail = "查询登录日志")
    @RequireRole({"ADMIN"})
    @GetMapping("/login-logs")
    public Result<PageResult<LoginLog>> loginLogs(@RequestParam(defaultValue = "1") long page,
                                                  @RequestParam(defaultValue = "20") long size,
                                                  @RequestParam(required = false) String account,
                                                  @RequestParam(required = false) String status,
                                                  @RequestParam(required = false) String ip,
                                                  @RequestParam(required = false) String startTime,
                                                  @RequestParam(required = false) String endTime) {
        QueryWrapper qw = QueryWrapper.create().where(LoginLog::getDeleted).eq(false);
        if (account != null && !account.isBlank()) {
            qw.and(LoginLog::getAccount).like(account.trim().toLowerCase(Locale.ROOT));
        }
        if (status != null && !status.isBlank()) {
            qw.and(LoginLog::getStatus).eq(status.trim().toUpperCase(Locale.ROOT));
        }
        if (ip != null && !ip.isBlank()) {
            qw.and(LoginLog::getIp).like(ip.trim());
        }
        LocalDateTime start = parseTime(startTime);
        LocalDateTime end = parseTime(endTime);
        if (start != null) {
            qw.and(LoginLog::getLoginTime).ge(start);
        }
        if (end != null) {
            qw.and(LoginLog::getLoginTime).le(end);
        }
        qw.orderBy(LoginLog::getLoginTime).desc();
        Page<LoginLog> p = loginLogMapper.paginate(Page.of(page, size), qw);
        return Result.ok(new PageResult<>(p.getRecords(), p.getTotalRow(), page, size));
    }

    private LocalDateTime parseTime(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value.trim().replace(' ', 'T'));
        } catch (Exception ignored) {
            return null;
        }
    }
}
