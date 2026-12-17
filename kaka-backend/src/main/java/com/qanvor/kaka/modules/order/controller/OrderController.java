package com.qanvor.kaka.modules.order.controller;

import com.qanvor.kaka.common.BusinessException;
import com.qanvor.kaka.common.PageResult;
import com.qanvor.kaka.common.Result;
import com.qanvor.kaka.modules.order.dto.AdminPayConfirmRequest;
import com.qanvor.kaka.modules.order.dto.CreateOrderRequest;
import com.qanvor.kaka.modules.order.dto.GuestOrderView;
import com.qanvor.kaka.modules.order.dto.GuestQueryRequest;
import com.qanvor.kaka.modules.order.dto.OfflineConfirmInfoView;
import com.qanvor.kaka.modules.order.dto.OfflineInfoRequest;
import com.qanvor.kaka.modules.order.dto.OfflinePayConfirmRequest;
import com.qanvor.kaka.modules.order.entity.Order;
import com.qanvor.kaka.modules.order.service.OrderService;
import com.qanvor.kaka.modules.payment.service.OnlinePaymentService;
import com.qanvor.kaka.security.RequireRole;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final OnlinePaymentService onlinePaymentService;

    /** 登录买家下单 */
    @PostMapping("/create")
    public Result<Order> create(@Valid @RequestBody CreateOrderRequest req) {
        return Result.ok(orderService.create(req, false));
    }

    /** 游客下单（公开） */
    @PostMapping("/guest/create")
    public Result<Order> guestCreate(@Valid @RequestBody CreateOrderRequest req) {
        return Result.ok(orderService.create(req, true));
    }

    /*
     * R-01：原公开无验签端点 POST /orders/pay/callback/{channel} 已彻底删除。
     * 生产支付只能走 /pay/notify/{channel}（签名校验 + ENABLE 通道 + 幂等去重）；
     * 内部发货方法 OrderService.fulfillPaidOrder 保持私有，禁止匿名 HTTP 调用。
     */

    /** 发起在线支付：仅订单买家在待支付状态可用 */
    @PostMapping("/{id}/online-pay")
    public Result<Map<String, Object>> onlinePay(@PathVariable Long id,
                                                 @RequestBody Map<String, String> body) {
        return Result.ok(onlinePaymentService.createPayment(id, body.get("channelCode")));
    }

    /** 我的订单 */
    @GetMapping("/my")
    public Result<PageResult<Order>> myOrders(@RequestParam(defaultValue = "1") long page,
                                              @RequestParam(defaultValue = "20") long size,
                                              @RequestParam(required = false) String status) {
        return Result.ok(orderService.myOrders(page, size, status));
    }

    /**
     * 卖家通过 POST 查询支付确认信息（公开，凭支付码+令牌，令牌不出现在 URL）。
     * R-19：替代旧 GET 接口，返回信息不含支付码原文和令牌。
     */
    @PostMapping("/offline/info")
    public Result<OfflineConfirmInfoView> offlineConfirmInfoPost(
            @Valid @RequestBody OfflineInfoRequest req) {
        return Result.ok(orderService.offlineConfirmInfo(req.getPaymentCode(), req.getToken()));
    }

    /**
     * @deprecated R-19：旧 GET 接口已废弃，支付码/令牌不得出现在 URL 和访问日志中；
     * 仅返回脱敏提示，敏感信息请改用 POST /orders/offline/info。
     */
    @Deprecated
    @GetMapping("/offline/info")
    public Result<Map<String, Object>> offlineConfirmInfo(@RequestParam String code,
                                                          @RequestParam String token) {
        return Result.ok(orderService.deprecatedOfflineConfirmInfo(code, token));
    }

    /** 卖家通过邮件链接确认线下收款（公开，凭支付码+令牌） */
    @PostMapping("/offline/confirm")
    public Result<Void> confirmOfflinePayment(@Valid @RequestBody OfflinePayConfirmRequest req) {
        orderService.confirmOfflinePayment(req);
        return Result.ok();
    }

    /** 订单对应店铺收款码 */
    @GetMapping("/{id}/pay-qr")
    public Result<Map<String, Object>> payQrCodes(@PathVariable Long id) {
        return Result.ok(orderService.paymentQrCodes(id));
    }

    /** 选择线下支付方式 */
    @PostMapping("/{id}/pay-channel")
    public Result<Void> selectPayChannel(@PathVariable Long id,
                                         @RequestBody Map<String, String> body) {
        orderService.selectOfflinePayChannel(id, body.get("payChannel"));
        return Result.ok();
    }

    /** 买家确认已线下付款 */
    @PostMapping("/{id}/offline-paid")
    public Result<Void> markOfflinePaid(@PathVariable Long id) {
        orderService.markOfflinePaid(id);
        return Result.ok();
    }

    /** 买家催商家确认收款（同订单 5 分钟内仅一次） */
    @PostMapping("/{id}/remind-seller")
    public Result<Void> remindSeller(@PathVariable Long id) {
        orderService.remindSeller(id);
        return Result.ok();
    }

    /** 已购用户下载商品私有压缩包（流式输出，避免大包 OOM） */
    @RequireRole({"ADMIN", "MERCHANT", "BUYER"})
    @GetMapping("/package/download")
    public ResponseEntity<Resource> downloadPackage(@RequestParam Long productId) {
        Path path = orderService.purchasedPackagePath(productId);
        String fileName = path.getFileName().toString();
        try {
            String encoded = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION,
                            "attachment; filename=\"" + fileName + "\"; filename*=UTF-8''" + encoded)
                    .contentType(MediaType.APPLICATION_OCTET_STREAM)
                    .contentLength(Files.size(path))
                    .body(new FileSystemResource(path));
        } catch (IOException e) {
            throw new BusinessException("下载失败：" + e.getMessage());
        }
    }

    @GetMapping("/{id}")
    public Result<Order> detail(@PathVariable Long id) {
        return Result.ok(orderService.detail(id));
    }

    /** 游客订单找回（公开，返回专用 DTO + 服务端失败次数限制） */
    @PostMapping("/guest/query")
    public Result<GuestOrderView> guestQuery(@RequestBody GuestQueryRequest req) {
        return Result.ok(orderService.guestQuery(req.getOrderNo(), req.getContact()));
    }

    @RequireRole({"ADMIN", "MERCHANT"})
    @GetMapping("/admin")
    public Result<PageResult<Order>> adminList(@RequestParam(defaultValue = "1") long page,
                                               @RequestParam(defaultValue = "20") long size,
                                               @RequestParam(required = false) String status,
                                               @RequestParam(required = false) Long merchantId,
                                               @RequestParam(required = false) String orderNo,
                                               @RequestParam(required = false) String productName,
                                               @RequestParam(required = false) String payChannel,
                                               @RequestParam(required = false) String startTime,
                                               @RequestParam(required = false) String endTime) {
        return Result.ok(orderService.adminList(page, size, status, merchantId, orderNo, productName, payChannel, startTime, endTime));
    }

    /** 管理端重发交付邮件 */
    @RequireRole({"ADMIN", "MERCHANT"})
    @PostMapping("/admin/{id}/resend-mail")
    public Result<Void> resendDeliveryMail(@PathVariable Long id) {
        orderService.resendDeliveryMail(id);
        return Result.ok();
    }

    /** 管理端确认线下支付：R-15 仅 ADMIN，且必须提供交易凭证 */
    @RequireRole({"ADMIN"})
    @PostMapping("/admin/{id}/confirm-pay")
    public Result<Void> adminConfirmPay(@PathVariable Long id,
                                        @Valid @RequestBody AdminPayConfirmRequest req) {
        orderService.adminConfirmPaid(id, req.getVoucher(), req.getTradeNo());
        return Result.ok();
    }

    @RequireRole({"ADMIN", "MERCHANT"})
    @PostMapping("/admin/{id}/ship")
    public Result<Void> manualShip(@PathVariable Long id, @RequestBody Map<String, String> body) {
        orderService.manualShip(id, body.get("content"));
        return Result.ok();
    }

    @PostMapping("/{id}/refund")
    public Result<Void> applyRefund(@PathVariable Long id) {
        orderService.applyRefund(id);
        return Result.ok();
    }

    @RequireRole({"ADMIN"})
    @PostMapping("/admin/{id}/refund/audit")
    public Result<Void> auditRefund(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        orderService.auditRefund(id, Boolean.TRUE.equals(body.get("approve")));
        return Result.ok();
    }
}
