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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhixing.smartlearning.data.model.TeacherCourse
import com.zhixing.smartlearning.data.model.TeacherCourseStatus
import com.zhixing.smartlearning.data.model.TeacherDashboard
import com.zhixing.smartlearning.data.repository.TeacherRepository
import com.zhixing.smartlearning.ui.components.PageState
import com.zhixing.smartlearning.ui.components.PageStateContent
import com.zhixing.smartlearning.ui.components.ZhxCard
import com.zhixing.smartlearning.ui.components.ZhxCover
import com.zhixing.smartlearning.ui.components.ZhxEmptyState
import com.zhixing.smartlearning.ui.components.ZhxSectionHeader
import com.zhixing.smartlearning.ui.components.ZhxStatTile
import com.zhixing.smartlearning.ui.components.ZhxTag
import com.zhixing.smartlearning.ui.student.profile.ProfileAvatar
import com.zhixing.smartlearning.ui.theme.BlueContainer
import com.zhixing.smartlearning.ui.theme.BrandInk
import com.zhixing.smartlearning.ui.theme.InfoContainer
import com.zhixing.smartlearning.ui.theme.PageBackground
import com.zhixing.smartlearning.ui.theme.SuccessContainer
import com.zhixing.smartlearning.ui.theme.SuccessGreen
import com.zhixing.smartlearning.ui.theme.TeacherHeroEnd
import com.zhixing.smartlearning.ui.theme.TeacherHeroStart
import com.zhixing.smartlearning.ui.theme.WarningAmber
import com.zhixing.smartlearning.ui.theme.WarningContainer
import com.zhixing.smartlearning.ui.theme.ZhxRadius
import com.zhixing.smartlearning.ui.theme.ZhxSpace
import kotlinx.coroutines.launch
import java.time.LocalTime

