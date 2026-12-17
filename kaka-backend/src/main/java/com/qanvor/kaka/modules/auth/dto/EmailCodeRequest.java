package com.qanvor.kaka.modules.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class EmailCodeRequest {

    @NotBlank(message = "邮箱不能为空")
    @Email(message = "邮箱格式不正确")
    private String email;

    /** REGISTER 注册 / RESET_PASSWORD 重置密码 */
    private String scene = "REGISTER";
}
