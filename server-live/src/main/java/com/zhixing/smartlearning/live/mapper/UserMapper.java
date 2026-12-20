package com.zhixing.smartlearning.live.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhixing.smartlearning.live.entity.UserEntity;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserMapper extends BaseMapper<UserEntity> {
}
