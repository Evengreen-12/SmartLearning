package com.zhixing.smartlearning.ui.student.course

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zhixing.smartlearning.R
import com.zhixing.smartlearning.data.mock.MockCourseContentRepository
import com.zhixing.smartlearning.data.model.Chapter
import com.zhixing.smartlearning.data.model.CourseDetail
import com.zhixing.smartlearning.data.model.EnrollmentStatus
import com.zhixing.smartlearning.data.model.Lesson
import com.zhixing.smartlearning.ui.components.PageState
import com.zhixing.smartlearning.ui.components.PageStateContent
import com.zhixing.smartlearning.ui.components.ZhxPrimaryButton
import kotlinx.coroutines.launch

private data class CourseDetailData(
    val detail: CourseDetail,
    val chapters: List<Chapter>,
    val enrollment: EnrollmentStatus
)

/**
 * 学生端课程详情页：课程介绍、章节结构、订阅入口、讨论区 / AI 助教入口。
 *
 * 数据请求位置（真实实现）：
 * - GET /courses/{id}、GET chapters、GET enrollment status 见 [load]
 * - POST enroll 见 [enroll]
 * 订阅与观看权限最终以服务端校验为准，前端仅做体验控制。
 */
@Composable
fun CourseDetailScreen(
    courseId: String,
    onBack: () -> Unit,
    onLessonClick: (courseId: String, lessonId: String) -> Unit,
    onOpenMore: (courseId: String) -> Unit,
    onOpenAiAssistant: (courseId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val enrollFailedText = stringResource(R.string.course_enroll_failed)
    val needSubscribeText = stringResource(R.string.course_need_subscribe)

    var pageState by remember { mutableStateOf<PageState<CourseDetailData>>(PageState.Loading) }
    var enrolling by remember { mutableStateOf(false) }

    suspend fun load() {
        pageState = PageState.Loading
        try {
            val detail = MockCourseContentRepository.getCourseDetail(courseId)
            val chapters = MockCourseContentRepository.getChapters(courseId)
            val enrollment = MockCourseContentRepository.getEnrollmentStatus(courseId)
            pageState = if (chapters.isEmpty()) {
                PageState.Empty
            } else {
                PageState.Success(CourseDetailData(detail, chapters, enrollment))
            }
        } catch (e: Exception) {
            pageState = PageState.Error(e.message)
        }
    }

    LaunchedEffect(courseId) { load() }

    fun enroll() {
        if (enrolling) return
        enrolling = true
        scope.launch {
            try {
                // POST enroll；成功后刷新订阅状态
                MockCourseContentRepository.enroll(courseId)
                val current = (pageState as? PageState.Success)?.data
                if (current != null) {
                    pageState = PageState.Success(current.copy(enrollment = EnrollmentStatus.SUBSCRIBED))
                }
            } catch (_: Exception) {
                snackbarHostState.showSnackbar(enrollFailedText)
            } finally {
                enrolling = false
            }
        }
    }

    val successData = (pageState as? PageState.Success)?.data
    val subscribed = successData?.enrollment == EnrollmentStatus.SUBSCRIBED

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CourseDetailTopBar(
                onBack = onBack,
                onOpenMore = { onOpenMore(courseId) }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (successData != null) {
                Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                    ) {
                        ZhxPrimaryButton(
                            text = stringResource(
                                if (subscribed) R.string.course_continue_learning
                                else R.string.course_subscribe
                            ),
                            enabled = !enrolling,
                            onClick = {
                                if (subscribed) {
                                    val firstLessonId = successData.chapters
                                        .firstOrNull()?.lessons?.firstOrNull()?.id
                                    if (firstLessonId != null) {
                                        onLessonClick(courseId, firstLessonId)
                                    }
                                } else {
                                    enroll()
                                }
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            PageStateContent(
                state = pageState,
                modifier = Modifier.fillMaxSize(),
                onRetry = { scope.launch { load() } }
            ) { data ->
                CourseDetailContent(
                    data = data,
                    onLessonPlay = { lessonId ->
                        if (data.enrollment == EnrollmentStatus.SUBSCRIBED) {
                            onLessonClick(courseId, lessonId)
                        } else {
                            scope.launch { snackbarHostState.showSnackbar(needSubscribeText) }
                        }
                    }
                )
            }
            if (successData != null) {
                FloatingAiAssistantButton(
                    onClick = { onOpenAiAssistant(courseId) }
                )
            }
        }
    }
}

@Composable
private fun CourseDetailTopBar(onBack: () -> Unit, onOpenMore: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
                tint = MaterialTheme.colorScheme.onBackground
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = stringResource(R.string.title_course_detail),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.weight(1f))
        TextButton(onClick = onOpenMore) {
            Text(
                text = stringResource(R.string.home_action_more),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun CourseDetailContent(
    data: CourseDetailData,
    onLessonPlay: (String) -> Unit
) {
    var expandedChapters by remember { mutableStateOf(setOf<String>()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 20.dp)
    ) {
        CourseCoverBanner(courseId = data.detail.id)

        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = data.detail.title,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = data.detail.teacher,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
            SectionTitle(stringResource(R.string.course_section_intro))
            Text(
                text = data.detail.description,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(modifier = Modifier.height(16.dp))
            SectionTitle(stringResource(R.string.course_section_objectives))
            data.detail.objectives.forEach { objective ->
                Row(modifier = Modifier.padding(vertical = 3.dp)) {
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = objective,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            SectionTitle(stringResource(R.string.course_section_difficulty))
            Text(
                text = data.detail.difficulty,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(20.dp))
            SectionTitle(stringResource(R.string.course_chapters))
            data.chapters.forEach { chapter ->
                ChapterItem(
                    chapter = chapter,
                    expanded = chapter.id in expandedChapters,
                    onToggle = {
                        expandedChapters = if (chapter.id in expandedChapters) {
                            expandedChapters - chapter.id
                        } else {
                            expandedChapters + chapter.id
                        }
                    },
                    onLessonPlay = onLessonPlay
                )
            }
        }
    }
}

@Composable
private fun CourseCoverBanner(courseId: String) {
    val context = LocalContext.current
    val coverResId = remember(courseId) {
        val resName = courseId.lowercase().replace(Regex("[^a-z0-9_]"), "_")
        context.resources.getIdentifier(resName, "drawable", context.packageName)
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
            )
    ) {
        if (coverResId != 0) {
            Image(
                painter = painterResource(coverResId),
                contentDescription = stringResource(R.string.courses_cover_desc),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun ChapterItem(
    chapter: Chapter,
    expanded: Boolean,
    onToggle: () -> Unit,
    onLessonPlay: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onToggle)
                .padding(horizontal = 8.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = chapter.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = stringResource(R.string.course_lesson_count, chapter.lessons.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(start = 4.dp)) {
                chapter.lessons.forEach { lesson ->
                    LessonRow(lesson = lesson, onClick = { onLessonPlay(lesson.id) })
                }
            }
        }
    }
}

@Composable
private fun LessonRow(lesson: Lesson, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.PlayCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = lesson.title,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = stringResource(
                R.string.course_lesson_duration,
                (lesson.durationSeconds / 60).coerceAtLeast(1)
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