/**
 * T01 教师工作台：先给“今天要做什么”，再给教学概况与最近课程。
 * 所有数字来自 /teacher/dashboard 真实聚合，不含任何本地模拟。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherWorkbenchScreen(
    onOpenCourses: () -> Unit,
    onOpenStudents: () -> Unit,
    onOpenExams: () -> Unit,
    onOpenLive: () -> Unit,
    onOpenDiscussions: () -> Unit,
    onOpenCourseManage: (String) -> Unit,
    onCreateCourse: () -> Unit,
    onCreateExam: () -> Unit,
    onCreateLive: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val profile by TeacherRepository.profileFlow.collectAsState()
    var pageState by remember { mutableStateOf<PageState<TeacherDashboard>>(PageState.Loading) }
    var isRefreshing by remember { mutableStateOf(false) }

    suspend fun load(showLoading: Boolean = true) {
        if (showLoading) pageState = PageState.Loading
        try {
            pageState = PageState.Success(TeacherRepository.getDashboard())
        } catch (e: Exception) {
            pageState = PageState.Error(e.message)
        }
    }

    LaunchedEffect(Unit) { load() }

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

    Box(modifier = modifier.fillMaxSize().background(PageBackground)) {
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { refresh() },
            modifier = Modifier.fillMaxSize()
        ) {
            PageStateContent(
                state = pageState,
                modifier = Modifier.fillMaxSize(),
                onRetry = { scope.launch { load() } }
            ) { data ->
                val greeting = when (LocalTime.now().hour) {
                    in 5..11 -> "上午好"
                    in 12..17 -> "下午好"
                    else -> "晚上好"
                }
                val todoCount = data.pendingGrading + data.pendingDiscussions.size +
                    data.schedules.count { it.isExam.not() }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(ZhxSpace.md)
                ) {
                    item {
                        TeacherHero(
                            greeting = greeting,
                            name = data.teacherName,
                            avatarUri = profile?.avatarUri,
                            todoCount = todoCount,
                            weeklyLearning = data.weeklyLearningCount,
                            pendingGrading = data.pendingGrading,
                            liveCount = data.upcomingLiveCount,
                            hasUnread = data.pendingDiscussions.isNotEmpty(),
                            onBellClick = onOpenDiscussions
                        )
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(ZhxSpace.sm)) {
                            ZhxStatTile(
                                value = data.courseCount.toString(),
                                label = "我的课程",
                                icon = Icons.Outlined.School,
                                onClick = onOpenCourses,
                                modifier = Modifier.weight(1f)
                            )
                            ZhxStatTile(
                                value = data.studentCount.toString(),
                                label = "在读学生",
                                icon = Icons.Outlined.Groups,
                                tint = SuccessGreen,
                                container = SuccessContainer,
                                onClick = onOpenStudents,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(ZhxSpace.sm)) {
                            ZhxStatTile(
                                value = data.pendingGrading.toString(),
                                label = "待批阅答卷",
                                icon = Icons.Outlined.Assignment,
                                tint = WarningAmber,
                                container = WarningContainer,
                                onClick = onOpenExams,
                                modifier = Modifier.weight(1f)
                            )
                            ZhxStatTile(
                                value = data.upcomingLiveCount.toString(),
                                label = "直播安排",
                                icon = Icons.Outlined.LiveTv,
                                tint = BrandInk,
                                container = InfoContainer,
                                onClick = onOpenLive,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    item {
                        ZhxSectionHeader(
                            title = "今日待办",
                            subtitle = "考试、直播与待批阅事项，按时间排序",
                            actionText = if (data.pendingGrading > 0) "去批阅" else null,
                            onAction = if (data.pendingGrading > 0) onOpenExams else null
                        )
                        ZhxCard(contentPadding = 0) {
                            if (data.pendingGrading > 0) {
                                TodoRow(
                                    icon = Icons.Outlined.Assignment,
                                    tint = WarningAmber,
                                    title = "有 ${data.pendingGrading} 份答卷等待批阅",
                                    subtitle = "主观题需人工评分后才能发布成绩",
                                    trailing = "待处理",
                                    trailingColor = WarningAmber,
                                    trailingBg = WarningContainer,
                                    onClick = onOpenExams
                                )
                            }
                            val schedules = data.schedules.take(4)
                            schedules.forEachIndexed { index, item ->
                                if (index > 0 || data.pendingGrading > 0) {
                                    HorizontalDividerLine()
                                }
                                TodoRow(
                                    icon = if (item.isExam) Icons.Outlined.Assignment else Icons.Outlined.LiveTv,
                                    tint = if (item.isExam) BrandInk else SuccessGreen,
                                    title = item.title,
                                    subtitle = "${item.courseTitle} · ${item.timeText}",
                                    trailing = if (item.isExam) "考试" else "直播",
                                    trailingColor = if (item.isExam) BrandInk else SuccessGreen,
                                    trailingBg = if (item.isExam) InfoContainer else SuccessContainer,
                                    onClick = if (item.isExam) onOpenExams else onOpenLive
                                )
                            }
                            if (data.pendingGrading == 0 && schedules.isEmpty()) {
                                ZhxEmptyState(
                                    title = "今天没有待办",
                                    description = "可以准备一节新课，或安排一次直播答疑",
                                    icon = Icons.Outlined.TaskAlt,
                                    actionText = "创建课程",
                                    onAction = onCreateCourse
                                )
                            }
                        }
                    }
                    item {
                        ZhxSectionHeader(title = "常用操作", subtitle = "高频教学动作一步直达")
                        Row(horizontalArrangement = Arrangement.spacedBy(ZhxSpace.sm)) {
                            QuickAction(
                                label = "建课程", icon = Icons.Outlined.School,
                                onClick = onCreateCourse, modifier = Modifier.weight(1f)
                            )
                            QuickAction(
                                label = "建考试", icon = Icons.Outlined.Assignment,
                                onClick = onCreateExam, modifier = Modifier.weight(1f)
                            )
                            QuickAction(
                                label = "开直播", icon = Icons.Outlined.LiveTv,
                                onClick = onCreateLive, modifier = Modifier.weight(1f)
                            )
                            QuickAction(
                                label = "看学情", icon = Icons.Outlined.Groups,
                                onClick = onOpenStudents, modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    item {
                        ZhxSectionHeader(
                            title = "最近课程",
                            subtitle = "按更新时间排序",
                            actionText = "全部课程",
                            onAction = onOpenCourses
                        )
                        if (data.recentCourses.isEmpty()) {
                            ZhxCard {
                                ZhxEmptyState(
                                    title = "还没有课程",
                                    description = "创建第一门课程后即可上传章节、视频与课件",
                                    icon = Icons.Outlined.School,
                                    actionText = "创建课程",
                                    onAction = onCreateCourse
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(ZhxSpace.sm)) {
                                data.recentCourses.forEach { course ->
                                    RecentCourseRow(
                                        course = course,
                                        onClick = { onOpenCourseManage(course.id) }
                                    )
                                }
                            }
                        }
                    }
                    item {
                        ZhxSectionHeader(
                            title = "待回复讨论",
                            subtitle = if (data.pendingDiscussions.isEmpty()) "学生提问已全部回复" else "学生提问后 24 小时内回复体验最佳",
                            actionText = if (data.pendingDiscussions.isEmpty()) null else "查看全部",
                            onAction = if (data.pendingDiscussions.isEmpty()) null else onOpenDiscussions
                        )
                        ZhxCard(contentPadding = 0) {
                            if (data.pendingDiscussions.isEmpty()) {
                                ZhxEmptyState(
                                    title = "暂无待回复讨论",
                                    description = "学生发帖后会出现在这里",
                                    icon = Icons.Outlined.NotificationsNone
                                )
                            } else {
                                data.pendingDiscussions.take(3).forEachIndexed { index, item ->
                                    if (index > 0) HorizontalDividerLine()
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenDiscussions() }
                                            .padding(horizontal = 14.dp, vertical = 12.dp)
                                    ) {
                                        Text(
                                            text = item.content,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "${item.courseTitle} · ${item.author} · ${item.createdAt}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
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
}

@Composable
private fun TeacherHero(
    greeting: String,
    name: String,
    avatarUri: String?,
    todoCount: Int,
    weeklyLearning: Int,
    pendingGrading: Int,
    liveCount: Int,
    hasUnread: Boolean,
    onBellClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(ZhxRadius.xl))
            .background(Brush.linearGradient(listOf(TeacherHeroStart, TeacherHeroEnd)))
            .padding(horizontal = 18.dp, vertical = 18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProfileAvatar(avatarUri = avatarUri, size = 44.dp)
            Spacer(Modifier.width(ZhxSpace.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$greeting，$name",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (todoCount > 0) "今天有 $todoCount 项教学待办" else "今天没有待办，可以专注备课",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
            IconButton(onClick = onBellClick) {
                Box(modifier = Modifier.size(26.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Outlined.NotificationsNone,
                        contentDescription = "消息",
                        tint = Color.White
                    )
                    if (hasUnread) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFFB4A2))
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(ZhxSpace.lg))
        Row(horizontalArrangement = Arrangement.spacedBy(ZhxSpace.lg)) {
            HeroMetric("本周学习", "${weeklyLearning}次")
            HeroMetric("待批阅", "${pendingGrading}份")
            HeroMetric("直播安排", "${liveCount}场")
        }
    }
}

@Composable
private fun HeroMetric(label: String, value: String) {
    Column {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.75f)
        )
    }
}

@Composable
private fun QuickAction(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(ZhxRadius.md)
    Column(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(ZhxRadius.sm))
                .background(BlueContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = BrandInk, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
private fun TodoRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    trailing: String,
    trailingColor: Color,
    trailingBg: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(ZhxSpace.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(ZhxSpace.sm))
        ZhxTag(text = trailing, color = trailingColor, background = trailingBg)
    }
}

@Composable
private fun RecentCourseRow(course: TeacherCourse, onClick: () -> Unit) {
    ZhxCard(onClick = onClick, contentPadding = 12) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ZhxCover(
                url = coverImageUrl(course.coverImg),
                title = course.title,
                modifier = Modifier
                    .width(92.dp)
                    .height(58.dp),
                corner = 10
            )
            Spacer(Modifier.width(ZhxSpace.md))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = course.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "${course.category} · ${course.level} · ${course.studentCount} 人学习",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ZhxTag(
                        text = course.status.label,
                        color = statusColor(course.status),
                        background = statusBg(course.status)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "更新于 ${course.updatedAt}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            Icon(
                Icons.Outlined.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun statusColor(status: TeacherCourseStatus): Color = when (status) {
    TeacherCourseStatus.PUBLISHED -> SuccessGreen
    TeacherCourseStatus.DRAFT -> WarningAmber
    TeacherCourseStatus.UNPUBLISHED -> BrandInk
}

private fun statusBg(status: TeacherCourseStatus): Color = when (status) {
    TeacherCourseStatus.PUBLISHED -> SuccessContainer
    TeacherCourseStatus.DRAFT -> WarningContainer
    TeacherCourseStatus.UNPUBLISHED -> InfoContainer
}

@Composable
private fun HorizontalDividerLine() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    )
}

@Suppress("unused")
private val unusedAccessTime = Icons.Outlined.AccessTime

