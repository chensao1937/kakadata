package com.qanvor.kaka.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class LoginRequest {

    @NotBlank(message = "账号不能为空")
    private String account;

    @NotBlank(message = "密码不能为空")
    private String password;

    /** 人机验证挑战 ID（与 /auth/captcha 返回的 challengeId 一致） */
    @NotBlank(message = "请先完成人机验证")
    private String captchaId;

    /** 算术挑战答案 */
    @NotBlank(message = "请填写人机验证答案")
    @Pattern(regexp = "^[A-Za-z0-9]{1,6}$", message = "人机验证答案仅支持 6 位以内数字或字母")
    private String captchaAnswer;
}
