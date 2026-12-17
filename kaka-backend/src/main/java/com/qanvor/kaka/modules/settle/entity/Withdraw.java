package com.qanvor.kaka.modules.settle.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.mybatisflex.annotation.Table;
import com.qanvor.kaka.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Table("t_withdraw")
public class Withdraw extends BaseEntity {

    private Long userId;

    private BigDecimal amount;

    /** PENDING 待审核 / APPROVED 已通过 / REJECTED 已驳回 / PAID 已打款 */
    private String status;

    /** 收款账户信息 JSON */
    private String accountInfo;

    private String remark;

    private String tradeNo;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime applyTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime auditTime;
}
