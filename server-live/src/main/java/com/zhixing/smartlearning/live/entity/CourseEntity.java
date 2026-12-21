package com.zhixing.smartlearning.live.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 课程实体：直接复用认证后端（server-java）的 courses 表，避免出现两份课程数据。
 * 直播权限校验只关心 id / teacher_id / status。
 */
@Data
@TableName("courses")
public class CourseEntity {

    @TableId(value = "id", type = IdType.INPUT)
    private String id;

    private String title;

    private Long teacherId;

    /** draft / published / offline，与主后端一致 */
    private String status;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    /** 是否已发布：只有已发布课程允许开播与观看。 */
    public boolean isPublished() {
        return status != null && "published".equalsIgnoreCase(status);
    }
}
