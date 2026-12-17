package com.qanvor.kaka.modules.order.mapper;

import com.mybatisflex.core.BaseMapper;
import com.qanvor.kaka.modules.order.entity.OrderItem;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface OrderItemMapper extends BaseMapper<OrderItem> {
}
