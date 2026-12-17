package com.qanvor.kaka.modules.marketing.entity;

import com.mybatisflex.annotation.Table;
import com.qanvor.kaka.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@Table("t_coupon_usage")
public class CouponUsage extends BaseEntity {

    private Long couponId;

    private Long orderId;

    private Long userId;

    private BigDecimal discountAmount;
}
