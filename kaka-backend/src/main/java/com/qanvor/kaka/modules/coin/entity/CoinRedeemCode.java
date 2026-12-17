package com.qanvor.kaka.modules.coin.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Table;
import com.qanvor.kaka.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 卡币兑换码：由链动小铺等外部渠道发放，服务端一次性核销。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Table("t_coin_redeem_code")
public class CoinRedeemCode extends BaseEntity {

    /** 关联卡币产品 ID */
    private Long productId;

    /** 卡币产品名称快照 */
    private String productName;

    private String code;

    /** 可兑换卡币数量 */
    private BigDecimal coinAmount;

    /** 可兑换次数 */
    private Integer totalCount;

    /** 已兑换次数 */
    private Integer usedCount;

    /** 是否已兑换（usedCount > 0），由查询结果派生，不落库 */
    @Column(ignore = true)
    private Boolean redeemed;

    /** ENABLE / DISABLE */
    private String status;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime expireTime;

    private String remark;
}
