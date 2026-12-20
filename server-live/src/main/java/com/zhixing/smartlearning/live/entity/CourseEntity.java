package com.zhixing.smartlearning.live.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 课程实体（表 course，直播课程权限校验用）。 */
@Data
@TableName("course")
public class CourseEntity {

    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    private String title;

    private Long teacherId;

    /** 1-正常，0-下架 */
    private Integer status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
