package com.qanvor.kaka.modules.auth.mapper;

import com.mybatisflex.core.BaseMapper;
import com.qanvor.kaka.modules.auth.entity.User;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserMapper extends BaseMapper<User> {
}
