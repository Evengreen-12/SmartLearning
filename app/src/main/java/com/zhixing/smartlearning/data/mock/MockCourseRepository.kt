package com.zhixing.smartlearning.data.mock

import com.zhixing.smartlearning.data.model.Course
import com.zhixing.smartlearning.data.model.CourseCategory
import com.zhixing.smartlearning.data.model.CourseSort
import com.zhixing.smartlearning.data.model.CourseSubscriptionStatus
import kotlinx.coroutines.delay

/** 分页返回：当前页课程 + 是否还有下一页 */
data class CoursePage(
    val items: List<Course>,
    val hasMore: Boolean
)

/**
 * 课程数据源（本地模拟）。
 *
 * 真实接入时的请求位置：本文件的 [fetchCourses]。
 * 目标接口：GET /courses?keyword=&category_id=&sort=&page=&page_size=
 * 期望返回字段：课程实体 id、title、cover_url、description、teacher、category、status。
 *
 * 说明：这里仅用于前端联调与交互演示，筛选 / 排序 / 分页在本地完成；
 * 接入后端后应改为服务端分页，并保持下面的过滤与去重逻辑不变。
 */
object MockCourseRepository {

    const val PAGE_SIZE = 6
    const val ALL_CATEGORY_ID = "all"

    /** 分类 Tab 数据；真实项目应由后端分类接口提供 */
    val categories: List<CourseCategory> = listOf(
        CourseCategory(ALL_CATEGORY_ID, "全部"),
        CourseCategory("cat_programming", "编程开发"),
        CourseCategory("cat_math", "数学"),
        CourseCategory("cat_english", "英语"),
        CourseCategory("cat_design", "设计"),
        CourseCategory("cat_exam", "考研")
    )

    /** 列表顺序即「最新」排序下的发布时间倒序 */
    private val allCourses: List<MockCourse> = listOf(
        MockCourse(
            Course(
                id = "course-1001",
                title = "Kotlin 从入门到实战",
                description = "系统掌握 Kotlin 语法与协程，完成可上线的安卓应用。",
                teacher = "张明",
                category = "编程开发",
                status = CourseSubscriptionStatus.SUBSCRIBED
            ),
            popularity = 98
        ),
        MockCourse(
            Course(
                id = "course-1002",
                title = "Jetpack Compose 实战",
                description = "用声明式 UI 构建现代化 Android 界面。",
                teacher = "李静",
                category = "编程开发",
                status = CourseSubscriptionStatus.NOT_SUBSCRIBED
            ),
            popularity = 95
        ),
        MockCourse(
            Course(
                id = "course-1003",
                title = "高等数学（上）",
                description = "以极限与微分为主线，夯实大学数学基础。",
                teacher = "王强",
                category = "数学",
                status = CourseSubscriptionStatus.SUBSCRIBED
            ),
            popularity = 88
        ),
        MockCourse(
            Course(
                id = "course-1004",
                title = "线性代数精讲",
                description = "从矩阵到特征值，理解线性代数的几何直觉。",
                teacher = "赵敏",
                category = "数学",
                status = CourseSubscriptionStatus.NOT_SUBSCRIBED
            ),
            popularity = 76
        ),
        MockCourse(
            Course(
                id = "course-1005",
                title = "大学英语四级冲刺",
                description = "高频词汇、听力与写作技巧一站式突破。",
                teacher = "陈晨",
                category = "英语",
                status = CourseSubscriptionStatus.SUBSCRIBED
            ),
            popularity = 90
        ),
        MockCourse(
            Course(
                id = "course-1006",
                title = "英语口语训练营",
                description = "情景对话练习，提升日常口语表达。",
                teacher = "刘洋",
                category = "英语",
                status = CourseSubscriptionStatus.NOT_SUBSCRIBED
            ),
            popularity = 72
        ),
        MockCourse(
            Course(
                id = "course-1007",
                title = "UI 设计基础",
                description = "从配色到版式，构建清爽的界面设计能力。",
                teacher = "周悦",
                category = "设计",
                status = CourseSubscriptionStatus.SUBSCRIBED
            ),
            popularity = 85
        ),
        MockCourse(
            Course(
                id = "course-1008",
                title = "图标与插画设计",
                description = "掌握矢量图标与插画的绘制方法。",
                teacher = "吴桐",
                category = "设计",
                status = CourseSubscriptionStatus.NOT_SUBSCRIBED
            ),
            popularity = 68
        ),
        MockCourse(
            Course(
                id = "course-1009",
                title = "考研数学强化",
                description = "围绕真题讲解考研数学的核心考点。",
                teacher = "孙浩",
                category = "考研",
                status = CourseSubscriptionStatus.SUBSCRIBED
            ),
            popularity = 93
        ),
        MockCourse(
            Course(
                id = "course-1010",
                title = "考研英语阅读",
                description = "精读真题，提升长难句与阅读速度。",
                teacher = "郑雪",
                category = "考研",
                status = CourseSubscriptionStatus.NOT_SUBSCRIBED
            ),
            popularity = 80
        ),
        MockCourse(
            Course(
                id = "course-1011",
                title = "Android 性能优化",
                description = "定位卡顿与内存问题，打造流畅应用。",
                teacher = "张明",
                category = "编程开发",
                status = CourseSubscriptionStatus.NOT_SUBSCRIBED
            ),
            popularity = 82
        ),
        MockCourse(
            Course(
                id = "course-1012",
                title = "概率论与数理统计",
                description = "从随机变量到假设检验的完整脉络。",
                teacher = "王强",
                category = "数学",
                status = CourseSubscriptionStatus.NOT_SUBSCRIBED
            ),
            popularity = 70
        ),
        MockCourse(
            Course(
                id = "course-1013",
                title = "设计心理学",
                description = "理解用户认知，让设计更有说服力。",
                teacher = "周悦",
                category = "设计",
                status = CourseSubscriptionStatus.NOT_SUBSCRIBED
            ),
            popularity = 64
        ),
        MockCourse(
            Course(
                id = "course-1014",
                title = "英语听说进阶",
                description = "强化听力与连读技巧，提升语感。",
                teacher = "陈晨",
                category = "英语",
                status = CourseSubscriptionStatus.SUBSCRIBED
            ),
            popularity = 75
        )
    )

