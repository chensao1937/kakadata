package com.qanvor.kaka.modules.consent.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class ConsentRequest {

    @NotBlank(message = "隐私政策版本不能为空")
    private String policyVersion;

    @NotBlank(message = "同意场景不能为空")
    private String scene;

    private Boolean agreed = Boolean.TRUE;

    /** 未登录时用于关联账号的邮箱/手机号（注册前同意场景） */
    private String identifier;
}
