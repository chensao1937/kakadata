package com.qanvor.kaka.modules.shop.controller;

import com.qanvor.kaka.common.BusinessException;
import com.qanvor.kaka.common.PageResult;
import com.qanvor.kaka.common.Result;
import com.qanvor.kaka.common.ResultCode;
import com.qanvor.kaka.modules.shop.dto.AdminShopCreateRequest;
import com.qanvor.kaka.modules.shop.dto.AdminShopStatusRequest;
import com.qanvor.kaka.modules.shop.dto.ShopApplyRequest;
import com.qanvor.kaka.modules.shop.dto.ShopQrUpdateRequest;
import com.qanvor.kaka.modules.shop.entity.ShopApplication;
import com.qanvor.kaka.modules.shop.service.ShopApplicationService;
import com.qanvor.kaka.modules.system.service.SystemConfigService;
import com.qanvor.kaka.security.RequireRole;
import com.qanvor.kaka.security.UserContext;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/shops")
@RequiredArgsConstructor
public class ShopApplicationController {

    private final ShopApplicationService applicationService;
    private final SystemConfigService systemConfigService;

    @RequireRole({"BUYER"})
    @PostMapping("/application")
    public Result<Void> apply(@Valid @RequestBody ShopApplyRequest req) {
        if (!systemConfigService.isShopApplicationAllowed()) {
            throw new BusinessException(ResultCode.FORBIDDEN, "平台已关闭开店申请");
        }
        applicationService.apply(UserContext.currentUserId(), req);
        return Result.ok();
    }

    @GetMapping("/application/me")
    public Result<ShopApplication> myApplication() {
        return Result.ok(applicationService.myApplication(UserContext.currentUserId()));
    }

    @RequireRole({"MERCHANT"})
    @PutMapping("/application/qr")
    public Result<Void> updateQrCodes(@RequestBody ShopQrUpdateRequest req) {
        applicationService.updateQrCodes(UserContext.currentUserId(), req);
        return Result.ok();
    }

    @RequireRole({"ADMIN"})
    @GetMapping("/applications/admin")
    public Result<PageResult<Map<String, Object>>> adminList(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword) {
        return Result.ok(applicationService.adminList(page, size, status, keyword));
    }

    @RequireRole({"ADMIN"})
    @PostMapping("/applications/admin/create")
    public Result<Void> adminCreate(@Valid @RequestBody AdminShopCreateRequest req) {
        applicationService.adminCreate(req);
        return Result.ok();
    }

    @RequireRole({"ADMIN"})
    @PostMapping("/applications/admin/{id}/audit")
    public Result<Void> audit(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        boolean approve = Boolean.TRUE.equals(body.get("approve"));
        Object reason = body.get("rejectReason");
        applicationService.audit(id, approve, reason == null ? null : String.valueOf(reason));
        return Result.ok();
    }

    @RequireRole({"ADMIN"})
    @PostMapping("/applications/admin/{id}/status")
    public Result<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody AdminShopStatusRequest req) {
        applicationService.updateStatus(id, req.getEnabled(), req.getReason());
        return Result.ok();
    }
}
