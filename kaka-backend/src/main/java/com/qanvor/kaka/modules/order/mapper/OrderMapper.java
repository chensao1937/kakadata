package com.qanvor.kaka.modules.order.mapper;

import com.mybatisflex.core.BaseMapper;
import com.qanvor.kaka.modules.order.entity.Order;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface OrderMapper extends BaseMapper<Order> {
}
