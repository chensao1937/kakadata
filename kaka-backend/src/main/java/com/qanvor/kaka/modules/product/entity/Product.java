package com.qanvor.kaka.modules.product.entity;

import com.mybatisflex.annotation.Table;
import com.qanvor.kaka.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@Table("t_product")
public class Product extends BaseEntity {

    private Long categoryId;

    private Long merchantId;

    /** 商品分组 */
    private String groupName;

    private String name;

    private String description;

    /** 售价 */
    private BigDecimal price;

    /** 面值 */
    private BigDecimal faceValue;

    /** 冗余库存（与卡密待售数量保持一致） */
    private Integer stock;

    /** 交付类型：AUTO 自动发货 / MANUAL 人工处理 */
    private String deliverType;

    /** 上架状态：ON_SHELF / OFF_SHELF */
    private String status;

    /** 审核状态：PENDING / APPROVED / REJECTED */
    private String auditStatus;

    private String imageUrl;

    /** 外部购买链接，配置后商城点击购买跳转该链接 */
    private String externalLink;

    /** 数字产品 / 应用软件压缩包私有地址 */
    private String packageUrl;

    private Integer salesCount;
}
