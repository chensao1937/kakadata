package com.qanvor.kaka.modules.coin.entity;

import com.mybatisflex.annotation.Table;
import com.qanvor.kaka.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 卡币产品：用于链动小铺等外部渠道上货，兑换码按产品批量生成。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Table("t_coin_product")
public class CoinProduct extends BaseEntity {

    /** 产品名称 */
    private String name;

    /** 封面图地址 */
    private String cover;

    /** 外部售价 */
    private BigDecimal price;

    /** 每张兑换码可兑换卡币数 */
    private BigDecimal coinAmount;

    /** 备注 */
    private String remark;

    /** ENABLE / DISABLE */
    private String status;
}
