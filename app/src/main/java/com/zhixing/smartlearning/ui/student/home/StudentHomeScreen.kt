package com.zhixing.smartlearning.ui.student.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Color
import com.zhixing.smartlearning.ui.theme.BrandInk
import com.zhixing.smartlearning.ui.theme.CardStroke
import com.zhixing.smartlearning.ui.theme.StudentHeroEnd
import com.zhixing.smartlearning.ui.theme.StudentHeroStart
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhixing.smartlearning.R
import com.zhixing.smartlearning.data.auth.AuthServiceLocator
import com.zhixing.smartlearning.data.repository.HomeRepository
import com.zhixing.smartlearning.data.model.Announcement
import com.zhixing.smartlearning.data.model.ContinueLearningItem
import com.zhixing.smartlearning.data.model.Course
import com.zhixing.smartlearning.data.model.StudentHomeData
import com.zhixing.smartlearning.data.model.StudyStats
import com.zhixing.smartlearning.data.model.StudyTodo
import com.zhixing.smartlearning.data.model.TodoType
import com.zhixing.smartlearning.ui.components.PageState
import com.zhixing.smartlearning.ui.components.PageStateContent
import com.zhixing.smartlearning.ui.student.course.FloatingAiAssistantButton
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.util.Locale

/**
 * 学生端首页：问候栏、学习统计、继续学习、学习待办、最新公告、猜你喜欢、悬浮 AI 助教。
 * 数据全部来自后端 `/home` 聚合接口（经 [HomeRepository] 映射），无本地假数据。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentHomeScreen(
    onOpenVideo: (courseId: String, lessonId: String) -> Unit,
    onOpenTask: (taskId: String) -> Unit,
    onOpenAllTasks: () -> Unit,
    onOpenAnnouncement: (announcementId: String) -> Unit,
    onOpenAllAnnouncements: () -> Unit,
    onOpenCourse: (courseId: String) -> Unit,
    onOpenCourses: () -> Unit,
    onOpenStudy: () -> Unit,
    onOpenAiAssistant: (courseId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var pageState by remember { mutableStateOf<PageState<StudentHomeData>>(PageState.Loading) }
    var isRefreshing by remember { mutableStateOf(false) }

    suspend fun load() {
        pageState = PageState.Loading
        try {
            pageState = PageState.Success(HomeRepository.getHomeData())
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
                pageState = PageState.Success(HomeRepository.getHomeData())
            } catch (e: Exception) {
                pageState = PageState.Error(e.message)
            } finally {
                isRefreshing = false
            }
        }
    }

    val homeData = (pageState as? PageState.Success)?.data
    val aiCourseId = homeData?.continueLearning?.courseId
        ?: homeData?.recommendations?.firstOrNull()?.id
        ?: ""
    val displayName = AuthServiceLocator.sessionManager.currentSession()
        ?.user?.displayName
        ?.takeIf { it.isNotBlank() }
        ?: "同学"

    Box(modifier = modifier.fillMaxSize()) {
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
                HomeContent(
                    displayName = displayName,
                    data = data,
                    onOpenVideo = onOpenVideo,
                    onOpenTask = onOpenTask,
                    onOpenAllTasks = onOpenAllTasks,
                    onOpenAnnouncement = onOpenAnnouncement,
                    onOpenAllAnnouncements = onOpenAllAnnouncements,
                    onOpenCourse = onOpenCourse,
                    onOpenCourses = onOpenCourses,
                    onOpenStudy = onOpenStudy
                )
            }
        }
        if (homeData != null) {
            FloatingAiAssistantButton(
                onClick = { onOpenAiAssistant(aiCourseId) },
                draggable = false,
                initialFraction = 0.62f
            )
        }
    }
}

@Composable
private fun HomeContent(
    displayName: String,
    data: StudentHomeData,
    onOpenVideo: (String, String) -> Unit,
    onOpenTask: (String) -> Unit,
    onOpenAllTasks: () -> Unit,
    onOpenAnnouncement: (String) -> Unit,
    onOpenAllAnnouncements: () -> Unit,
    onOpenCourse: (String) -> Unit,
    onOpenCourses: () -> Unit,
    onOpenStudy: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            GreetingBar(
                displayName = displayName,
                unreadCount = data.unreadCount,
                onBellClick = onOpenAllAnnouncements
            )
        }
        item { StatsRow(stats = data.stats) }
        item {
            ContinueLearnSection(
                data = data,
                onOpenVideo = onOpenVideo,
                onOpenStudy = onOpenStudy,
                onOpenCourses = onOpenCourses
            )
        }
        item {
            TodoSection(
                todos = data.todos,
                onOpenTask = onOpenTask,
                onOpenAllTasks = onOpenAllTasks
            )
        }
        item {
            AnnouncementSection(
                announcements = data.announcements,
                onOpenAnnouncement = onOpenAnnouncement,
                onOpenMore = onOpenAllAnnouncements
            )
        }
        item {
            RecommendationSection(
                courses = data.recommendations,
                onOpenCourse = onOpenCourse,
                onOpenMore = onOpenCourses
            )
        }
    }
}

@Composable
private fun GreetingBar(displayName: String, unreadCount: Int, onBellClick: () -> Unit) {
    val greetingRes = remember {
        if (LocalTime.now().hour < 12) R.string.home_greeting_morning else R.string.home_greeting_afternoon
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.linearGradient(
                    listOf(StudentHeroStart, StudentHeroEnd)
                )
            )
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = displayName.take(1),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${stringResource(greetingRes)}，$displayName",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.home_greeting_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.85f)
            )
        }
        IconButton(onClick = onBellClick) {
            Box(
                modifier = Modifier.size(28.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.NotificationsNone,
                    contentDescription = stringResource(R.string.home_notification_desc),
                    tint = Color.White
                )
                if (unreadCount > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFFB4A2))
                    )
                }
            }
        }
    }
}

@Composable
private fun StatsRow(stats: StudyStats) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StatCard(
            label = stringResource(R.string.home_stat_today_study),
            value = stats.todayStudyMinutes.toString(),
            unit = stringResource(R.string.home_stat_minutes),
            modifier = Modifier.weight(1f)
        )
        StatCard(
            label = stringResource(R.string.home_stat_pending_tasks),
            value = stats.pendingTaskCount.toString(),
            unit = stringResource(R.string.home_stat_items),
            modifier = Modifier.weight(1f)
        )
        StatCard(
            label = stringResource(R.string.home_stat_learning_courses),
            value = stats.courseCount.toString(),
            unit = stringResource(R.string.home_stat_courses),
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun StatCard(label: String, value: String, unit: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, CardStroke, RoundedCornerShape(14.dp))
            .padding(vertical = 12.dp, horizontal = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = BrandInk
            )
            Spacer(modifier = Modifier.width(2.dp))
            Text(
                text = unit,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}
@Composable
private fun SectionHeader(title: String, actionText: String? = null, onAction: (() -> Unit)? = null) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f)
        )
        if (actionText != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(text = actionText, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun ContinueLearnSection(
    data: StudentHomeData,
    onOpenVideo: (String, String) -> Unit,
    onOpenStudy: () -> Unit,
    onOpenCourses: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SectionHeader(
            title = stringResource(R.string.home_section_continue),
            actionText = stringResource(R.string.home_action_view_more),
            onAction = onOpenStudy
        )
        val continueItem = data.continueLearning
        if (data.stats.courseCount == 0 || continueItem == null) {
            CourseGuideCard(onOpenCourses = onOpenCourses)
        } else {
            ContinueCard(item = continueItem, onClick = { onOpenVideo(continueItem.courseId, continueItem.lessonId) })
        }
    }
}

@Composable
private fun ContinueCard(item: ContinueLearningItem, onClick: () -> Unit) {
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
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.PlayCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.courseTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = item.chapterTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { item.progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primaryContainer
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(
                        R.string.home_last_watched,
                        formatDuration(item.lastPositionSeconds)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = stringResource(R.string.home_continue_desc),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CourseGuideCard(onOpenCourses: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.home_no_course_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.home_no_course_message),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onOpenCourses,
                shape = RoundedCornerShape(50)
            ) {
                Text(text = stringResource(R.string.home_action_discover_courses))
            }
        }
    }
}

@Composable
private fun TodoSection(
    todos: List<StudyTodo>,
    onOpenTask: (String) -> Unit,
    onOpenAllTasks: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SectionHeader(
            title = stringResource(R.string.home_section_todos),
            actionText = stringResource(R.string.home_action_view_all),
            onAction = onOpenAllTasks
        )
        if (todos.isEmpty()) {
            EmptyHintCard(text = stringResource(R.string.home_todo_empty))
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column {
                    todos.sortedBy { it.deadlineAtMillis }.take(3).forEachIndexed { index, todo ->
                        if (index > 0) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                        }
                        TodoRow(todo = todo, onClick = { onOpenTask(todo.id) })
                    }
                }
            }
        }
    }
}

@Composable
internal fun TodoRow(todo: StudyTodo, onClick: () -> Unit) {
    val icon = todoTypeIcon(todo.type)
    val typeLabel = todoTypeLabel(todo.type)
    val iconContainer = if (todo.urgent) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val iconTint = if (todo.urgent) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.primary
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(iconContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = typeLabel,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = todo.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "$typeLabel · ${todo.deadlineText}",
                style = MaterialTheme.typography.bodySmall,
                color = if (todo.urgent) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun todoTypeIcon(type: TodoType): ImageVector = when (type) {
    TodoType.ASSIGNMENT -> Icons.Outlined.Assignment
    TodoType.EXAM -> Icons.Outlined.EventNote
    TodoType.VIDEO -> Icons.Outlined.PlayCircle
}

@Composable
internal fun todoTypeLabel(type: TodoType): String = when (type) {
    TodoType.ASSIGNMENT -> stringResource(R.string.home_todo_assignment)
    TodoType.EXAM -> stringResource(R.string.home_todo_exam)
    TodoType.VIDEO -> stringResource(R.string.home_todo_video)
}

@Composable
private fun AnnouncementSection(
    announcements: List<Announcement>,
    onOpenAnnouncement: (String) -> Unit,
    onOpenMore: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SectionHeader(
            title = stringResource(R.string.home_section_announcements),
            actionText = stringResource(R.string.home_action_more),
            onAction = onOpenMore
        )
        if (announcements.isEmpty()) {
            EmptyHintCard(text = stringResource(R.string.home_announcement_empty))
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column {
                    announcements.take(3).forEachIndexed { index, announcement ->
                        if (index > 0) {
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenAnnouncement(announcement.id) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = announcement.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = announcement.publishedAt,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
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

@Composable
private fun RecommendationSection(
    courses: List<Course>,
    onOpenCourse: (String) -> Unit,
    onOpenMore: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionHeader(
            title = stringResource(R.string.home_section_recommendations),
            actionText = stringResource(R.string.home_action_view_more),
            onAction = onOpenMore
        )
        Text(
            text = stringResource(R.string.home_recommendation_reason),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (courses.isEmpty()) {
            CourseGuideCard(onOpenCourses = onOpenMore)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                courses.chunked(2).forEach { rowCourses ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowCourses.forEach { course ->
                            RecommendedCourseCard(
                                course = course,
                                onClick = { onOpenCourse(course.id) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowCourses.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecommendedCourseCard(
    course: Course,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column {
            RecommendedCourseCover(course = course)
            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = course.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = course.teacher,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun RecommendedCourseCover(course: Course) {
    val context = LocalContext.current
    val coverResId = remember(course.id) {
        val resName = course.id.lowercase().replace(Regex("[^a-z0-9_]"), "_")
        // 纯数字 ID 会被 getIdentifier 误当成资源 ID 解析，这里只查找旧式带字母的资源名
        if (resName.any { it in 'a'..'z' }) {
            context.resources.getIdentifier(resName, "drawable", context.packageName)
        } else {
            0
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.surfaceVariant
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        if (coverResId != 0) {
            Image(
                painter = painterResource(coverResId),
                contentDescription = stringResource(R.string.courses_cover_desc),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.AutoStories,
                contentDescription = stringResource(R.string.courses_cover_desc),
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                modifier = Modifier.size(32.dp)
            )
        }
    }
}

@Composable
private fun EmptyHintCard(text: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp, horizontal = 16.dp)
        )
    }
}

private fun formatDuration(totalSeconds: Int): String {
    val safeSeconds = totalSeconds.coerceAtLeast(0)
    val minutes = safeSeconds / 60
    val seconds = safeSeconds % 60
    return String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
}
