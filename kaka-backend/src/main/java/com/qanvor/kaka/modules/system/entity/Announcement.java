package com.qanvor.kaka.modules.system.entity;

import com.mybatisflex.annotation.Table;
import com.qanvor.kaka.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Table("t_announcement")
public class Announcement extends BaseEntity {

    private String title;

    private String content;

    /** NOTICE 公告 / NEWS 资讯 */
    private String type;

    /** ENABLE / DISABLE */
    private String status;

    private Integer sort;
}
