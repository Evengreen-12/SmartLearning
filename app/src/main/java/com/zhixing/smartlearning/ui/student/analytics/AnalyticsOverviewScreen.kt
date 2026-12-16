package com.zhixing.smartlearning.ui.student.analytics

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhixing.smartlearning.R
import com.zhixing.smartlearning.data.mock.MockAnalyticsRepository
import com.zhixing.smartlearning.data.model.AnalyticsPeriod
import com.zhixing.smartlearning.data.model.CourseProgressItem
import com.zhixing.smartlearning.data.model.PeriodSummary
import com.zhixing.smartlearning.ui.components.PageState
import com.zhixing.smartlearning.ui.components.PageStateContent
import com.zhixing.smartlearning.ui.student.home.SimpleTopBar
import kotlinx.coroutines.launch

private data class InfoDialog(val title: String, val text: String)

/** S28 个人学情总览：时间筛选、核心指标卡、每日时长柱图、课程进度、错题与成绩/考勤/足迹入口。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsOverviewScreen(
    onBack: () -> Unit,
    onOpenCourseAnalytics: (courseId: String) -> Unit,
    onOpenFootprint: () -> Unit,
    onOpenScores: () -> Unit,
    onOpenWrongAnswers: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var selectedPeriod by rememberSaveable { mutableStateOf(AnalyticsPeriod.WEEK) }
    var pageState by remember { mutableStateOf<PageState<PeriodSummary>>(PageState.Loading) }
    var isRefreshing by remember { mutableStateOf(false) }
    var infoDialog by remember { mutableStateOf<InfoDialog?>(null) }

    suspend fun load(showLoading: Boolean = true) {
        if (showLoading) pageState = PageState.Loading
        try {
            pageState = PageState.Success(MockAnalyticsRepository.getOverview(selectedPeriod))
        } catch (e: Exception) {
            pageState = PageState.Error(e.message)
        }
    }

    LaunchedEffect(selectedPeriod) { load() }

    fun refresh() {
        if (isRefreshing) return
        scope.launch {
            isRefreshing = true
            try {
                load(showLoading = false)
            } finally {
                isRefreshing = false
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        SimpleTopBar(title = "学情", onBack = onBack)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnalyticsPeriod.entries.forEach { period ->
                FilterChip(
                    selected = selectedPeriod == period,
                    onClick = { selectedPeriod = period },
                    label = { Text(text = periodLabel(period)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                        containerColor = MaterialTheme.colorScheme.surface,
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
        }
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { refresh() },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            PageStateContent(
                state = pageState,
                modifier = Modifier.fillMaxSize(),
                onRetry = { scope.launch { load() } }
            ) { summary ->
                if (!summary.hasEnoughData) {
                    EmptyDataView()
                } else {
                    AnalyticsContent(
                        summary = summary,
                        onShowDialog = { infoDialog = it },
                        onOpenCourseAnalytics = onOpenCourseAnalytics,
                        onOpenFootprint = onOpenFootprint,
                        onOpenScores = onOpenScores,
                        onOpenWrongAnswers = onOpenWrongAnswers
                    )
                }
            }
        }
    }

    infoDialog?.let { dialog ->
        AlertDialog(
            onDismissRequest = { infoDialog = null },
            title = { Text(text = dialog.title) },
            text = { Text(text = dialog.text) },
            confirmButton = {
                TextButton(onClick = { infoDialog = null }) {
                    Text(text = "知道了")
                }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }
}

private fun periodLabel(period: AnalyticsPeriod): String = when (period) {
    AnalyticsPeriod.TODAY -> "今日"
    AnalyticsPeriod.WEEK -> "本周"
    AnalyticsPeriod.MONTH -> "本月"
    AnalyticsPeriod.ALL -> "全部"
}

@Composable
private fun EmptyDataView() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "暂无数据",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "当前时间段学习记录不足，换个时间段看看吧",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun AnalyticsContent(
    summary: PeriodSummary,
    onShowDialog: (InfoDialog) -> Unit,
    onOpenCourseAnalytics: (String) -> Unit,
    onOpenFootprint: () -> Unit,
    onOpenScores: () -> Unit,
    onOpenWrongAnswers: () -> Unit
) {
    val noDataText = stringResource(R.string.analytics_no_data)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricCard(
                    title = "学习时长",
                    value = summary.studyMinutes.toString(),
                    unit = "分钟",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onShowDialog(
                            InfoDialog(
                                "学习时长明细",
                                "学习时长：${summary.studyMinutes} 分钟\n统计口径：按 App 有效学习时长汇总，已过滤暂停与后台时间。"
                            )
                        )
                    }
                )
                MetricCard(
                    title = "活跃天数",
                    value = summary.activeDays.toString(),
                    unit = "天",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onShowDialog(
                            InfoDialog(
                                "活跃天数明细",
                                "活跃天数：${summary.activeDays} 天\n统计口径：所选时间段内有有效学习记录的天数。"
                            )
                        )
                    }
                )
                MetricCard(
                    title = "任务完成率",
                    value = summary.taskCompletionRate.toString(),
                    unit = "%",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onShowDialog(
                            InfoDialog(
                                "任务完成率明细",
                                "任务完成率：${summary.taskCompletionRate}%（${summary.tasksCompleted}/${summary.tasksTotal}）\n统计口径：已完成任务数 / 全部任务数。"
                            )
                        )
                    }
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricCard(
                    title = "出勤率",
                    value = summary.attendanceRate.toString(),
                    unit = "%",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onShowDialog(
                            InfoDialog(
                                "出勤率明细",
                                "出勤率：${summary.attendanceRate}%（${summary.attendancePresent}/${summary.attendanceTotal}）\n统计口径：出勤次数 / 应出勤次数。"
                            )
                        )
                    }
                )
                MetricCard(
                    title = "平均成绩",
                    value = summary.averageScore.toString(),
                    unit = "分",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onShowDialog(
                            InfoDialog(
                                "平均成绩明细",
                                "平均成绩：${summary.averageScore} 分\n统计口径：所选时间段内已提交考试的平均得分。"
                            )
                        )
                    }
                )
            }
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "每日学习时长",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    if (summary.dailyDurations.all { it.minutes == 0 }) {
                        Text(
                            text = noDataText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        DurationBarChart(
                            bars = summary.dailyDurations.map { ChartBar(it.label, it.minutes) },
                            onBarClick = { index ->
                                summary.dailyDurations.getOrNull(index)?.let { point ->
                                    onShowDialog(
                                        InfoDialog(
                                            "学习时长明细",
                                            "${point.label}：${point.minutes} 分钟"
                                        )
                                    )
                                }
                            }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "点击柱状图可查看对应日期明细",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "各课程进度",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (summary.courseProgress.isEmpty()) {
                    Text(
                        text = noDataText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        summary.courseProgress.forEach { item ->
                            CourseProgressCard(
                                item = item,
                                onClick = { onOpenCourseAnalytics(item.courseId) }
                            )
                        }
                    }
                }
            }
        }
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenWrongAnswers() },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "待巩固错题",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${summary.wrongCount} 道",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickEntryCard(
                    icon = Icons.Outlined.EmojiEvents,
                    title = "成绩",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenScores
                )
                QuickEntryCard(
                    icon = Icons.Outlined.DateRange,
                    title = "考勤",
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onShowDialog(
                            InfoDialog(
                                "考勤统计",
                                "出勤率：${summary.attendanceRate}%（${summary.attendancePresent}/${summary.attendanceTotal}）\n仅展示学情汇总，不记录签到明细。"
                            )
                        )
                    }
                )
                QuickEntryCard(
                    icon = Icons.Outlined.ShowChart,
                    title = "学习足迹",
                    modifier = Modifier.weight(1f),
                    onClick = onOpenFootprint
                )
            }
        }
        item {
            Text(
                text = "数据按所选时间范围统计，点击指标卡片与图表可查看明细。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MetricCard(
    title: String,
    value: String,
    unit: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CourseProgressCard(item: CourseProgressItem, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.courseTitle,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${item.progressPercent}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { (item.progressPercent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primaryContainer
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "最近学习：${item.lastStudiedText}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun QuickEntryCard(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
    }
}
