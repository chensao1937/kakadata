package com.qanvor.kaka.modules.product.entity;

import com.mybatisflex.annotation.Table;
import com.qanvor.kaka.common.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@Table("t_category")
public class Category extends BaseEntity {

    private String name;

    private Long parentId;

    private Integer sort;

    /** 状态：ENABLE / DISABLE */
    private String status;
}
