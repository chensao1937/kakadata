package com.qanvor.kaka.modules.aftersale.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * R-13：售后工单创建白名单 DTO。
 * 客户端只能提交订单、类型、原因、凭证图；reply/handleTime/ticketNo/status/userId 全部由服务端生成。
 */
@Data
public class CreateAftersaleTicketRequest {

    @NotNull(message = "订单不能为空")
    private Long orderId;

    @NotBlank(message = "工单类型不能为空")
    private String type;

    private String reason;

    private String images;

    /** 游客订单找回联系方式，仅用于校验订单归属，不落工单表 */
    private String contact;
}
