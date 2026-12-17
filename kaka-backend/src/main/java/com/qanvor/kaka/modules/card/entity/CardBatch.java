package com.qanvor.kaka.modules.card.entity;

import com.mybatisflex.annotation.Table;
import com.qanvor.kaka.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Table("t_card_batch")
public class CardBatch extends BaseEntity {

    private Long productId;

    private Long merchantId;

    /** 批次号 */
    private String batchNo;

    private Long importUserId;

    private Integer cardCount;

    private String remark;
}
