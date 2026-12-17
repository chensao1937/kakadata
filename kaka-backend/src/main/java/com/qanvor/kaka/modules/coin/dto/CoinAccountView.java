package com.qanvor.kaka.modules.coin.dto;

import com.qanvor.kaka.common.PageResult;
import com.qanvor.kaka.modules.settle.entity.WalletFlow;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class CoinAccountView {

    private BigDecimal coinAmount;
    private BigDecimal availableAmount;
    private BigDecimal frozenAmount;
    private BigDecimal totalAmount;

    /** 累计兑换获得的卡币 */
    private BigDecimal coinInTotal;

    /** 累计消费的卡币（正数展示） */
    private BigDecimal coinOutTotal;

    private List<WalletFlow> flows;

    /** 卡币明细分页信息 */
    private PageResult<WalletFlow> flowPage;
}
