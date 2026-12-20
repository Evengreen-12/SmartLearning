package com.zhixing.smartlearning.live.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/** 用户实体（复用认证后端 users 表，仅读取鉴权所需字段）。 */
@Data
@TableName("users")
public class UserEntity {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String username;

    private String displayName;

    private String email;

    /** student / teacher */
    private String role;

    @TableField("is_active")
    private Boolean active;
}
