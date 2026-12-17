package com.qanvor.kaka.modules.payment.controller;

import com.qanvor.kaka.common.Result;
import com.qanvor.kaka.modules.channel.entity.PaymentChannel;
import com.qanvor.kaka.modules.payment.service.OnlinePaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** 在线支付回调与本地测试网关；线下收款码与支付码逻辑保持原样。 */
@RestController
@RequestMapping("/pay")
@RequiredArgsConstructor
public class OnlinePaymentController {

    private final OnlinePaymentService onlinePaymentService;

    /** 前台可用的在线支付渠道（公开） */
    @GetMapping("/channels")
    public Result<List<PaymentChannel>> channels() {
        return Result.ok(onlinePaymentService.availableChannels());
    }

    /** 支付网关异步通知（公开，凭签名校验） */
    @PostMapping("/notify/{channel}")
    public Result<Void> notify(@PathVariable String channel, @RequestBody Map<String, Object> body) {
        onlinePaymentService.handleNotify(channel, body);
        return Result.ok();
    }

    /** 本地测试收银台（公开） */
    @GetMapping(value = "/mock/checkout", produces = MediaType.TEXT_HTML_VALUE)
    public String mockCheckout(@RequestParam String token, @RequestParam String sign) {
        return onlinePaymentService.mockCheckoutHtml(token, sign);
    }

    /** 本地测试收银台确认支付（公开） */
    @PostMapping(value = "/mock/confirm", produces = MediaType.TEXT_HTML_VALUE)
    public String mockConfirm(@RequestParam String token, @RequestParam String sign) {
        return onlinePaymentService.mockConfirm(token, sign);
    }
}
