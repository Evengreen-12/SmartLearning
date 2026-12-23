package com.zhixing.smartlearning.ui.teacher

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhixing.smartlearning.data.model.TeacherStudent
import com.zhixing.smartlearning.data.repository.TeacherRepository
import com.zhixing.smartlearning.ui.components.PageState
import com.zhixing.smartlearning.ui.components.PageStateContent
import com.zhixing.smartlearning.ui.components.ZhxCard
import com.zhixing.smartlearning.ui.components.ZhxEmptyState
import com.zhixing.smartlearning.ui.components.ZhxProgress
import com.zhixing.smartlearning.ui.components.ZhxStatTile
import com.zhixing.smartlearning.ui.components.ZhxTag
import com.zhixing.smartlearning.ui.student.home.SimpleTopBar
import com.zhixing.smartlearning.ui.theme.BlueContainer
import com.zhixing.smartlearning.ui.theme.InfoBlue
import com.zhixing.smartlearning.ui.theme.InfoContainer
import com.zhixing.smartlearning.ui.theme.SuccessContainer
import com.zhixing.smartlearning.ui.theme.SuccessGreen
import com.zhixing.smartlearning.ui.theme.WarningAmber
import com.zhixing.smartlearning.ui.theme.WarningContainer
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 教师端「学生学习情况」。
 *
 * 后端 `/teacher/students` 返回的是「学生 × 课程」明细（一个学生选了几门课就有几条），
 * 直接铺开会把同一个人显示成多条记录、人数也会虚高。这里先按学生实体聚合，
 * 再给出班级级指标与完成率/成绩分布，最后按学生列出可下钻的明细。
 */
