package com.qanvor.kaka.modules.auth.entity;

import com.mybatisflex.annotation.Table;
import com.qanvor.kaka.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Table("t_user")
public class User extends BaseEntity {

    /** 登录账号 */
    private String account;

    /** BCrypt 密码哈希 */
    private String passwordHash;

    private String nickname;

    private String phone;

    private String email;

    /** 角色：ADMIN 平台管理员 / MERCHANT 商户 / BUYER 买家 */
    private String role;

    /** 实名主体名称 */
    private String realName;

    /** 身份证号（加密存储） */
    private String idCard;

    /** 状态：ENABLE / DISABLE */
    private String status;

    /** 关联商户 ID（商户角色使用） */
    private Long merchantId;

    /** 绑定的访客订单标识 */
    private Long bindGuestId;

    /**
     * Token 版本号：用于强制下线/改密后使旧 token 失效。
     * 注意：需在 t_user 表增加 token_version 列（INT DEFAULT 0），SQL 由数据库组负责。
     */
    private Integer tokenVersion;
}
