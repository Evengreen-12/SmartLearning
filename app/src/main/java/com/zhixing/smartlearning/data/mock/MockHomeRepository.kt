package com.zhixing.smartlearning.data.mock

import com.zhixing.smartlearning.data.model.Announcement
import com.zhixing.smartlearning.data.model.ContinueLearningItem
import com.zhixing.smartlearning.data.model.Course
import com.zhixing.smartlearning.data.model.CourseSort
import com.zhixing.smartlearning.data.model.CourseSubscriptionStatus
import com.zhixing.smartlearning.data.model.StudentHomeData
import com.zhixing.smartlearning.data.model.StudyStats
import com.zhixing.smartlearning.data.model.StudyTodo
import com.zhixing.smartlearning.data.model.TodoType
import kotlinx.coroutines.delay

/**
 * 学生端首页数据源（本地假数据）。
 *
 * 真实接入位置：
 * - 首页聚合 -> GET /home
 * - 待办列表 -> GET /todos、GET /todos/{id}
 * - 公告列表 -> GET /announcements、GET /announcements/{id}
 * - 猜你喜欢 -> GET /courses/recommendations
 */
object MockHomeRepository {

    private const val CONTINUE_COURSE_ID = "course-1001"
    private const val CONTINUE_LESSON_ID = "course-1001-c1-l2"
    private const val TODAY_STUDY_MINUTES = 45
    private const val UNREAD_ANNOUNCEMENT_COUNT = 2

    /** 模拟用户学习历史（最近学习过的课程 ID） */
    private val learningHistoryCourseIds = listOf("course-1001", "course-1003")

    /** 模拟用户兴趣分类标签 */
    private val interestCategories = listOf("编程开发", "数学")

    private val courseTasksCache = mutableMapOf<String, List<StudyTodo>>()

    private val todos = listOf(
        StudyTodo(
            id = "todo-1",
            title = "提交《高等数学》第二章作业",
            type = TodoType.ASSIGNMENT,
            courseTitle = "高等数学（上）",
            deadlineText = "今天 23:59 截止",
            deadlineAtMillis = deadlineAfterHours(3),
            urgent = true,
            description = "完成教材第二章课后习题，并将解答过程拍照上传至作业区。"
        ),
        StudyTodo(
            id = "todo-2",
            title = "完成《Kotlin 从入门到实战》1.2 节视频",
            type = TodoType.VIDEO,
            courseTitle = "Kotlin 从入门到实战",
            deadlineText = "今天 20:00 截止",
            deadlineAtMillis = deadlineAfterHours(6),
            urgent = false,
            description = "观看 1.2 环境准备 并完成随堂练习，学习进度会自动保存。",
            courseId = CONTINUE_COURSE_ID,
            lessonId = CONTINUE_LESSON_ID
        ),
        StudyTodo(
            id = "todo-3",
            title = "参加《线性代数》线上小测",
            type = TodoType.EXAM,
            courseTitle = "线性代数精讲",
            deadlineText = "明天 10:00 开始",
            deadlineAtMillis = deadlineAfterHours(20),
            urgent = false,
            description = "线上小测限时 30 分钟，请提前准备好纸笔并保持网络畅通。"
        )
    )

    private val announcements = listOf(
        Announcement(
            id = "ann-1",
            title = "关于期中考试安排的通知",
            publishedAt = "12 月 14 日",
            content = "各位同学：本学期期中考试将于第 12 周进行，具体考试科目与时间安排请查看各课程公告。请同学们提前做好复习准备，考试期间严格遵守考场纪律。"
        ),
        Announcement(
            id = "ann-2",
            title = "知行课堂系统升级公告",
            publishedAt = "12 月 12 日",
            content = "知行课堂将于本周六凌晨 02:00 - 04:00 进行系统升级维护。升级期间可能无法正常访问部分功能，给您带来的不便敬请谅解。"
        ),
        Announcement(
            id = "ann-3",
            title = "编程开发学习周活动报名开启",
            publishedAt = "12 月 10 日",
            content = "编程开发学习周活动现已开启报名，活动包含 Kotlin 实战、Android 性能优化等专题分享与打卡任务，欢迎同学们踊跃参加。"
        )
    )

