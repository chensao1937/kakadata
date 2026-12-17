package com.qanvor.kaka.modules.order.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/** 线下支付确认信息查询（POST，避免支付码出现在 URL/日志中）。 */
@Data
public class OfflineInfoRequest {

    @NotBlank(message = "支付码不能为空")
    private String paymentCode;

    @NotBlank(message = "确认令牌不能为空")
    private String token;
}
