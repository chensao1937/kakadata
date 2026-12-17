package com.qanvor.kaka.modules.order.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/** 管理端确认线下收款请求：必须携带交易凭证，仅 ADMIN 可用。 */
@Data
public class AdminPayConfirmRequest {

    @NotBlank(message = "请上传或填写交易凭证")
    private String voucher;

    /** 可选：网关/线下交易流水号，留空时以订单号生成唯一流水号 */
    private String tradeNo;
}
