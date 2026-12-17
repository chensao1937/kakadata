package com.qanvor.kaka.modules.settle.entity;

import com.mybatisflex.annotation.Table;
import com.qanvor.kaka.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * R-14：服务端钱包账户。可用余额与冻结余额均由服务端记账，客户端不能直接修改。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Table("t_wallet_account")
public class WalletAccount extends BaseEntity {

    private Long userId;

    /** 可用余额 */
    private BigDecimal availableAmount;

    /** 提现申请冻结中的金额 */
    private BigDecimal frozenAmount;

    /** 累计收入（只增不减，便于对账） */
    private BigDecimal totalAmount;

    /** 卡币余额（1 卡币对标 1 积分，与可提现余额隔离） */
    private BigDecimal coinAmount;
}
