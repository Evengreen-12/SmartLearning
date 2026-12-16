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
    /** 教师端独立导航图在根导航中的入口 */
    data object Graph : TeacherDestination("teacher_graph")

    data object Workbench : TeacherDestination("teacher/workbench")
    data object Courses : TeacherDestination("teacher/courses")
    data object Teaching : TeacherDestination("teacher/teaching")
    data object Profile : TeacherDestination("teacher/profile")

    /** 课程管理详情：路径参数为稳定课程 ID（{courseId}） */
    data object CourseManageDetail : TeacherDestination("teacher/course/{courseId}") {
        fun createRoute(courseId: String): String = "teacher/course/${Uri.encode(courseId)}"
    }

    companion object {
        const val ARG_COURSE_ID = "courseId"
    }
}
