package com.qanvor.kaka.modules.shop.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ShopApplyRequest {

    @NotBlank(message = "店铺名称不能为空")
    private String shopName;

    @NotBlank(message = "联系人不能为空")
    private String contactName;

    @NotBlank(message = "联系电话不能为空")
    private String contactPhone;

    @NotBlank(message = "经营范围不能为空")
    private String businessScope;

    @NotBlank(message = "真实姓名不能为空")
    private String realName;

    @NotBlank(message = "身份证号不能为空")
    private String idCard;

    private String remark;

    /** 微信收款码访问路径 */
    private String wechatQr;

    /** 支付宝收款码访问路径 */
    private String alipayQr;
}
