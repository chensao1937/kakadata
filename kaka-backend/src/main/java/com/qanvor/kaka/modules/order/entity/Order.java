package com.qanvor.kaka.modules.order.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.mybatisflex.annotation.Table;
import com.mybatisflex.annotation.Column;
import com.qanvor.kaka.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Table("t_order")
public class Order extends BaseEntity {

    private String orderNo;

    private Long buyerUserId;

    /** 游客标识（未登录下单） */
    private String guestId;

    /** 买家联系方式：邮箱 / QQ / 手机号，用于订单找回 */
    private String guestContact;

    private Long productId;

    /** 商品名称快照 */
    private String productName;

    private String deliverType;

    private Integer quantity;

    private BigDecimal unitPrice;

    private BigDecimal payAmount;

    private BigDecimal discountAmount;

    private String couponCode;

    /** PENDING_PAY 待支付 / WAIT_SELLER_CONFIRM 待卖家支付确认 / TO_SHIP 待发货 / SHIPPED 已发货 / COMPLETED 已完成 / REFUNDING 退款中 / REFUNDED 已退款 / CLOSED 已关闭 / ABNORMAL 异常 */
    private String status;

    /** 申请退款前状态，审核驳回时恢复；与订单终态解耦 */
    private String preRefundStatus;

    /** 邮件通知状态：NONE/PENDING/SENT/FAILED/DEAD，与订单终态分离 */
    private String mailStatus;

    /** 管理端确认线下收款时提交的交易凭证 */
    private String payVoucher;

    /** 是否允许买家申请退款，由服务端计算，不落库 */
    @Column(ignore = true)
    private Boolean refundable;

    /** 线下支付码（6 位数字，买家转账时填写） */
    private String paymentCode;

    /** 商品压缩包下载地址（仅购买用户可访问） */
    private String downloadUrl;

    /** 邮件确认令牌，不对外返回 */
    @JsonIgnore
    private String payConfirmToken;

    private String payChannel;

    private String tradeNo;

    private BigDecimal payAmountCallback;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime payTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime deliverTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime finishTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime expireTime;

    private String remark;

    /** 发货内容快照（卡密串 / 人工备注） */
    private String deliveredContent;
}
