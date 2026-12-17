package com.qanvor.kaka.modules.product.mapper;

import com.mybatisflex.core.BaseMapper;
import com.qanvor.kaka.modules.product.entity.Product;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ProductMapper extends BaseMapper<Product> {
}
