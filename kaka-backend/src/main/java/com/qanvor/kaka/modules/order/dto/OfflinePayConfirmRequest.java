package com.qanvor.kaka.modules.order.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class OfflinePayConfirmRequest {

    @NotBlank(message = "支付码不能为空")
    private String paymentCode;

    @NotBlank(message = "确认令牌不能为空")
    private String token;
}
