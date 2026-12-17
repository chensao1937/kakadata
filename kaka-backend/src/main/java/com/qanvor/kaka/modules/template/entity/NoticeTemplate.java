package com.qanvor.kaka.modules.template.entity;

import com.mybatisflex.annotation.Table;
import com.qanvor.kaka.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Table("t_notice_template")
public class NoticeTemplate extends BaseEntity {

    private String code;

    private String name;

    /** SMS / EMAIL / SITE / TELEGRAM */
    private String channel;

    private String title;

    private String content;

    /** 可用变量，逗号分隔 */
    private String variables;

    /** ENABLE / DISABLE */
    private String status;
}
