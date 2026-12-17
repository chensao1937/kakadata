package com.qanvor.kaka.modules.order.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 游客订单找回专用视图。
 * 严禁包含 deliveredContent / paymentCode / downloadUrl / buyerUserId / guestContact 等敏感字段。
 */
@Data
public class GuestOrderView {

    private String orderNo;

    private String productName;

    private String deliverType;

    private Integer quantity;

    private BigDecimal payAmount;

    private String status;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime payTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime deliverTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime expireTime;
}
