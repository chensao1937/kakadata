package com.qanvor.kaka.modules.shop.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.mybatisflex.annotation.Table;
import com.qanvor.kaka.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Table("t_shop_application")
public class ShopApplication extends BaseEntity {

    private Long userId;

    /** 店铺名称 */
    private String shopName;

    /** 联系人 */
    private String contactName;

    /** 联系电话 */
    private String contactPhone;

    /** 经营范围 */
    private String businessScope;

    /** 补充说明 */
    private String remark;

    /** 真实姓名（加密存储） */
    private String realName;

    /** 身份证号（加密存储，对外脱敏） */
    private String idCard;

    /** 微信收款码访问路径 */
    private String wechatQr;

    /** 支付宝收款码访问路径 */
    private String alipayQr;

    /** PENDING 待审核 / APPROVED 已通过 / REJECTED 已拒绝 */
    private String status;

    /** 拒绝原因 */
    private String rejectReason;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime auditTime;
}
