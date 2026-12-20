package com.zhixing.smartlearning.data.repository

import com.zhixing.smartlearning.data.model.Chapter
import com.zhixing.smartlearning.data.model.Course
import com.zhixing.smartlearning.data.model.CourseCategory
import com.zhixing.smartlearning.data.model.CourseDetail
import com.zhixing.smartlearning.data.model.CourseSort
import com.zhixing.smartlearning.data.model.EnrollmentStatus
import com.zhixing.smartlearning.data.model.LessonDetail
import com.zhixing.smartlearning.data.model.LessonProgress
import com.zhixing.smartlearning.data.model.MyCourseItem
import com.zhixing.smartlearning.data.model.MyCourseStatus
import com.zhixing.smartlearning.data.model.WatchSegment
import com.zhixing.smartlearning.data.remote.ProgressReportRequest
import com.zhixing.smartlearning.data.remote.StudentServiceLocator
import com.zhixing.smartlearning.data.remote.WatchSegmentDto
import com.zhixing.smartlearning.data.remote.apiCall
import com.zhixing.smartlearning.data.remote.toRemoteId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

/** 分页返回：当前页课程 + 是否还有下一页 */
data class CoursePage(
    val items: List<Course>,
    val hasMore: Boolean
)

/**
 * 课程广场数据源：分类、分页列表、推荐缓存。
 * 缓存用于详情/讨论页按稳定 ID 同步取课程标题，数据来源始终是服务端。
 */
object CourseRepository {

    const val PAGE_SIZE = 6
    const val ALL_CATEGORY_ID = "all"

    private val api get() = StudentServiceLocator.api

    private val _categories = MutableStateFlow(
        listOf(CourseCategory(ALL_CATEGORY_ID, "全部"))
    )
    val categories: StateFlow<List<CourseCategory>> = _categories.asStateFlow()

    private val courseCache = ConcurrentHashMap<String, Course>()

    /** 应用进入学生端后预取分类与课程，用于标题展示；失败不阻断页面加载。 */
    suspend fun prefetch() {
        runCatching { refreshCategories() }
        runCatching { loadAllCourses() }
    }

    suspend fun refreshCategories() {
        val dto = apiCall { api.courseCategories() }
        _categories.value = listOf(CourseCategory(ALL_CATEGORY_ID, "全部")) +
            dto.items.map { CourseCategory(it.id.toString(), it.name) }
    }

    suspend fun fetchCourses(
        keyword: String,
        categoryId: String,
        sort: CourseSort,
        page: Int,
        pageSize: Int = PAGE_SIZE
    ): CoursePage {
        val dto = apiCall {
            api.courses(
                keyword = keyword.trim().takeIf { it.isNotEmpty() },
                categoryId = categoryId.takeIf { it != ALL_CATEGORY_ID }?.toRemoteId(),
                sort = sort.wireValue,
                page = page,
                pageSize = pageSize
            )
        }
        val items = dto.items.map { it.toCourse() }
        items.forEach { courseCache[it.id] = it }
        return CoursePage(items = items, hasMore = dto.hasMore)
    }

    fun findCourse(courseId: String): Course? = courseCache[courseId]

    fun remember(course: Course) {
        courseCache[course.id] = course
    }

    private suspend fun loadAllCourses() {
        var page = 1
        while (page <= PREFETCH_MAX_PAGES) {
            val result = fetchCourses(
                keyword = "",
                categoryId = ALL_CATEGORY_ID,
                sort = CourseSort.HOT,
                page = page,
                pageSize = PREFETCH_PAGE_SIZE
            )
            if (!result.hasMore) break
            page++
        }
    }

    private const val PREFETCH_PAGE_SIZE = 50
    private const val PREFETCH_MAX_PAGES = 6
}

/** 课程详情 / 章节 / 订阅状态。 */
object CourseContentRepository {

    private val api get() = StudentServiceLocator.api

    suspend fun getCourseDetail(courseId: String): CourseDetail =
        apiCall { api.courseDetail(courseId.toRemoteId()) }.toDetail()

    suspend fun getChapters(courseId: String): List<Chapter> =
        apiCall { api.courseChapters(courseId.toRemoteId()) }
            .items.map { it.toChapter() }

    suspend fun getEnrollmentStatus(courseId: String): EnrollmentStatus {
        val status = apiCall { api.enrollment(courseId.toRemoteId()) }.status
        return if (status == "subscribed") {
            EnrollmentStatus.SUBSCRIBED
        } else {
            EnrollmentStatus.NOT_SUBSCRIBED
        }
    }

    suspend fun enroll(courseId: String): EnrollmentStatus {
        val status = apiCall { api.enroll(courseId.toRemoteId()) }.status
        return if (status == "subscribed") {
            EnrollmentStatus.SUBSCRIBED
        } else {
            EnrollmentStatus.NOT_SUBSCRIBED
        }
    }
}

/** 我的课程（已订阅课程 + 学习进度）。 */
object MyCoursesRepository {

    private val api get() = StudentServiceLocator.api

    suspend fun getMyCourses(): List<MyCourseItem> =
        apiCall { api.myCourses() }.items.map { dto ->
            val course = dto.toCourse()
            CourseRepository.remember(course)
            MyCourseItem(
                course = course,
                status = if (dto.status == "completed") {
                    MyCourseStatus.COMPLETED
                } else {
                    MyCourseStatus.LEARNING
                },
                progress = dto.progress.toFloat().coerceIn(0f, 1f),
                lastStudyText = dto.lastStudyText.orEmpty()
            )
        }
}

/** 视频课时：详情、服务端进度与区间上报。 */
object LessonRepository {

    private val api get() = StudentServiceLocator.api

    suspend fun getLesson(lessonId: String): LessonDetail =
        apiCall { api.lesson(lessonId.toRemoteId()) }.toDetail()

    /** 章节整体 AI 总结（缓存优先）。 */
    suspend fun getChapterSummary(chapterId: String): String =
        apiCall { api.aiChapterSummary(chapterId.toRemoteId()) }.content.orEmpty()

    /** 视频时间段 AI 知识点（缓存优先），返回知识点文案。 */
    suspend fun getVideoKnowledge(videoId: String, positionSeconds: Int): String =
        apiCall { api.aiVideoKnowledge(videoId.toRemoteId(), positionSeconds) }.content.orEmpty()

    suspend fun getProgress(lessonId: String): LessonProgress =
        apiCall { api.lessonProgress(lessonId.toRemoteId()) }.toProgress()

    suspend fun reportProgress(
        lessonId: String,
        positionSeconds: Long,
        watchedSeconds: Long,
        completed: Boolean,
        segments: List<WatchSegment>
    ): LessonProgress {
        val body = ProgressReportRequest(
            positionSeconds = positionSeconds.toInt().coerceAtLeast(0),
            watchedSeconds = watchedSeconds.toInt().coerceAtLeast(0),
            durationSeconds = 0,
            segments = segments.map { WatchSegmentDto(it.startSecond, it.endSecond) }
        )
        return apiCall { api.reportProgress(lessonId.toRemoteId(), body) }.toProgress()
    }
}
