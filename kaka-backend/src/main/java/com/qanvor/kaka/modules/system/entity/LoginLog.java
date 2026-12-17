package com.qanvor.kaka.modules.system.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.mybatisflex.annotation.Table;
import com.qanvor.kaka.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@Table("t_login_log")
public class LoginLog extends BaseEntity {

    private Long userId;

    private String account;

    private String role;

    private String ip;

    private String userAgent;

    /** SUCCESS / FAIL */
    private String status;

    private String reason;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime loginTime;
}
