package com.qanvor.kaka.modules.settle.entity;

import com.mybatisflex.annotation.Table;
import com.qanvor.kaka.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@Table("t_wallet_flow")
public class WalletFlow extends BaseEntity {

    private Long userId;

    private Long orderId;

    /** RECHARGE 充值 / ORDER_IN 订单收入 / ORDER_OUT 订单支出 / REFUND 退款 / COMMISSION 佣金 / WITHDRAW 提现 / COIN_REDEEM 卡币兑换 / COIN_PAY 卡币支付 / COIN_REFUND 卡币退款 */
    private String type;

    private BigDecimal amount;

    private BigDecimal balanceAfter;

    private String bizNo;

    private String remark;
}
