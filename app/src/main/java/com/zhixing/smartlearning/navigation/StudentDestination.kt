package com.zhixing.smartlearning.navigation

import android.net.Uri

/**
 * 学生端路由定义。
 *
 * 详情页统一使用稳定资源 ID 作为路径参数（如 courseId），
 * 禁止把列表下标当作页面参数，避免数据顺序变化导致详情错位。
 */
sealed class StudentDestination(val route: String) {
    data object Home : StudentDestination("student/home")
    data object Courses : StudentDestination("student/courses")
    data object Study : StudentDestination("student/study")
    data object Profile : StudentDestination("student/profile")

    /** 课程详情：路径参数为稳定课程 ID（{courseId}） */
    data object CourseDetail : StudentDestination("student/course/{courseId}") {
        fun createRoute(courseId: String): String = "student/course/${Uri.encode(courseId)}"
    }

    /** 视频学习页：稳定 courseId + lessonId */
    data object VideoLesson : StudentDestination("student/course/{courseId}/lesson/{lessonId}") {
        fun createRoute(courseId: String, lessonId: String): String =
            "student/course/${Uri.encode(courseId)}/lesson/${Uri.encode(lessonId)}"
    }

    /** 课程更多页：讨论 / 作业 / 考试 */
    data object CourseMore : StudentDestination("student/course/{courseId}/more") {
        fun createRoute(courseId: String): String =
            "student/course/${Uri.encode(courseId)}/more"
    }

    /** 课程讨论列表 */
    data object Discussion : StudentDestination("student/course/{courseId}/discussion") {
        fun createRoute(courseId: String): String =
            "student/course/${Uri.encode(courseId)}/discussion"
    }

    /** 帖子详情：稳定 courseId + discussionId */
    data object DiscussionDetail : StudentDestination("student/course/{courseId}/discussion/{discussionId}") {
        fun createRoute(courseId: String, discussionId: String): String =
            "student/course/${Uri.encode(courseId)}/discussion/${Uri.encode(discussionId)}"
    }

    /** AI 课程助教 */
    data object AiAssistant : StudentDestination("student/course/{courseId}/ai") {
        fun createRoute(courseId: String): String =
            "student/course/${Uri.encode(courseId)}/ai"
    }

    /** 学习待办列表页 */
    data object TodoList : StudentDestination("student/todos")

    /** 待办详情：路径参数为稳定任务 ID（{taskId}） */
    data object TaskDetail : StudentDestination("student/todo/{taskId}") {
        fun createRoute(taskId: String): String =
            "student/todo/${Uri.encode(taskId)}"
    }

    /** 公告列表页 */
    data object AnnouncementList : StudentDestination("student/announcements")

    /** 公告详情：路径参数为稳定公告 ID（{announcementId}） */
    data object AnnouncementDetail : StudentDestination("student/announcements/{announcementId}") {
        fun createRoute(announcementId: String): String =
            "student/announcements/${Uri.encode(announcementId)}"
    }

    /** 个人资料编辑 */
    data object ProfileEdit : StudentDestination("student/profile/edit")

    /** 个人学习资产（收藏 / 笔记 / 我的帖子），路径参数为默认 Tab 下标 */
    data object LearningAssets : StudentDestination("student/profile/assets/{tab}") {
        fun createRoute(tab: Int): String = "student/profile/assets/$tab"
    }

    /** 个人帖子详情 */
    data object AssetPostDetail : StudentDestination("student/profile/asset-post/{postId}") {
        fun createRoute(postId: String): String =
            "student/profile/asset-post/${Uri.encode(postId)}"
    }

    /** 设置与账号安全 */
    data object Settings : StudentDestination("student/profile/settings")

    /** 购买记录（订单列表） */
    data object Orders : StudentDestination("student/profile/orders")

    /** 种草笔记详情 */
    data object NoteDetail : StudentDestination("student/notes/{noteId}") {
        fun createRoute(noteId: String): String =
            "student/notes/${Uri.encode(noteId)}"
    }

    /** 发布学习种草笔记 */
    data object NotePublish : StudentDestination("student/notes/publish")

    /** 学情总览（S28） */
    data object AnalyticsOverview : StudentDestination("student/analytics")

    /** 学习足迹与时长统计（S29） */
    data object LearningFootprint : StudentDestination("student/analytics/footprint")

    /** 单门课程学情（S30） */
    data object CourseAnalytics : StudentDestination("student/analytics/course/{courseId}") {
        fun createRoute(courseId: String): String =
            "student/analytics/course/${Uri.encode(courseId)}"
    }

    /** 学习中心：在线考试列表 */
    data object StudyExams : StudentDestination("student/study/exams")

    /** 我的课程（从学习中心进入） */
    data object MyCourses : StudentDestination("student/study/my-courses")

    /** 考前确认页：须知、总分、时长、重考剩余次数 */
    data object StudyExamIntro : StudentDestination("student/study/exams/intro/{examId}") {
        fun createRoute(examId: String): String =
            "student/study/exams/intro/${Uri.encode(examId)}"
    }

    /** 在线考试答题：稳定 examId */
    data object StudyExamTaking : StudentDestination("student/study/exams/taking/{examId}") {
        fun createRoute(examId: String): String =
            "student/study/exams/taking/${Uri.encode(examId)}"
    }

    /** 成绩详情报告：逐题解析与得分 */
    data object StudyExamResult : StudentDestination("student/study/exam-results/{attemptId}") {
        fun createRoute(attemptId: String): String =
            "student/study/exam-results/${Uri.encode(attemptId)}"
    }

    /** 成绩中心 */
    data object StudyScores : StudentDestination("student/study/scores")

    /** 错题中心 */
    data object StudyWrongAnswers : StudentDestination("student/study/wrong-answers")

    /** 直播课堂 */
    data object StudyLive : StudentDestination("student/study/live")

/** 课堂签到：查看场次并签到 */
data object Checkins : StudentDestination("student/study/checkins")

    /** 直播观看页：稳定 liveId */
    data object LiveWatch : StudentDestination("student/live/{liveId}") {
        fun createRoute(liveId: String): String =
            "student/live/${Uri.encode(liveId)}"
    }

    companion object {
        const val ARG_COURSE_ID = "courseId"
        const val ARG_LESSON_ID = "lessonId"
        const val ARG_DISCUSSION_ID = "discussionId"
        const val ARG_TASK_ID = "taskId"
        const val ARG_ANNOUNCEMENT_ID = "announcementId"
        const val ARG_ASSET_TAB = "tab"
        const val ARG_POST_ID = "postId"
        const val ARG_EXAM_ID = "examId"
        const val ARG_ATTEMPT_ID = "attemptId"
        const val ARG_LIVE_ID = "liveId"
    }
}
