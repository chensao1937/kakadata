package com.qanvor.kaka.modules.system.entity;

import com.mybatisflex.annotation.Table;
import com.qanvor.kaka.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 系统配置宽表：系统配置页面的每个表单项对应一个独立字段。 */
@Data
@EqualsAndHashCode(callSuper = true)
@Table("t_system_config")
public class SystemConfig extends BaseEntity {

    private String systemName;

    private String siteName;

    private String logo;

    private String siteLogo;

    private String themeStyle;

    private String primaryColor;

    private Boolean onlinePaymentEnabled;

    private Boolean fundPoolEnabled;

    private Boolean coinPayEnabled;

    private String coinPurchaseUrl;

    private Boolean allowShopApplication;

    private String servicePhone;

    private String complaintPhone;

    private String serviceEmail;

    private String icpNo;

    private String policeNo;

    private String wechatQr;

    private String miniProgramQr;
}
