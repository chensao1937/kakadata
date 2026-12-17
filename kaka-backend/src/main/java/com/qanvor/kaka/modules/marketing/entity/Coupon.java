package com.qanvor.kaka.modules.marketing.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.mybatisflex.annotation.Table;
import com.qanvor.kaka.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Table("t_coupon")
public class Coupon extends BaseEntity {

    private String code;

    private String name;

    /** AMOUNT_OFF 满减 / PERCENT_OFF 折扣 */
    private String type;

    /** 满减金额或折扣比例（0-100） */
    private BigDecimal value;

    private BigDecimal minAmount;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime validStart;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime validEnd;

    private Integer totalCount;

    private Integer usedCount;

    /** ENABLE / DISABLE */
    private String status;

    /** 适用范围：ALL / 商品分类ID */
    private String scope;

    /** 所属商户；为空表示平台券 */
    private Long merchantId;
}
