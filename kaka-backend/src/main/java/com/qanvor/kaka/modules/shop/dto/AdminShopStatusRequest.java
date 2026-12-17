package com.qanvor.kaka.modules.shop.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 管理员开启/关闭店铺请求。 */
@Data
public class AdminShopStatusRequest {

    @NotNull(message = "操作类型不能为空")
    private Boolean enabled;

    @NotBlank(message = "请填写操作原因")
    @Size(max = 500, message = "操作原因不能超过 500 字符")
    private String reason;
}
