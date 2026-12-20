package com.zhixing.smartlearning.data.repository

import com.zhixing.smartlearning.data.model.AnalyticsPeriod
import com.zhixing.smartlearning.data.model.CourseAnalyticsData
import com.zhixing.smartlearning.data.model.FootprintData
import com.zhixing.smartlearning.data.model.PeriodSummary
import com.zhixing.smartlearning.data.remote.StudentServiceLocator
import com.zhixing.smartlearning.data.remote.apiCall
import com.zhixing.smartlearning.data.remote.toRemoteId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 学情分析：总览、学习足迹、单门课程学情。 */
object AnalyticsRepository {

    private val api get() = StudentServiceLocator.api

    private val _courseOptions = MutableStateFlow<List<Pair<String, String>>>(emptyList())

    /** 课程筛选项：来源为「我的课程」，足迹接口返回后同步刷新。 */
    val courseOptions: StateFlow<List<Pair<String, String>>> = _courseOptions.asStateFlow()

    suspend fun loadCourseOptions() {
        runCatching {
            val courses = MyCoursesRepository.getMyCourses()
            _courseOptions.value = courses.map { it.course.id to it.course.title }
        }
    }

    suspend fun getOverview(period: AnalyticsPeriod): PeriodSummary =
        apiCall { api.analyticsOverview(period.name) }.toPeriodSummary()

    suspend fun getFootprint(courseId: String?): FootprintData {
        val data = apiCall { api.analyticsFootprint(courseId?.toRemoteId()) }.toFootprint()
        if (data.courseOptions.isNotEmpty()) {
            _courseOptions.value = data.courseOptions
        }
        return data
    }

    suspend fun getCourseAnalytics(
        courseId: String,
        period: AnalyticsPeriod
    ): CourseAnalyticsData =
        apiCall { api.courseAnalytics(courseId.toRemoteId(), period.name) }.toCourseAnalytics()
}
