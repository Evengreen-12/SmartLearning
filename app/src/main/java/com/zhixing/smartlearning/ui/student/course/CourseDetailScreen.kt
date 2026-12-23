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
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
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
import coil.compose.SubcomposeAsyncImage
import com.zhixing.smartlearning.R
import com.zhixing.smartlearning.data.remote.ReviewDto
import com.zhixing.smartlearning.data.repository.AssetsRepository
import com.zhixing.smartlearning.data.repository.CommerceRepository
import com.zhixing.smartlearning.data.repository.CourseContentRepository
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
    val context = androidx.compose.ui.platform.LocalContext.current

    var pageState by remember { mutableStateOf<PageState<CourseDetailData>>(PageState.Loading) }
    var enrolling by remember { mutableStateOf(false) }
    var payDialog by remember { mutableStateOf<Pair<String, String>?>(null) } // (title, orderNo)
    // 收藏态：favoriteId 非空表示已收藏；收藏会同时写入推荐用的行为埋点
    var favoriteId by remember { mutableStateOf<String?>(null) }
    var favoriteBusy by remember { mutableStateOf(false) }
    val favoritedText = stringResource(R.string.course_favorite_added)
    val unfavoritedText = stringResource(R.string.course_favorite_removed)

    suspend fun loadFavorite() {
        favoriteId = runCatching {
            AssetsRepository.getFavorites().firstOrNull { it.courseId == courseId }?.id
        }.getOrNull()
    }

    suspend fun load() {
        pageState = PageState.Loading
        try {
            val detail = CourseContentRepository.getCourseDetail(courseId)
            val chapters = CourseContentRepository.getChapters(courseId)
            val enrollment = CourseContentRepository.getEnrollmentStatus(courseId)
            pageState = if (chapters.isEmpty()) {
                PageState.Empty
            } else {
                PageState.Success(CourseDetailData(detail, chapters, enrollment))
            }
        } catch (e: Exception) {
            pageState = PageState.Error(e.message)
        }
    }

    LaunchedEffect(courseId) {
        load()
        loadFavorite()
    }

    fun toggleFavorite() {
        if (favoriteBusy) return
        favoriteBusy = true
        scope.launch {
            // 先完成请求并释放 busy，再弹提示：showSnackbar 会挂起约 4 秒，
            // 若在 try 内直接调用会让 favoriteBusy 长时间为 true，把后续点击吞掉。
            val message = try {
                val currentId = favoriteId
                if (currentId == null) {
                    val detail = (pageState as? PageState.Success)?.data?.detail
                    val added = AssetsRepository.addFavorite(
                        courseId = courseId,
                        title = detail?.title,
                        summary = detail?.description?.take(200)
                    )
                    favoriteId = added.id
                    favoritedText
                } else {
                    AssetsRepository.cancelFavorite(currentId)
                    favoriteId = null
                    unfavoritedText
                }
            } catch (e: Exception) {
                e.message ?: favoritedText
            } finally {
                favoriteBusy = false
            }
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    fun enroll() {
        if (enrolling) return
        enrolling = true
        scope.launch {
            var errorMessage: String? = null
            try {
                // 免费课程订阅；付费课程不可通过 enroll 绕过购买
                val detail = (pageState as? PageState.Success)?.data?.detail
                if (detail != null && detail.courseType == "paid" && !detail.buyStatus) {
                    // 付费课程：下单 → 弹支付确认
                    val order = CommerceRepository.createOrder(courseId)
                    payDialog = (detail.title) to order.orderNo
                } else {
                    CommerceRepository.subscribe(courseId)
                    load()
                }
            } catch (e: Exception) {
                errorMessage = e.message ?: enrollFailedText
            } finally {
                enrolling = false
            }
            // 提示放在释放 enrolling 之后，避免 showSnackbar 挂起期间吞掉重复点击
            errorMessage?.let { snackbarHostState.showSnackbar(it) }
        }
    }

    fun confirmPay(orderNo: String) {
        scope.launch {
            runCatching { CommerceRepository.payOrder(orderNo) }
                .onSuccess {
                    payDialog = null
                    load()
                    android.widget.Toast.makeText(
                        context,
                        context.getString(R.string.courses_pay_success),
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
                .onFailure {
                    android.widget.Toast.makeText(
                        context,
                        it.message ?: context.getString(R.string.review_failed),
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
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
                onOpenMore = { onOpenMore(courseId) },
                favorited = favoriteId != null,
                onToggleFavorite = ::toggleFavorite
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (successData != null) {
                val detail = successData.detail
                val paid = detail.courseType == "paid"
                val hasAccess = detail.buyStatus || (!paid && subscribed)
                Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                    ) {
                        ZhxPrimaryButton(
                            text = when {
                                hasAccess -> stringResource(R.string.course_continue_learning)
                                paid -> stringResource(R.string.courses_btn_buy) + " · " +
                                    stringResource(R.string.courses_price, detail.price)
                                else -> stringResource(R.string.course_subscribe)
                            },
                            enabled = !enrolling,
                            onClick = {
                                if (hasAccess) {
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
                val detail = data.detail
                val paid = detail.courseType == "paid"
                val hasAccess = detail.buyStatus || (!paid && data.enrollment == EnrollmentStatus.SUBSCRIBED)
                CourseDetailContent(
                    data = data,
                    onLessonPlay = { lessonId ->
                        if (hasAccess) {
                            onLessonClick(courseId, lessonId)
                        } else if (paid) {
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    context.getString(R.string.course_need_buy)
                                )
                            }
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

    // 模拟支付弹窗
    payDialog?.let { (title, orderNo) ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { payDialog = null },
            title = { Text(text = stringResource(R.string.courses_pay_title)) },
            text = {
                Column {
                    Text(text = title, style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(
                            R.string.courses_pay_amount,
                            (successData?.detail?.price ?: "0")
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { confirmPay(orderNo) }) {
                    Text(text = stringResource(R.string.courses_pay_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { payDialog = null }) {
                    Text(text = stringResource(R.string.courses_pay_cancel))
                }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }
}




@Composable
private fun CourseDetailTopBar(
    onBack: () -> Unit,
    onOpenMore: () -> Unit,
    favorited: Boolean,
    onToggleFavorite: () -> Unit
) {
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
        IconButton(onClick = onToggleFavorite) {
            Icon(
                imageVector = if (favorited) Icons.Outlined.Favorite
                else Icons.Outlined.FavoriteBorder,
                contentDescription = stringResource(
                    if (favorited) R.string.course_favorite_remove
                    else R.string.course_favorite_add
                ),
                tint = if (favorited) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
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
        CourseCoverBanner(coverUrl = data.detail.coverUrl)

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
                Spacer(modifier = Modifier.width(12.dp))
                if (data.detail.courseType == "paid") {
                    Text(
                        text = stringResource(R.string.courses_price, data.detail.price),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Text(
                        text = stringResource(R.string.courses_type_free),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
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

            Spacer(modifier = Modifier.height(20.dp))
            ReviewSection(
                courseId = data.detail.id,
                canReview = data.detail.subscribed || data.detail.buyStatus
            )
        }
    }
}

@Composable
private fun CourseCoverBanner(coverUrl: String?) {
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
        if (coverUrl.isNullOrBlank()) {
            Text(
                text = stringResource(R.string.courses_no_cover),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            SubcomposeAsyncImage(
                model = coverUrl,
                contentDescription = stringResource(R.string.courses_cover_desc),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                error = {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.courses_no_cover),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }
    }
}

/** 课程评价板块：星级打分 + 评价列表；仅已订阅/已购买可发布。 */
@Composable
private fun ReviewSection(courseId: String, canReview: Boolean) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var reviews by remember { mutableStateOf<List<ReviewDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var starScore by remember { mutableStateOf(5) }
    var reviewText by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }

    suspend fun loadReviews() {
        loading = true
        runCatching { CommerceRepository.getReviews(courseId) }
            .onSuccess { reviews = it }
        loading = false
    }

    LaunchedEffect(courseId) { loadReviews() }

    Column {
        SectionTitle(stringResource(R.string.review_section_title))
        if (loading) {
            Text(
                text = stringResource(R.string.review_loading),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else if (reviews.isEmpty()) {
            Text(
                text = stringResource(R.string.review_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            reviews.forEach { review -> ReviewItem(review) }
        }

        if (canReview) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.review_write_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row {
                (1..5).forEach { star ->
                    Text(
                        text = if (star <= starScore) "★" else "☆",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clickable { starScore = star }
                            .padding(end = 4.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            androidx.compose.material3.OutlinedTextField(
                value = reviewText,
                onValueChange = { reviewText = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(text = stringResource(R.string.review_input_hint)) },
                minLines = 2
            )
            Spacer(modifier = Modifier.height(8.dp))
            androidx.compose.material3.Button(
                onClick = {
                    if (submitting || reviewText.isBlank()) return@Button
                    submitting = true
                    scope.launch {
                        runCatching {
                            CommerceRepository.submitReview(courseId, starScore, reviewText.trim())
                        }.onSuccess {
                            reviewText = ""
                            starScore = 5
                            loadReviews()
                            android.widget.Toast.makeText(
                                context,
                                context.getString(R.string.review_submitted),
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }.onFailure {
                            android.widget.Toast.makeText(
                                context,
                                it.message ?: context.getString(R.string.review_failed),
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }
                        submitting = false
                    }
                },
                enabled = !submitting && reviewText.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = stringResource(R.string.review_submit))
            }
        } else {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.review_need_subscribe),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ReviewItem(review: ReviewDto) {
    Column(modifier = Modifier.padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = review.studentName.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "★".repeat(review.starScore.coerceIn(1, 5)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (!review.content.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = review.content,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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
