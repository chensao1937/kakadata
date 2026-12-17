package com.qanvor.kaka.modules.consent.entity;

import com.mybatisflex.annotation.Table;
import com.qanvor.kaka.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 隐私政策/敏感信息单独同意记录。
 * 注意：需在数据库新增 t_consent 表，SQL 由数据库组负责，参见交付说明。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@Table("t_consent")
public class Consent extends BaseEntity {

    private Long userId;

    /** 未登录场景（如注册前）用于关联用户的邮箱/手机号标识 */
    private String identifier;

    /** 同意的隐私政策版本 */
    private String policyVersion;

    /** 同意场景：REGISTER / REALNAME / PII_EXPORT 等 */
    private String scene;

    /** 是否同意；false 表示拒绝 */
    private Boolean agreed;

    /** 同意时间 */
    private LocalDateTime consentTime;
}
