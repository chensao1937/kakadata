package com.qanvor.kaka.modules.channel.entity;

import com.mybatisflex.annotation.Table;
import com.qanvor.kaka.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Table("t_payment_channel")
public class PaymentChannel extends BaseEntity {

    /** 通道编码，如 ALIPAY / WECHAT / USDT */
    private String code;

    private String name;

    /** 通道类型：ALIPAY / WECHAT / USDT / OTHER */
    private String type;

    private String gatewayUrl;

    private String appId;

    private String appKey;

    private String merchantNo;

    /** 扩展配置 JSON */
    private String configJson;

    /** ENABLE / DISABLE */
    private String status;

    private Integer sort;
}
