package com.zhixing.smartlearning.live.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 课程订阅关系：复用认证后端的 course_enrollments 表（存在记录即视为有效订阅），
 * 与 server-java 的选课/订阅数据同源，避免直播权限与课程权限不一致。
 */
@Data
@TableName("course_enrollments")
public class CourseEnrollmentEntity {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String courseId;

    private Long studentId;

    private LocalDateTime enrolledAt;
}
