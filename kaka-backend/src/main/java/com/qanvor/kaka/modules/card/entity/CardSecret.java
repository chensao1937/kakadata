package com.qanvor.kaka.modules.card.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Table;
import com.qanvor.kaka.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Table("t_card_secret")
public class CardSecret extends BaseEntity {

    private Long batchId;

    private Long productId;

    /** 卡密密文（AES 加密后 Base64），禁止明文落库 */
    private String cardCipher;

    /** 状态：UNSOLD 待售 / SOLD 已售 / USED 已使用 / FROZEN 冻结 / VOID 作废 / REFUND_RECOVERED 退款回收 */
    private String status;

    private Long orderId;

    /** 关联订单号，仅用于列表展示 */
    @Column(ignore = true)
    private String orderNo;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime soldTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime usedTime;
}
