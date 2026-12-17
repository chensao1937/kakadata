package com.qanvor.kaka.modules.order.entity;

import com.mybatisflex.annotation.Table;
import com.qanvor.kaka.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Table("t_order_item")
public class OrderItem extends BaseEntity {

    private Long orderId;

    private Long productId;

    private Long cardSecretId;

    /** 发货内容快照 */
    private String deliverContent;

    private Integer quantity;
}