@Composable
fun TeacherStudentsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var pageState by remember { mutableStateOf<PageState<List<TeacherStudent>>>(PageState.Loading) }
    var courseFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var sortByScore by rememberSaveable { mutableStateOf(false) }
    var detailStudent by remember { mutableStateOf<StudentSummary?>(null) }

    suspend fun load() {
        try {
            pageState = PageState.Success(TeacherRepository.getStudents())
        } catch (e: Exception) {
            pageState = PageState.Error(e.message)
        }
    }

    LaunchedEffect(Unit) { load() }

    Column(modifier = modifier.fillMaxSize()) {
        SimpleTopBar(title = "学生学习情况", onBack = onBack)
        PageStateContent(
            state = pageState,
            modifier = Modifier.fillMaxSize(),
            onRetry = { scope.launch { load() } }
        ) { rows ->
            // 课程顺序与「课程完成情况」一致：选课人数多的排在前面
            val courseOrder = rows.toCourseSummaries().map { it.courseId }
            val courseOptions = rows.map { it.courseId to it.courseTitle }.distinctBy { it.first }
                .sortedBy { courseOrder.indexOf(it.first) }
            val scopedRows = rows.filter { courseFilter == null || it.courseId == courseFilter }
            val students = scopedRows.toSummaries()
            val sorted = students.sortedByDescending {
                if (sortByScore) it.avgScore ?: -1 else it.avgProgress
            }
            // 指标与分布都跟随筛选范围重算：选中某门课时即「单课程统计」，不选则为全班口径
            val overview = ClassOverview.of(students)
            val courseSummaries = if (courseFilter == null) rows.toCourseSummaries() else emptyList()
            val scopedTitle = courseFilter?.let { id -> courseOptions.firstOrNull { it.first == id }?.second }
                ?: "全部课程"

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            FilterChip(
                                selected = courseFilter == null,
                                onClick = { courseFilter = null },
                                label = { Text(text = "全部课程") },
                                colors = teacherFilterChipColors()
                            )
                        }
                        items(courseOptions) { (courseId, title) ->
                            FilterChip(
                                selected = courseFilter == courseId,
                                onClick = { courseFilter = courseId },
                                label = { Text(text = title) },
                                colors = teacherFilterChipColors()
                            )
                        }
                    }
                }

                if (students.isEmpty()) {
                    item {
                        ZhxEmptyState(
                            title = "该课程暂无学生",
                            description = "等学生订阅课程后，这里会出现学习进度与成绩统计"
                        )
                    }
                } else {
                    item {
                        Column(
                            modifier = Modifier.padding(horizontal = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "统计范围",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.width(6.dp))
                                ZhxTag(
                                    text = scopedTitle,
                                    color = MaterialTheme.colorScheme.primary,
                                    background = BlueContainer
                                )
                                Spacer(Modifier.weight(1f))
                                Text(
                                    text = "${students.size} 名学员",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                ZhxStatTile(
                                    value = "${students.size}",
                                    label = "在读学员",
                                    icon = Icons.Filled.Person,
                                    modifier = Modifier.weight(1f)
                                )
                                ZhxStatTile(
                                    value = "${overview.avgProgress}%",
                                    label = "平均完成率",
                                    icon = Icons.Filled.CheckCircle,
                                    tint = SuccessGreen,
                                    container = SuccessContainer,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                ZhxStatTile(
                                    value = if (overview.avgScore == null) "暂无" else "${overview.avgScore}分",
                                    label = "考试平均分",
                                    icon = Icons.Filled.Star,
                                    tint = WarningAmber,
                                    container = WarningContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                ZhxStatTile(
                                    value = "${overview.activeCount}人",
                                    label = "近 7 日活跃",
                                    icon = Icons.Filled.DateRange,
                                    tint = InfoBlue,
                                    container = InfoContainer,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    if (courseSummaries.isNotEmpty()) {
                        item {
                            CourseOverviewCard(
                                courses = courseSummaries,
                                onSelect = { courseFilter = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp)
                            )
                        }
                    }

                    item {
                        ZhxBarChart(
                            title = "完成率分布",
                            subtitle = "按学生所选课程的平均完成率归档",
                            buckets = overview.progressBuckets,
                            barColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                        )
                    }

                    item {
                        ZhxBarChart(
                            title = "成绩分布",
                            subtitle = if (overview.scoredCount == 0) "暂无已批阅的考试成绩" else "按学生考试平均分归档",
                            buckets = overview.scoreBuckets,
                            barColor = SuccessGreen,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                        )
                    }

                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "共 ${students.size} 名学员",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "按进度",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (!sortByScore) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .clickable { sortByScore = false }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                            Text(
                                text = "按成绩",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (sortByScore) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .clickable { sortByScore = true }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }

                    itemsIndexed(sorted) { index, student ->
                        StudentRow(
                            rank = index + 1,
                            student = student,
                            singleCourse = courseFilter != null,
                            modifier = Modifier.padding(horizontal = 20.dp),
                            onClick = { detailStudent = student }
                        )
                    }
                }
            }
        }
    }

    detailStudent?.let { student ->
        StudentDetailDialog(student = student, onDismiss = { detailStudent = null })
    }
}

// ---------------- 数据聚合 ----------------

/** 一个学生在其（可能多门）课程上的汇总视图。 */
internal data class StudentSummary(
    val id: String,
    val name: String,
    val username: String,
    val courses: List<TeacherStudent>
) {
    val avgProgress: Int = courses.map { it.progressPercent }.average().roundToInt()
    val scoredCourses: List<TeacherStudent> = courses.filter { it.examCount > 0 }
    val avgScore: Int? = if (scoredCourses.isEmpty()) null
    else scoredCourses.map { it.averageScore }.average().roundToInt()
    val examCount: Int = courses.sumOf { it.examCount }
    val lastStudyText: String = courses.first().lastStudyText
    val status: StudentStatus = when {
        avgProgress >= 80 -> StudentStatus.Excellent
        avgProgress >= 50 -> StudentStatus.OnTrack
        else -> StudentStatus.AtRisk
    }
}

internal enum class StudentStatus(val label: String, val fg: Color, val bg: Color) {
    Excellent("优秀", SuccessGreen, SuccessContainer),
    OnTrack("达标", InfoBlue, InfoContainer),
    AtRisk("待跟进", WarningAmber, WarningContainer)
}

/** 按学生 id 合并「学生 × 课程」明细，保持后端返回顺序。 */
internal fun List<TeacherStudent>.toSummaries(): List<StudentSummary> =
    groupBy { it.id }.values.map { list ->
        StudentSummary(
            id = list.first().id,
            name = list.first().name,
            username = list.first().username,
            courses = list.sortedByDescending { it.progressPercent }
        )
    }

/** 单门课程的统计视图：选课人数、完成率、平均分、活跃人数。 */
internal data class CourseSummary(
    val courseId: String,
    val title: String,
    val studentCount: Int,
    val avgProgress: Int,
    val avgScore: Int?,
    val scoredCount: Int,
    val activeCount: Int
)

/** 按课程 id 汇总「学生 × 课程」明细，用于课程之间的横向对比。 */
internal fun List<TeacherStudent>.toCourseSummaries(): List<CourseSummary> =
    groupBy { it.courseId }.values.map { list ->
        val scores = list.filter { it.examCount > 0 }.map { it.averageScore }
        CourseSummary(
            courseId = list.first().courseId,
            title = list.first().courseTitle,
            studentCount = list.map { it.id }.distinct().size,
            avgProgress = list.map { it.progressPercent }.average().roundToInt(),
            avgScore = if (scores.isEmpty()) null else scores.average().roundToInt(),
            scoredCount = scores.size,
            activeCount = list.count { isActiveWithinWeek(it.lastStudyText) }
        )
    }.sortedWith(
        compareByDescending<CourseSummary> { it.studentCount }.thenByDescending { it.avgProgress }
    )

/** 班级级指标：由学生列表聚合，不额外请求接口。 */
internal data class ClassOverview(
    val avgProgress: Int,
    val avgScore: Int?,
    val activeCount: Int,
    val scoredCount: Int,
    val progressBuckets: List<Bucket>,
    val scoreBuckets: List<Bucket>
) {
    companion object {
        fun of(students: List<StudentSummary>): ClassOverview {
            val progressValues = students.map { it.avgProgress }
            val scoreValues = students.mapNotNull { it.avgScore }
            return ClassOverview(
                avgProgress = if (progressValues.isEmpty()) 0 else progressValues.average().roundToInt(),
                avgScore = if (scoreValues.isEmpty()) null else scoreValues.average().roundToInt(),
                activeCount = students.count { isActiveWithinWeek(it.lastStudyText) },
                scoredCount = scoreValues.size,
                progressBuckets = progressBuckets(progressValues),
                scoreBuckets = scoreBuckets(scoreValues)
            )
        }

        private fun progressBuckets(values: List<Int>): List<Bucket> {
            val labels = listOf("0-19", "20-39", "40-59", "60-79", "80-100")
            val ranges = listOf(0..19, 20..39, 40..59, 60..79, 80..100)
            return labels.zip(ranges) { label, range -> Bucket(label, values.count { it in range }) }
        }

        private fun scoreBuckets(values: List<Int>): List<Bucket> {
            val labels = listOf("<60", "60-69", "70-79", "80-89", "90-100")
            val ranges = listOf(0..59, 60..69, 70..79, 80..89, 90..100)
            return labels.zip(ranges) { label, range -> Bucket(label, values.count { it in range }) }
        }
    }
}

internal data class Bucket(val label: String, val count: Int)

/**
 * 最近学习时间在 7 天内即为活跃。
 * 后端下发的是「刚刚 / 5 分钟前 / 3 小时前 / 昨天 / 4 天前 / 2 周前」这类相对文本，
 * 这里只做保守解析：能明确判定为 7 天内的才算活跃，解析不出的一律不计。
 */
internal fun isActiveWithinWeek(text: String): Boolean {
    if (text.contains("刚刚") || text.contains("分钟前") || text.contains("小时前") ||
        text.contains("今天") || text.contains("昨天")
    ) {
        return true
    }
    val match = Regex("(\\d+)\\s*(天|周|个月|年)前").find(text) ?: return false
    val amount = match.groupValues[1].toIntOrNull() ?: return false
    return match.groupValues[2] == "天" && amount <= 7
}

// ---------------- UI ----------------

@Composable
private fun StudentRow(
    rank: Int,
    student: StudentSummary,
    singleCourse: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    ZhxCard(modifier = modifier.fillMaxWidth(), onClick = onClick, contentPadding = 14) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(BlueContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$rank",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = student.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.width(6.dp))
                    ZhxTag(text = student.status.label, color = student.status.fg, background = student.status.bg)
                }
                Text(
                    text = if (singleCourse) "@${student.username}" else "${student.courses.size} 门课 · @${student.username}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = student.avgScore?.let { "$it 分" } ?: "—",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (student.examCount > 0) "共 ${student.examCount} 次考试" else "暂无考试",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            ZhxProgress(fraction = student.avgProgress / 100f, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Text(
                text = "${student.avgProgress}%",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "最近学习：${student.lastStudyText}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** 课程维度总览：每门课一行，点行即按该课程筛选。 */
@Composable
private fun CourseOverviewCard(
    courses: List<CourseSummary>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    ZhxCard(modifier = modifier, contentPadding = 14) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "课程完成情况",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "点任意课程可只看该课的学员与统计",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "${courses.size} 门",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(6.dp))
        courses.forEachIndexed { index, course ->
            if (index > 0) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(course.courseId) }
                    .padding(vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = course.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    ZhxTag(
                        text = "${course.studentCount} 人",
                        color = InfoBlue,
                        background = InfoContainer
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ZhxProgress(fraction = course.avgProgress / 100f, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "${course.avgProgress}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = course.avgScore?.let { "均分 $it" } ?: "未开考",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/** 自绘分布柱状图：柱高按人数比例，柱顶标人数，柱下标区间。 */
@Composable
private fun ZhxBarChart(
    title: String,
    subtitle: String?,
    buckets: List<Bucket>,
    barColor: Color,
    modifier: Modifier = Modifier
) {
    val maxCount = buckets.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1
    val total = buckets.sumOf { it.count }
    ZhxCard(modifier = modifier, contentPadding = 14) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = "$total 人",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(Modifier.height(10.dp))
        if (total == 0) {
            // 没有数据时不画空坐标轴，避免整张卡片留白
            Text(
                text = "当前范围内暂无数据",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            return@ZhxCard
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(118.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            buckets.forEach { bucket ->
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(118.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Text(
                        text = if (bucket.count > 0) "${bucket.count}" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = barColor,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((bucket.count.toFloat() / maxCount * 68f).dp.coerceAtLeast(if (bucket.count > 0) 6.dp else 2.dp))
                            .background(
                                color = if (bucket.count > 0) barColor else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp)
                            )
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = bucket.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun StudentDetailDialog(student: StudentSummary, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "${student.name} · 学习详情", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SummaryChip(label = "课程", value = "${student.courses.size} 门", modifier = Modifier.weight(1f))
                    SummaryChip(label = "完成率", value = "${student.avgProgress}%", modifier = Modifier.weight(1f))
                    SummaryChip(
                        label = "平均分",
                        value = student.avgScore?.toString() ?: "—",
                        modifier = Modifier.weight(1f)
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                student.courses.forEach { course ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = course.courseTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (course.examCount > 0) "${course.averageScore} 分" else "未考试",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ZhxProgress(
                                fraction = course.progressPercent / 100f,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${course.progressPercent}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "已完成 ${course.completedLessons}/${course.totalLessons} 课时",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = "最近学习：${student.lastStudyText}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(text = "关闭") }
        },
        containerColor = MaterialTheme.colorScheme.surface
    )
}

@Composable
private fun SummaryChip(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp))
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
