package com.qanvor.kaka.modules.aftersale.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Table;
import com.qanvor.kaka.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Table("t_aftersale_ticket")
public class AftersaleTicket extends BaseEntity {

    /** 工单号 */
    private String ticketNo;

    private Long orderId;

    /** 关联订单号，仅用于列表展示 */
    @Column(ignore = true)
    private String orderNo;

    private Long userId;

    /** 类型：REFUND 退款 / REISSUE 补发 / OTHER 其他 */
    private String type;

    private String reason;

    private String images;

    /** PENDING 待处理 / PROCESSING 处理中 / RESOLVED 已解决 / CLOSED 已关闭 */
    private String status;

    private String reply;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime handleTime;
}
