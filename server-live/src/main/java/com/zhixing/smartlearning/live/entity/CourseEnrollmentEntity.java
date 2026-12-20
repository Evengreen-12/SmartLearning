package com.zhixing.smartlearning.live.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 课程订阅关系实体（表 course_enrollment，学生观看直播权限校验用）。 */
@Data
@TableName("course_enrollment")
public class CourseEnrollmentEntity {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String courseId;

    private Long studentId;

    /** 1-有效，0-已取消 */
    private Integer status;

    private LocalDateTime createTime;
}