    suspend fun getHomeData(): StudentHomeData {
        delay(450) // 模拟网络耗时
        val allCourses = MockCourseRepository.fetchCourses(
            keyword = "",
            categoryId = MockCourseRepository.ALL_CATEGORY_ID,
            sort = CourseSort.HOT,
            page = 1,
            pageSize = 100
        ).items

        val enrolledCount = allCourses.count { it.status == CourseSubscriptionStatus.SUBSCRIBED }

        val chapters = MockCourseContentRepository.getChapters(CONTINUE_COURSE_ID)
        val continueLesson = chapters
            .flatMap { it.lessons }
            .firstOrNull { it.id == CONTINUE_LESSON_ID }
            ?: chapters.firstOrNull()?.lessons?.firstOrNull()
        val continueChapter = chapters.firstOrNull { chapter ->
            continueLesson != null && chapter.lessons.any { it.id == continueLesson.id }
        }
        val continueCourse = MockCourseRepository.findCourse(CONTINUE_COURSE_ID)

        val progressSeconds = MockLessonRepository.getProgress(CONTINUE_LESSON_ID)
        val continueLearning = if (continueLesson != null && continueChapter != null && continueCourse != null) {
            ContinueLearningItem(
                courseId = CONTINUE_COURSE_ID,
                courseTitle = continueCourse.title,
                chapterTitle = continueChapter.title,
                lessonId = continueLesson.id,
                lessonTitle = continueLesson.title,
                progress = if (continueLesson.durationSeconds > 0) {
                    (progressSeconds.toFloat() / continueLesson.durationSeconds).coerceIn(0f, 1f)
                } else {
                    0f
                },
                lastPositionSeconds = progressSeconds.toInt()
            )
        } else {
            null
        }

        val sortedTodos = todos.sortedBy { it.deadlineAtMillis }

        return StudentHomeData(
            unreadCount = UNREAD_ANNOUNCEMENT_COUNT,
            stats = StudyStats(
                todayStudyMinutes = TODAY_STUDY_MINUTES,
                pendingTaskCount = sortedTodos.size,
                courseCount = enrolledCount
            ),
            continueLearning = if (enrolledCount > 0) continueLearning else null,
            todos = sortedTodos,
            announcements = announcements,
            recommendations = recommendCourses(allCourses)
        )
    }

    suspend fun getTodos(): List<StudyTodo> {
        delay(300)
        return todos.sortedBy { it.deadlineAtMillis }
    }

    suspend fun getTodo(taskId: String): StudyTodo? {
        delay(250)
        return todos.firstOrNull { it.id == taskId }
            ?: courseTasksCache.values.flatten().firstOrNull { it.id == taskId }
    }

    /**
     * 课程相关任务（作业 / 考试）：按课程生成假数据，供课程「更多」页面使用。
     * 真实接入后由 GET /courses/{id}/assignments、GET /courses/{id}/exams 提供。
     */
    suspend fun getCourseTasks(courseId: String): List<StudyTodo> {
        delay(250)
        return courseTasks(courseId)
    }

    private fun courseTasks(courseId: String): List<StudyTodo> =
        courseTasksCache.getOrPut(courseId) {
            val courseTitle = MockCourseRepository.findCourse(courseId)?.title ?: "课程 $courseId"
            listOf(
                StudyTodo(
                    id = "$courseId-assignment-1",
                    title = "完成《$courseTitle》课后作业",
                    type = TodoType.ASSIGNMENT,
                    courseTitle = courseTitle,
                    deadlineText = "3 天后 23:59 截止",
                    deadlineAtMillis = deadlineAfterHours(72),
                    urgent = false,
                    description = "根据本章所学完成课后作业，并按时提交。"
                ),
                StudyTodo(
                    id = "$courseId-exam-1",
                    title = "《$courseTitle》阶段测验",
                    type = TodoType.EXAM,
                    courseTitle = courseTitle,
                    deadlineText = "本周日 14:00 开始",
                    deadlineAtMillis = deadlineAfterHours(96),
                    urgent = false,
                    description = "阶段性测验限时作答，请提前复习相关知识。"
                )
            )
        }

    suspend fun getAnnouncements(): List<Announcement> {
        delay(300)
        return announcements
    }

    suspend fun getAnnouncement(announcementId: String): Announcement? {
        delay(250)
        return announcements.firstOrNull { it.id == announcementId }
    }

    /**
     * 猜你喜欢：根据学习历史与兴趣分类优先推荐，排除已订阅课程。
     * 真实实现由后端推荐服务计算，客户端仅展示返回结果。
     */
    private fun recommendCourses(allCourses: List<Course>): List<Course> {
        val historyCategories = learningHistoryCourseIds.mapNotNull { courseId ->
            MockCourseRepository.findCourse(courseId)?.category
        }.toSet()
        val preferredCategories = historyCategories + interestCategories
        val enrolledIds = allCourses
            .filter { it.status == CourseSubscriptionStatus.SUBSCRIBED }
            .map { it.id }
            .toSet()

        val candidates = allCourses.filter { it.id !in enrolledIds }
        val matched = candidates.filter { it.category in preferredCategories }
        return matched.take(4).ifEmpty { candidates.take(4) }
    }

    private fun deadlineAfterHours(hours: Long): Long =
        System.currentTimeMillis() + hours * 60L * 60L * 1000L
}
