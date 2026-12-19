package com.zhixing.smartlearning.ui.student.analytics

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhixing.smartlearning.data.repository.AnalyticsRepository
import com.zhixing.smartlearning.data.model.FootprintBarPoint
import com.zhixing.smartlearning.data.model.FootprintData
import com.zhixing.smartlearning.data.model.FootprintDay
import com.zhixing.smartlearning.data.model.FootprintMonth
import com.zhixing.smartlearning.data.model.StudySessionRecord
import com.zhixing.smartlearning.ui.components.PageState
import com.zhixing.smartlearning.ui.components.PageStateContent
import com.zhixing.smartlearning.ui.student.home.SimpleTopBar
import kotlinx.coroutines.launch

private data class SessionDialogState(
    val title: String,
    val sessions: List<StudySessionRecord>
)

/** S29 学习足迹与时长统计：日/月热力图、每天/每周柱图、课程时长分布、日期明细。 */
@Composable
fun LearningFootprintScreen(
    onBack: () -> Unit,
    onOpenLesson: (courseId: String, lessonId: String) -> Unit,
    onOpenCourseAnalytics: (courseId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val courseOptions by AnalyticsRepository.courseOptions.collectAsState()
    var selectedCourseId by rememberSaveable { mutableStateOf<String?>(null) }
    var heatmapMode by rememberSaveable { mutableIntStateOf(0) } // 0 日 / 1 月
    var barMode by rememberSaveable { mutableIntStateOf(0) } // 0 每天 / 1 每周
    var pageState by remember { mutableStateOf<PageState<FootprintData>>(PageState.Loading) }
    var sessionDialog by remember { mutableStateOf<SessionDialogState?>(null) }

    suspend fun load() {
        pageState = PageState.Loading
        try {
            pageState = PageState.Success(AnalyticsRepository.getFootprint(selectedCourseId))
        } catch (e: Exception) {
            pageState = PageState.Error(e.message)
        }
    }

    LaunchedEffect(Unit) { AnalyticsRepository.loadCourseOptions() }
    LaunchedEffect(selectedCourseId) { load() }

    Column(modifier = modifier.fillMaxSize()) {
        SimpleTopBar(title = "学习足迹", onBack = onBack)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = selectedCourseId == null,
                    onClick = { selectedCourseId = null },
                    label = { Text(text = "全部课程") },
                    colors = footprintChipColors()
                )
            }
            items(courseOptions) { (courseId, title) ->
                FilterChip(
                    selected = selectedCourseId == courseId,
                    onClick = { selectedCourseId = courseId },
                    label = { Text(text = title) },
                    colors = footprintChipColors()
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        PageStateContent(
            state = pageState,
            modifier = Modifier.fillMaxSize(),
            onRetry = { scope.launch { load() } }
        ) { data ->
            FootprintContent(
                data = data,
                heatmapMode = heatmapMode,
                onHeatmapModeChange = { heatmapMode = it },
                barMode = barMode,
                onBarModeChange = { barMode = it },
                onShowSessions = { title, sessions ->
                    sessionDialog = SessionDialogState(title, sessions)
                },
                onOpenCourseAnalytics = onOpenCourseAnalytics
            )
        }
    }

    sessionDialog?.let { dialog ->
        SessionDetailDialog(
            state = dialog,
            onDismiss = { sessionDialog = null },
            onOpenLesson = { courseId, lessonId ->
                sessionDialog = null
                onOpenLesson(courseId, lessonId)
            }
        )
    }
}

@Composable
private fun footprintChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
    selectedLabelColor = MaterialTheme.colorScheme.primary,
    containerColor = MaterialTheme.colorScheme.surface,
    labelColor = MaterialTheme.colorScheme.onSurfaceVariant
)

