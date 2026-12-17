package com.qanvor.kaka.modules.order.dto;

import lombok.Data;

import java.math.BigDecimal;

/** 卖家确认页所需的最小信息：不含支付码原文、令牌、联系方式。 */
@Data
public class OfflineConfirmInfoView {

    private String orderNo;

    private String productName;

    private BigDecimal payAmount;

    private String payChannel;

    private String status;
}
