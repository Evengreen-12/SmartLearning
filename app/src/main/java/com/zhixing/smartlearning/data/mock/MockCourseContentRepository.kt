package com.zhixing.smartlearning.data.mock

import com.zhixing.smartlearning.data.model.Chapter
import com.zhixing.smartlearning.data.model.CourseDetail
import com.zhixing.smartlearning.data.model.EnrollmentStatus
import com.zhixing.smartlearning.data.model.Lesson
import kotlinx.coroutines.delay

/**
 * 课程详情 / 章节 / 订阅状态的数据源（本地模拟）。
 *
 * 真实接入位置：
 * - GET /courses/{id}        -> [getCourseDetail]
 * - GET /courses/{id}/chapters -> [getChapters]
 * - GET enrollment status    -> [getEnrollmentStatus]
 * - POST enroll              -> [enroll]
 */
object MockCourseContentRepository {

    // 本次会话内通过「订阅」按钮新增的订阅（初始订阅状态取自课程卡片的 status）
    private val enrolledThisSession = mutableSetOf<String>()

    suspend fun getCourseDetail(courseId: String): CourseDetail {
        delay(400) // 模拟网络
        val course = MockCourseRepository.findCourse(courseId)
        return CourseDetail(
            id = courseId,
            title = course?.title ?: "课程 $courseId",
            coverUrl = course?.coverUrl,
            description = course?.description ?: "暂无课程简介。",
            teacher = course?.teacher ?: "未知教师",
            objectives = listOf(
                "理解课程的核心概念与知识框架",
                "掌握配套练习与实战方法",
                "形成可迁移的自主学习能力"
            ),
            difficulty = "入门到进阶 · 适合大多数同学"
        )
    }

    suspend fun getChapters(courseId: String): List<Chapter> {
        delay(400)
        return buildChapters(courseId)
    }

    suspend fun getEnrollmentStatus(courseId: String): EnrollmentStatus {
        delay(200)
        val subscribed = courseId in enrolledThisSession || MockCourseRepository.isSubscribed(courseId)
        return if (subscribed) EnrollmentStatus.SUBSCRIBED else EnrollmentStatus.NOT_SUBSCRIBED
    }

    suspend fun enroll(courseId: String): EnrollmentStatus {
        delay(600) // 模拟 POST enroll
        // 真实接口：POST enroll，失败时应抛出错误并由页面展示 Error
        enrolledThisSession.add(courseId)
        return EnrollmentStatus.SUBSCRIBED
    }

    private fun buildChapters(courseId: String): List<Chapter> {
        val chapterDefs = listOf(
            "第一章 课程导学" to listOf("1.1 课程介绍与学习路线", "1.2 环境准备", "1.3 快速上手"),
            "第二章 核心知识" to listOf("2.1 核心概念", "2.2 关键方法", "2.3 常见问题"),
            "第三章 实战巩固" to listOf("3.1 综合案例", "3.2 课后练习")
        )
        return chapterDefs.mapIndexed { ci, (title, lessonTitles) ->
            Chapter(
                id = "$courseId-c${ci + 1}",
                title = title,
                lessons = lessonTitles.mapIndexed { li, lessonTitle ->
                    Lesson(
                        id = "$courseId-c${ci + 1}-l${li + 1}",
                        title = lessonTitle,
                        durationSeconds = 480 + (ci * 3 + li) * 60
                    )
                }
            )
        }
    }
}
