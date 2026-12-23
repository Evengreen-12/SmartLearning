package com.zhixing.smartlearning.ui.teacher

import com.zhixing.smartlearning.data.model.TeacherStudent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 学情页聚合口径：学生去重、平均进度/成绩、活跃判定与分布分档。 */
class TeacherStudentsAggregationTest {

    private fun row(
        id: String,
        name: String = "学生$id",
        courseId: String = "1",
        progress: Int = 0,
        score: Int = 0,
        examCount: Int = 0,
        lastStudy: String = "1 小时前"
    ) = TeacherStudent(
        id = id,
        name = name,
        username = "user$id",
        courseId = courseId,
        courseTitle = "课程$courseId",
        progressPercent = progress,
        lastStudyText = lastStudy,
        averageScore = score,
        examCount = examCount,
        completedLessons = 0,
        totalLessons = 3
    )

    @Test
    fun `同一学生多门课合并为一名学员`() {
        val summaries = listOf(
            row(id = "4", progress = 100, score = 88, examCount = 1),
            row(id = "4", courseId = "2", progress = 86, score = 92, examCount = 1),
            row(id = "4", courseId = "3", progress = 83, score = 0, examCount = 0)
        ).toSummaries()

        assertEquals(1, summaries.size)
        assertEquals(3, summaries.first().courses.size)
        assertEquals(90, summaries.first().avgProgress)
        // 只有考过试的课程参与平均分
        assertEquals(90, summaries.first().avgScore)
        assertEquals(2, summaries.first().examCount)
    }

    @Test
    fun `不同学生相互独立`() {
        val summaries = listOf(
            row(id = "4", progress = 90),
            row(id = "5", progress = 40),
            row(id = "4", courseId = "2", progress = 70)
        ).toSummaries()

        assertEquals(2, summaries.size)
        assertEquals(listOf("4", "5"), summaries.map { it.id })
        assertEquals(2, summaries.first().courses.size)
    }

    @Test
    fun `没有考试成绩时平均分为空`() {
        val summary = listOf(row(id = "6", progress = 20, examCount = 0)).toSummaries().single()
        assertNull(summary.avgScore)
        assertEquals(StudentStatus.AtRisk, summary.status)
    }

    @Test
    fun `状态阈值按平均完成率划分`() {
        val excellent = listOf(row(id = "1", progress = 80)).toSummaries().single()
        val onTrack = listOf(row(id = "2", progress = 50)).toSummaries().single()
        val atRisk = listOf(row(id = "3", progress = 49)).toSummaries().single()

        assertEquals(StudentStatus.Excellent, excellent.status)
        assertEquals(StudentStatus.OnTrack, onTrack.status)
        assertEquals(StudentStatus.AtRisk, atRisk.status)
    }

    @Test
    fun `近七日内学习算活跃`() {
        assertTrue(isActiveWithinWeek("刚刚"))
        assertTrue(isActiveWithinWeek("8 分钟前"))
        assertTrue(isActiveWithinWeek("19 小时前"))
        assertTrue(isActiveWithinWeek("昨天"))
        assertTrue(isActiveWithinWeek("7 天前"))
        assertFalse(isActiveWithinWeek("8 天前"))
        assertFalse(isActiveWithinWeek("2 周前"))
        assertFalse(isActiveWithinWeek("未知"))
    }

    @Test
    fun `班级指标与分布分档按学生统计`() {
        val students = listOf(
            row(id = "1", progress = 90, score = 92, examCount = 1),
            row(id = "2", progress = 67, score = 78, examCount = 1),
            row(id = "3", progress = 24),
            row(id = "4", progress = 45, score = 55, examCount = 1)
        ).toSummaries()

        val overview = ClassOverview.of(students)

        assertEquals(57, overview.avgProgress) // (90+67+24+45)/4 = 56.5 -> 四舍五入 57
        assertEquals(75, overview.avgScore) // (92+78+55)/3 = 75
        assertEquals(3, overview.scoredCount)
        assertEquals(4, overview.progressBuckets.sumOf { it.count })
        assertEquals(3, overview.scoreBuckets.sumOf { it.count })
        assertEquals(1, overview.progressBuckets[1].count) // 24 -> 20-39 档
    }
}
