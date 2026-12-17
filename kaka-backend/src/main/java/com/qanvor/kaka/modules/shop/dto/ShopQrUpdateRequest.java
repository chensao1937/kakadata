package com.qanvor.kaka.modules.shop.dto;

import lombok.Data;

@Data
public class ShopQrUpdateRequest {

    /** 微信收款码访问路径 */
    private String wechatQr;

    /** 支付宝收款码访问路径 */
    private String alipayQr;
}
