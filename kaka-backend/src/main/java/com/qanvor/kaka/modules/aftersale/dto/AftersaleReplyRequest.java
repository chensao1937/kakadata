package com.qanvor.kaka.modules.aftersale.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/** 管理端回复工单白名单 DTO：工单号/处理时间不接受客户端输入。 */
@Data
public class AftersaleReplyRequest {

    @NotBlank(message = "回复内容不能为空")
    private String reply;

    private Boolean resolved;
}