    /**
     * 模拟 GET /courses。
     *
     * TODO(数据请求)：替换为真实网络请求，按 keyword / category_id / sort / page / page_size 传参。
     * 错误映射：HTTP 401 -> Unauthorized，HTTP 403 -> Forbidden，其余网络/解析异常 -> Error。
     */
    suspend fun fetchCourses(
        keyword: String,
        categoryId: String,
        sort: CourseSort,
        page: Int,
        pageSize: Int = PAGE_SIZE
    ): CoursePage {
        delay(500) // 模拟网络耗时

        val categoryName = categories.firstOrNull { it.id == categoryId }?.name
        val kw = keyword.trim()

        var filtered = allCourses.filter { mock ->
            val course = mock.course
            val matchKeyword = kw.isEmpty() ||
                course.title.contains(kw, ignoreCase = true) ||
                course.teacher.contains(kw, ignoreCase = true) ||
                course.description.contains(kw, ignoreCase = true)
            val matchCategory = categoryId == ALL_CATEGORY_ID || course.category == categoryName
            matchKeyword && matchCategory
        }

        filtered = when (sort) {
            // 列表本身已按发布时间倒序
            CourseSort.LATEST -> filtered
            CourseSort.HOT -> filtered.sortedByDescending { it.popularity }
        }

        val from = ((page - 1).coerceAtLeast(0)) * pageSize
        val items = filtered.drop(from).take(pageSize).map { it.course }
        val hasMore = from + items.size < filtered.size
        return CoursePage(items = items, hasMore = hasMore)
    }

    /** 供课程详情页按稳定 ID 查询基础信息 */
    fun findCourse(courseId: String): Course? =
        allCourses.firstOrNull { it.course.id == courseId }?.course

    /** 课程默认订阅状态（与课程卡片展示保持一致） */
    fun isSubscribed(courseId: String): Boolean =
        findCourse(courseId)?.status == CourseSubscriptionStatus.SUBSCRIBED

    private data class MockCourse(
        val course: Course,
        val popularity: Int
    )
}
