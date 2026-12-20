package com.zhixing.smartlearning.live.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhixing.smartlearning.live.common.ApiException;
import com.zhixing.smartlearning.live.entity.CourseEntity;
import com.zhixing.smartlearning.live.entity.CourseEnrollmentEntity;
import com.zhixing.smartlearning.live.entity.LiveRoom;
import com.zhixing.smartlearning.live.mapper.CourseEnrollmentMapper;
import com.zhixing.smartlearning.live.mapper.CourseMapper;
import com.zhixing.smartlearning.live.security.AuthUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Objects;

/**
 * 课程权限校验：
 * - 教师只能为自己名下课程创建直播间/发起直播；
 * - 学生只能观看自己已订阅课程对应的直播间。
 */
@Service
@RequiredArgsConstructor
public class CoursePermissionService {

    private final CourseMapper courseMapper;
    private final CourseEnrollmentMapper courseEnrollmentMapper;

    /** 创建直播间前校验：当前教师必须是该课程的授课教师。 */
    public CourseEntity requireTeacherOwnsCourse(AuthUser user, String courseId) {
        if (user == null || !user.isTeacher()) {
            throw ApiException.forbidden("仅教师可以创建直播间");
        }
        CourseEntity course = courseMapper.selectById(courseId);
        if (course == null) {
            throw ApiException.notFound("课程不存在");
        }
        if (!Objects.equals(course.getTeacherId(), user.id())) {
            throw ApiException.forbidden("无权操作该课程");
        }
        if (course.getStatus() != null && course.getStatus() == 0) {
            throw ApiException.forbidden("课程已下架，无法创建直播间");
        }
        return course;
    }

    /** 读取直播间信息 / 生成 Token 前校验当前用户是否可以访问该直播间。 */
    public CourseEntity requireRoomAccess(AuthUser user, LiveRoom room) {
        if (user == null) {
            throw ApiException.unauthorized(40101, "请先登录");
        }
        CourseEntity course = courseMapper.selectById(room.getCourseId());
        if (user.isTeacher()) {
            boolean isOwner = Objects.equals(room.getTeacherId(), user.id())
                    && course != null
                    && Objects.equals(course.getTeacherId(), user.id());
            if (!isOwner) {
                throw ApiException.forbidden("无权访问该直播间");
            }
            return course;
        }
        if (user.isStudent()) {
            if (course == null) {
                throw ApiException.notFound("课程不存在");
            }
            if (!isEnrolledStudent(user.id(), room.getCourseId())) {
                throw ApiException.forbidden("你尚未订阅该课程，无法访问该直播");
            }
            return course;
        }
        throw ApiException.forbidden("无权访问该直播间");
    }

    public boolean isEnrolledStudent(Long studentId, String courseId) {
        Long count = courseEnrollmentMapper.selectCount(
                new LambdaQueryWrapper<CourseEnrollmentEntity>()
                        .eq(CourseEnrollmentEntity::getCourseId, courseId)
                        .eq(CourseEnrollmentEntity::getStudentId, studentId)
                        .eq(CourseEnrollmentEntity::getStatus, 1)
        );
        return count != null && count > 0;
    }

    /** 查询学生有效订阅的全部课程ID（用于直播列表权限过滤）。 */
    public java.util.List<String> enrolledCourseIds(Long studentId) {
        return courseEnrollmentMapper.selectList(
                        new LambdaQueryWrapper<CourseEnrollmentEntity>()
                                .eq(CourseEnrollmentEntity::getStudentId, studentId)
                                .eq(CourseEnrollmentEntity::getStatus, 1)
                ).stream()
                .map(CourseEnrollmentEntity::getCourseId)
                .distinct()
                .toList();
    }
}
