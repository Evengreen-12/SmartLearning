package com.zhixing.smartlearning.data.mock

import com.zhixing.smartlearning.data.model.MyCourseItem
import com.zhixing.smartlearning.data.model.MyCourseStatus
import kotlinx.coroutines.delay

/**
 * 学生端「我的课程」数据源（本地假数据）。
 * 真实接入后替换为 GET /me/courses（含学习状态、进度、最近学习记录）。
 */
object MockMyCoursesRepository {

    private data class MockMyCourseSeed(
        val courseId: String,
        val status: MyCourseStatus,
        val progress: Float,
        val lastStudyText: String
    )

    private val seeds = listOf(
        MockMyCourseSeed(
            courseId = "course-1001",
            status = MyCourseStatus.LEARNING,
            progress = 0.22f,
            lastStudyText = "刚刚学习 1.2 环境准备"
        ),
        MockMyCourseSeed(
            courseId = "course-1003",
            status = MyCourseStatus.LEARNING,
            progress = 0.65f,
            lastStudyText = "今天学习 2.3 常见问题"
        ),
        MockMyCourseSeed(
            courseId = "course-1005",
            status = MyCourseStatus.LEARNING,
            progress = 0.40f,
            lastStudyText = "昨天学习 高频词汇精讲"
        ),
        MockMyCourseSeed(
            courseId = "course-1009",
            status = MyCourseStatus.LEARNING,
            progress = 0.80f,
            lastStudyText = "2 天前学习 真题解析"
        ),
        MockMyCourseSeed(
            courseId = "course-1007",
            status = MyCourseStatus.COMPLETED,
            progress = 1.0f,
            lastStudyText = "上周完成课程学习"
        ),
        MockMyCourseSeed(
            courseId = "course-1014",
            status = MyCourseStatus.LEARNING,
            progress = 0.15f,
            lastStudyText = "3 天前学习 1.1 听力入门"
        )
    )

    suspend fun getMyCourses(): List<MyCourseItem> {
        delay(350)
        return seeds.mapNotNull { seed ->
            val course = MockCourseRepository.findCourse(seed.courseId) ?: return@mapNotNull null
            MyCourseItem(
                course = course,
                status = seed.status,
                progress = seed.progress,
                lastStudyText = seed.lastStudyText
            )
        }
    }
}
