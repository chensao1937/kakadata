package com.qanvor.kaka.modules.system.entity;

import com.mybatisflex.annotation.Table;
import com.qanvor.kaka.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Table("t_operation_log")
public class OperationLog extends BaseEntity {

    private Long userId;

    private String action;

    private String target;

    private String detail;

    private String ip;
}
