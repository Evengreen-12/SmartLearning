package com.zhixing.smartlearning.navigation

import android.net.Uri

/**
 * 教师端路由定义。
 *
 * 前端隐藏无权入口只做体验控制；教师管理相关的数据与操作
 * 必须由后端校验教师角色与资源归属，前端不可作为权限依据。
 *
 * 详情页统一使用稳定资源 ID 作为路径参数，禁止使用列表下标。
 */
sealed class TeacherDestination(val route: String) {
    data object Workbench : TeacherDestination("teacher/workbench")
    data object Courses : TeacherDestination("teacher/courses")
    data object Teaching : TeacherDestination("teacher/teaching")
    data object Profile : TeacherDestination("teacher/profile")

    /** 章节管理：路径参数为稳定课程 ID（{courseId}） */
    data object CourseManageDetail : TeacherDestination("teacher/course/{courseId}") {
        fun createRoute(courseId: String): String = "teacher/course/${Uri.encode(courseId)}"
    }

    /** 资料管理：课程 + 章节 + 课时 */
    data object MaterialManage : TeacherDestination(
        "teacher/course/{courseId}/chapter/{chapterId}/lesson/{lessonId}/materials"
    ) {
        fun createRoute(courseId: String, chapterId: String, lessonId: String): String =
            "teacher/course/${Uri.encode(courseId)}/chapter/${Uri.encode(chapterId)}/lesson/${Uri.encode(lessonId)}/materials"
    }

    /** 题库管理 */
    data object QuestionBank : TeacherDestination("teacher/questions")

    /** 考试管理 */
    data object ExamManage : TeacherDestination("teacher/exams")

    /** 学生学习情况 */
    data object StudentProgress : TeacherDestination("teacher/students")

    /** 直播管理 */
    data object LiveManage : TeacherDestination("teacher/live")

    /** 直播开播页：稳定 liveId */
    data object LiveStart : TeacherDestination("teacher/live/{liveId}/start") {
        fun createRoute(liveId: String): String =
            "teacher/live/${Uri.encode(liveId)}/start"
    }

    /** 讨论管理 */
    data object DiscussionManage : TeacherDestination("teacher/discussions")

/** 公告管理：教师发布 / 编辑 / 撤回公告 */
data object AnnouncementManage : TeacherDestination("teacher/announcements")

/** 课堂签到：发起、查看名单、删除 */
data object CheckinManage : TeacherDestination("teacher/checkins")

    companion object {
        const val ARG_COURSE_ID = "courseId"
        const val ARG_CHAPTER_ID = "chapterId"
        const val ARG_LESSON_ID = "lessonId"
        const val ARG_LIVE_ID = "liveId"
    }
}
