package com.qanvor.kaka.modules.coin.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class CoinCodeGenerateRequest {

    /** 关联卡币产品 ID */
    private Long productId;

    /** 每张兑换码可兑换的卡币数量；已关联产品时以产品配置为准 */
    private BigDecimal coinAmount;

    /** 生成张数，1-1000 */
    private Integer count;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime expireTime;

    private String remark;
}
