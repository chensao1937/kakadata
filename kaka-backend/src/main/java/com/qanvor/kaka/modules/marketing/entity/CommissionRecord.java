package com.qanvor.kaka.modules.marketing.entity;

import com.mybatisflex.annotation.Table;
import com.qanvor.kaka.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@Table("t_commission_record")
public class CommissionRecord extends BaseEntity {

    private Long orderId;

    private Long userId;

    private Long parentId;

    private Integer level;

    private BigDecimal rate;

    private BigDecimal amount;

    /** PENDING 待结算 / SETTLED 已结算 / INVALID 已失效 */
    private String status;
}
