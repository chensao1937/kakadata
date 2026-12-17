package com.qanvor.kaka.modules.product.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class ProductSaveRequest {

    private Long id;

    @NotNull(message = "分类不能为空")
    private Long categoryId;

    private String groupName;

    @NotBlank(message = "商品名称不能为空")
    private String name;

    private String description;

    @NotNull(message = "售价不能为空")
    private BigDecimal price;

    private BigDecimal faceValue;

    /** 交付类型：AUTO / MANUAL */
    private String deliverType;

    private String imageUrl;

    /** 外部购买链接 */
    private String externalLink;

    /** 数字产品 / 应用软件压缩包私有地址 */
    private String packageUrl;
}
