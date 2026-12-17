package com.qanvor.kaka.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class ProfileUpdateRequest {

    @NotBlank(message = "昵称不能为空")
    private String nickname;

    @NotBlank(message = "手机号不能为空")
    @Pattern(regexp = "^1[3-9]\\d{9}$", message = "手机号格式不正确")
    private String phone;

    /** 仅在用户尚未实名时允许写入 */
    private String realName;

    /** 仅在用户尚未登记身份证号时允许写入，保存时加密 */
    @ChinaIdCard
    private String idCard;
}