@Composable
private fun FootprintContent(
    data: FootprintData,
    heatmapMode: Int,
    onHeatmapModeChange: (Int) -> Unit,
    barMode: Int,
    onBarModeChange: (Int) -> Unit,
    onShowSessions: (String, List<StudySessionRecord>) -> Unit,
    onOpenCourseAnalytics: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = data.totalMinutes.toString(),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    text = "分钟",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 2.dp)
                                )
                            }
                            Text(
                                text = "累计有效学习时长",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = data.activeDays.toString(),
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(
                                    text = "天",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 2.dp)
                                )
                            }
                            Text(
                                text = "活跃天数",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "统计只反映 App 有效记录，后台或暂停状态不计入有效时长",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "学习热力图",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = heatmapMode == 0,
                            onClick = { onHeatmapModeChange(0) },
                            label = { Text(text = "日") },
                            colors = footprintChipColors()
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        FilterChip(
                            selected = heatmapMode == 1,
                            onClick = { onHeatmapModeChange(1) },
                            label = { Text(text = "月") },
                            colors = footprintChipColors()
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    if (heatmapMode == 0) {
                        data.dayCells.chunked(7).forEach { row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                row.forEach { day ->
                                    HeatmapDayCell(
                                        day = day,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            onShowSessions(
                                                "${day.dateLabel} 学习明细",
                                                data.sessions.filter { it.dateKey == day.dateKey }
                                            )
                                        }
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "近 5 周（点击日期查看学习单元）",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        data.monthCells.chunked(4).forEach { row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                row.forEach { month ->
                                    HeatmapMonthCell(
                                        month = month,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            onShowSessions(
                                                "${month.label} 学习明细",
                                                data.sessions.filter { it.dateKey.startsWith(month.monthKey) }
                                            )
                                        }
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LegendDot(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f), label = "无记录")
                        LegendDot(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f), label = "零时长")
                        LegendDot(color = MaterialTheme.colorScheme.primaryContainer, label = "较少")
                        LegendDot(color = MaterialTheme.colorScheme.primary, label = "较多")
                    }
                }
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "学习时长统计",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = barMode == 0,
                            onClick = { onBarModeChange(0) },
                            label = { Text(text = "每天") },
                            colors = footprintChipColors()
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        FilterChip(
                            selected = barMode == 1,
                            onClick = { onBarModeChange(1) },
                            label = { Text(text = "每周") },
                            colors = footprintChipColors()
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    val bars = if (barMode == 0) data.dailyBars else data.weeklyBars
                    if (bars.all { it.minutes == 0 }) {
                        Text(
                            text = "暂无数据",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        DurationBarChart(
                            bars = bars.map { ChartBar(it.label, it.minutes) },
                            onBarClick = { index ->
                                bars.getOrNull(index)?.let { point ->
                                    onShowSessions(
                                        "${point.rangeLabel} 学习明细",
                                        data.sessions.filter { it.dateKey in point.dateKeys }
                                    )
                                }
                            }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "点击柱子可查看对应时段的学习明细",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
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
                        text = "按课程时长分布",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    if (data.courseShares.isEmpty()) {
                        Text(
                            text = "暂无数据",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val maxMinutes = (data.courseShares.maxOfOrNull { it.minutes } ?: 0).coerceAtLeast(1)
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            data.courseShares.forEach { share ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenCourseAnalytics(share.courseId) }
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = share.courseTitle,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${share.minutes} 分钟",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = { (share.minutes.toFloat() / maxMinutes).coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(10.dp)
                                            .clip(RoundedCornerShape(50)),
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.primaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "日期明细",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                val detailDays = data.dayCells
                    .filter { it.recordCount > 0 }
                    .sortedByDescending { it.dateKey }
                    .take(10)
                if (detailDays.isEmpty()) {
                    Text(
                        text = "暂无学习记录",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        detailDays.forEach { day ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onShowSessions(
                                            "${day.dateLabel} 学习明细",
                                            data.sessions.filter { it.dateKey == day.dateKey }
                                        )
                                    },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = day.dateLabel,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                        Text(
                                            text = "共 ${day.recordCount} 个学习单元",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = if (day.totalMinutes == 0) "零时长 0 分钟" else "${day.totalMinutes} 分钟",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (day.totalMinutes == 0) MaterialTheme.colorScheme.onSurfaceVariant
                                        else MaterialTheme.colorScheme.primary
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
                    }
                }
            }
        }
    }
}

@Composable
private fun HeatmapDayCell(
    day: FootprintDay,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val color = heatColor(recordCount = day.recordCount, minutes = day.totalMinutes)
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(6.dp))
            .background(color)
            .clickable(onClick = onClick)
    )
}

@Composable
private fun HeatmapMonthCell(
    month: FootprintMonth,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val color = heatColor(recordCount = month.recordCount, minutes = month.totalMinutes)
    val textColor = if (month.totalMinutes >= 60) Color.White else MaterialTheme.colorScheme.onBackground
    Box(
        modifier = modifier
            .aspectRatio(1.8f)
            .clip(RoundedCornerShape(8.dp))
            .background(color)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = month.label,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun heatColor(recordCount: Int, minutes: Int): Color {
    val scheme = MaterialTheme.colorScheme
    return when {
        recordCount == 0 -> scheme.surfaceVariant.copy(alpha = 0.6f)
        minutes == 0 -> scheme.primaryContainer.copy(alpha = 0.45f)
        minutes < 30 -> scheme.primaryContainer
        minutes < 60 -> scheme.primary.copy(alpha = 0.4f)
        else -> scheme.primary.copy(alpha = 0.8f)
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
        Spacer(modifier = Modifier.width(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SessionDetailDialog(
    state: SessionDialogState,
    onDismiss: () -> Unit,
    onOpenLesson: (courseId: String, lessonId: String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = state.title) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                if (state.sessions.isEmpty()) {
                    Text(
                        text = "该日期无学习记录",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val totalMinutes = state.sessions.sumOf { it.durationMinutes }
                    if (totalMinutes == 0) {
                        Text(
                            text = "有打开记录，但有效时长为 0 分钟",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    state.sessions.forEachIndexed { index, session ->
                        if (index > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenLesson(session.courseId, session.lessonId) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = session.lessonTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${session.courseTitle} · ${session.timeRange}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${session.durationMinutes} 分钟",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "点击学习单元可进入对应课时",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "关闭")
            }
        },
        containerColor = MaterialTheme.colorScheme.surface
    )
}
