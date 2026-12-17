package com.qanvor.kaka.modules.order.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CreateOrderRequest {

    @NotNull(message = "商品不能为空")
    private Long productId;

    @NotNull(message = "购买数量不能为空")
    private Integer quantity;

    private String couponCode;

    /** 买家联系方式（邮箱 / QQ / 手机号），游客下单必填 */
    private String contact;

    private String remark;
}
