package com.zhixing.smartlearning.ui.student.course

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.zhixing.smartlearning.R
import com.zhixing.smartlearning.data.local.AppDatabase
import com.zhixing.smartlearning.data.local.LessonProgressEntity
import com.zhixing.smartlearning.data.repository.LessonRepository
import com.zhixing.smartlearning.data.repository.AssetsRepository
import com.zhixing.smartlearning.data.repository.AiRepository
import com.zhixing.smartlearning.ui.student.community.NotePublishDraft
import com.zhixing.smartlearning.data.model.LessonMaterial
import com.zhixing.smartlearning.data.model.NoteItem
import com.zhixing.smartlearning.data.model.WatchSegment
import com.zhixing.smartlearning.ui.components.PageState
import com.zhixing.smartlearning.ui.components.PageStateContent
import com.zhixing.smartlearning.ui.components.tryOpenMaterial
import com.zhixing.smartlearning.util.AppScope
import android.widget.Toast
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private data class VideoUiData(
    val title: String,
    val videoUrl: String,
    val description: String,
    val materials: List<LessonMaterial>,
    val initialPositionSeconds: Long,
    val prevLessonId: String?,
    val nextLessonId: String?,
    val videoId: String?,
    val chapterId: String,
    val courseId: String,
    val courseTitle: String
)

private data class SpeedOption(val value: Float, val label: String)

private val SPEED_OPTIONS = listOf(
    SpeedOption(1.0f, "1.0×"),
    SpeedOption(1.25f, "1.25×"),
    SpeedOption(1.5f, "1.5×"),
    SpeedOption(2.0f, "2.0×"),
    SpeedOption(0.75f, "0.75×")
)

// 进度上报节流间隔（秒）
private const val REPORT_INTERVAL_SECONDS = 5L

/**
 * 学生端视频学习页：Media3 播放、倍速、拖动、全屏、断点续播与节流上报。
 *
 * 数据请求位置：
 * - GET /lesson（video_url、duration、materials）-> [LessonRepository.getLesson]
 * - GET /progress（服务端进度，最终标准）-> [LessonRepository.getProgress]
 * - POST /progress（节流上报）-> [LessonRepository.reportProgress]
 * 本地 Room 缓存用于快速展示 / 断点续播，服务端进度为准。
 *
 * Media3 的 `DefaultHttpDataSource` / `ProgressiveMediaSource` 仍标记为 `@UnstableApi`，
 * 本页只使用其稳定行为（自定义请求头 + 逐段加载 MP4），故在入口统一 `@OptIn`。
 */
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun VideoLessonScreen(
    courseId: String,
    lessonId: String,
    onBack: () -> Unit,
    onOpenLesson: (courseId: String, lessonId: String) -> Unit,
    onOpenAiAssistant: (courseId: String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenPublishNote: () -> Unit = {}
) {
    val context = LocalContext.current
    val dao = remember { AppDatabase.get(context).lessonProgressDao() }
    val scope = rememberCoroutineScope()
    // 记录真实播放区间：拖动产生的跳变不会计入观看时长
    val tracker = remember { WatchSegmentTracker() }

    val exoPlayer = remember { ExoPlayer.Builder(context).build() }

    var pageState by remember { mutableStateOf<PageState<VideoUiData>>(PageState.Loading) }

    // AI 知识点面板状态
    var aiKnowledge by remember { mutableStateOf<String?>(null) }
    var aiSummary by remember { mutableStateOf<String?>(null) }
    var aiError by remember { mutableStateOf<String?>(null) }
    var aiPanelExpanded by remember { mutableStateOf(false) }
    var aiLoading by remember { mutableStateOf(false) }
    var lastKnowledgeSegment by remember { mutableStateOf(-1) }

    suspend fun report(positionSeconds: Long, completed: Boolean) {
        val segments = tracker.drain()
        val progress = LessonRepository.reportProgress(
            lessonId = lessonId,
            positionSeconds = positionSeconds,
            watchedSeconds = 0L,
            completed = completed,
            segments = segments
        )
        dao.upsert(
            LessonProgressEntity(
                lessonId = lessonId,
                positionSeconds = positionSeconds,
                watchedSeconds = progress.watchedSeconds.toLong(),
                completed = progress.completed,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun load() {
        pageState = PageState.Loading
        try {
            val lesson = LessonRepository.getLesson(lessonId)
            val cached = dao.get(lessonId)
            // 以服务端进度为最终标准；服务端无记录时回退本地缓存
            val initial = if (lesson.positionSeconds > 0) {
                lesson.positionSeconds.toLong()
            } else {
                cached?.positionSeconds ?: 0L
            }
            dao.upsert(
                LessonProgressEntity(
                    lessonId = lessonId,
                    positionSeconds = initial,
                    watchedSeconds = maxOf(lesson.watchedSeconds.toLong(), cached?.watchedSeconds ?: 0L),
                    completed = lesson.completed,
                    updatedAt = System.currentTimeMillis()
                )
            )

            pageState = PageState.Success(
                VideoUiData(
                    title = lesson.title,
                    videoUrl = lesson.videoUrl,
                    description = lesson.description,
                    materials = lesson.materials,
                    initialPositionSeconds = initial,
                    prevLessonId = lesson.prevLessonId,
                    nextLessonId = lesson.nextLessonId,
                    videoId = lesson.videoId,
                    chapterId = lesson.chapterId,
                    courseId = lesson.courseId,
                    courseTitle = lesson.courseTitle
                )
            )
        } catch (e: Exception) {
            pageState = PageState.Error(e.message)
        }
    }

    LaunchedEffect(courseId, lessonId) { load() }

    val data = (pageState as? PageState.Success)?.data

    // 加载视频并在有进度时断点续播
    LaunchedEffect(data?.videoUrl, data?.initialPositionSeconds) {
        val current = data ?: return@LaunchedEffect
        // 托管视频流由 AuthFilter 鉴权，需携带 Authorization；外链带该头无害（服务端忽略）
        val token = com.zhixing.smartlearning.data.auth.AuthServiceLocator
            .sessionManager.currentAccessToken()
        val dataSourceFactory = DefaultHttpDataSource.Factory()
            .setDefaultRequestProperties(
                mapOf(
                    "Authorization" to "Bearer ${token.orEmpty()}"
                )
            )
        val mediaSource = ProgressiveMediaSource.Factory(dataSourceFactory)
            .createMediaSource(MediaItem.fromUri(current.videoUrl))
        exoPlayer.setMediaSource(mediaSource)
        exoPlayer.prepare()
        if (current.initialPositionSeconds > 0) {
            exoPlayer.seekTo(current.initialPositionSeconds * 1000)
        }
    }

    // AI 知识点：播放中按时间段（每 60 秒一个分片）持续刷新对应要点；拖动进度条同步刷新
    LaunchedEffect(data?.videoId) {
        val videoId = data?.videoId ?: return@LaunchedEffect
        while (true) {
            val position = (exoPlayer.currentPosition.coerceAtLeast(0L) / 1000L).toInt()
            val segment = position / AI_SEGMENT_SECONDS
            if (segment != lastKnowledgeSegment) {
                lastKnowledgeSegment = segment
                aiLoading = true
                aiError = null
                try {
                    aiKnowledge = LessonRepository.getVideoKnowledge(videoId, position)
                } catch (e: Exception) {
                    aiError = e.message.orEmpty()
                } finally {
                    aiLoading = false
                }
            }
            delay(2_000L)
        }
    }

    // 定时刷新播放状态与进度
    var isPlaying by remember { mutableStateOf(false) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(exoPlayer) {
        while (true) {
            isPlaying = exoPlayer.isPlaying
            positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            if (exoPlayer.isPlaying) {
                tracker.onTick(positionMs / 1000)
            }
            val d = exoPlayer.duration
            if (d > 0) durationMs = d
            delay(500)
        }
    }

    // 暂停时上报；播放结束时标记完成
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlayingNow: Boolean) {
                if (!isPlayingNow) {
                    tracker.pause()
                    val seconds = (exoPlayer.currentPosition / 1000).coerceAtLeast(0L)
                    scope.launch { report(seconds, completed = false) }
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    tracker.pause()
                    val seconds = exoPlayer.currentPosition / 1000
                    scope.launch { report(seconds, completed = true) }
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    // 播放中定时 + 节流上报
    LaunchedEffect(exoPlayer, data?.videoUrl) {
        var lastReportedSeconds = -REPORT_INTERVAL_SECONDS
        while (true) {
            delay(1000)
            if (exoPlayer.isPlaying) {
                val seconds = exoPlayer.currentPosition / 1000
                if (seconds - lastReportedSeconds >= REPORT_INTERVAL_SECONDS) {
                    lastReportedSeconds = seconds
                    report(seconds, completed = false)
                }
            }
        }
    }

    // 退出 / 离开页面时上报并释放播放器（使用应用级作用域确保上报完成）
    DisposableEffect(exoPlayer, lessonId) {
        onDispose {
            tracker.pause()
            val seconds = (exoPlayer.currentPosition / 1000).coerceAtLeast(0L)
            val duration = exoPlayer.duration
            val completed = duration > 0 && seconds * 1000 >= duration - 2000
            exoPlayer.release()
            AppScope.scope.launch { report(seconds, completed) }
        }
    }

    var speedIndex by remember { mutableStateOf(0) }
    var isFullscreen by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = isFullscreen) { isFullscreen = false }

    // 全屏时隐藏系统栏
    val view = LocalView.current
    val activity = context.findActivity()
    DisposableEffect(isFullscreen) {
        val controller = activity?.window?.let { WindowCompat.getInsetsController(it, view) }
        if (isFullscreen) {
            controller?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (isFullscreen) controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    val onTogglePlay: () -> Unit = {
        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
    }
    val onCycleSpeed: () -> Unit = {
        speedIndex = (speedIndex + 1) % SPEED_OPTIONS.size
        exoPlayer.setPlaybackSpeed(SPEED_OPTIONS[speedIndex].value)
    }

    if (isFullscreen && data != null) {
        PlayerSurface(
            exoPlayer = exoPlayer,
            isPlaying = isPlaying,
            positionMs = positionMs,
            durationMs = durationMs,
            speedLabel = SPEED_OPTIONS[speedIndex].label,
            isFullscreen = true,
            onTogglePlay = onTogglePlay,
            onSeek = { exoPlayer.seekTo(it) },
            onCycleSpeed = onCycleSpeed,
            onToggleFullscreen = { isFullscreen = false },
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black)
        )
    } else {
        Box(modifier = modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                VideoTopBar(title = data?.title ?: stringResource(R.string.video_title), onBack = onBack)

            PageStateContent(
                state = pageState,
                onRetry = { scope.launch { load() } }
            ) { content ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                ) {
                    PlayerSurface(
                        exoPlayer = exoPlayer,
                        isPlaying = isPlaying,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        speedLabel = SPEED_OPTIONS[speedIndex].label,
                        isFullscreen = false,
                        onTogglePlay = onTogglePlay,
                        onSeek = { exoPlayer.seekTo(it) },
                        onCycleSpeed = onCycleSpeed,
                        onToggleFullscreen = { isFullscreen = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                    )

                    Column(modifier = Modifier.padding(20.dp)) {
                        AiKnowledgePanel(
                            expanded = aiPanelExpanded,
                            onToggle = { aiPanelExpanded = !aiPanelExpanded },
                            knowledge = aiKnowledge,
                            summary = aiSummary,
                            loading = aiLoading,
                            error = aiError,
                            onSaveNote = {
                                val noteContent = aiKnowledge
                                if (noteContent != null) {
                                    scope.launch {
                                        runCatching {
                                            AssetsRepository.saveNote(
                                                NoteItem(
                                                    id = "",
                                                    courseId = content.courseId,
                                                    courseTitle = content.courseTitle,
                                                    lessonId = lessonId,
                                                    lessonTitle = content.title,
                                                    content = noteContent,
                                                    updatedAt = ""
                                                )
                                            )
                                        }.onSuccess {
                                            Toast.makeText(
                                                context,
                                                context.getString(R.string.video_ai_saved),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                }
                            },
                            onGetSummary = {
                                scope.launch {
                                    aiLoading = true
                                    aiError = null
                                    try {
                                        aiSummary = LessonRepository.getChapterSummary(
                                            content.chapterId
                                        )
                                        aiPanelExpanded = true
                                    } catch (e: Exception) {
                                        aiError = e.message.orEmpty()
                                    } finally {
                                        aiLoading = false
                                    }
                                }
                            },
                            onGenerateNote = {
                                scope.launch {
                                    aiLoading = true
                                    aiError = null
                                    try {
                                        val reply = AiRepository.chat(
                                            courseId = content.courseId,
                                            message = "请根据当前课时「${content.title}」的知识点" +
                                                "（${aiKnowledge ?: content.description}），" +
                                                "生成一段适合分享到学习社区的学习心得文案，" +
                                                "150 字左右，语气亲切自然，第一人称。",
                                            conversationId = null,
                                            lessonId = lessonId
                                        )
                                        NotePublishDraft.request(reply.answer, content.courseId)
                                        onOpenPublishNote()
                                    } catch (e: Exception) {
                                        aiError = e.message.orEmpty()
                                        Toast.makeText(
                                            context,
                                            e.message ?: context.getString(R.string.video_ai_note_failed),
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    } finally {
                                        aiLoading = false
                                    }
                                }
                            }
                        )

                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = content.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )

                        if (content.initialPositionSeconds > 0) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(
                                    R.string.video_last_progress,
                                    formatTime(content.initialPositionSeconds * 1000)
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = stringResource(R.string.video_section_intro),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = content.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = stringResource(R.string.video_section_materials),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        content.materials.forEach { material ->
                            MaterialRow(material)
                        }

                        Spacer(modifier = Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(
                                onClick = {
                                    content.prevLessonId?.let { onOpenLesson(courseId, it) }
                                },
                                enabled = content.prevLessonId != null,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(text = stringResource(R.string.video_prev_lesson))
                            }
                            OutlinedButton(
                                onClick = {
                                    content.nextLessonId?.let { onOpenLesson(courseId, it) }
                                },
                                enabled = content.nextLessonId != null,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(text = stringResource(R.string.video_next_lesson))
                            }
                        }
                    }
                }
            }
            }
            if (data != null) {
                FloatingAiAssistantButton(
                    onClick = { onOpenAiAssistant(courseId) }
                )
            }
        }
    }
}

@Composable
private fun VideoTopBar(title: String, onBack: () -> Unit) {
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
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1
        )
    }
}

@Composable
private fun MaterialRow(material: LessonMaterial) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var opening by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))
            .clickable(enabled = !opening) {
                opening = true
                scope.launch {
                    try {
                        tryOpenMaterial(context, material.id, material.name, material.fileType) { msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    } finally {
                        opening = false
                    }
                }
            }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.Description,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = material.name,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
private fun PlayerSurface(
    exoPlayer: ExoPlayer,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    speedLabel: String,
    isFullscreen: Boolean,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onCycleSpeed: () -> Unit,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPositionMs by remember { mutableLongStateOf(0L) }
    val maxDuration = durationMs.coerceAtLeast(1L)

    Box(modifier = modifier.background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
            },
            update = { it.player = exoPlayer },
            modifier = Modifier.fillMaxSize()
        )

        // 中央播放 / 暂停
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(56.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.4f))
                .clickable(onClick = onTogglePlay),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(32.dp)
            )
        }

        // 底部控制条：进度、倍速、全屏
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))
                    )
                )
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Slider(
                value = (if (isScrubbing) scrubPositionMs else positionMs)
                    .coerceIn(0L, maxDuration)
                    .toFloat(),
                onValueChange = {
                    isScrubbing = true
                    scrubPositionMs = it.toLong()
                },
                onValueChangeFinished = {
                    onSeek(scrubPositionMs)
                    isScrubbing = false
                },
                valueRange = 0f..maxDuration.toFloat()
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${formatTime(if (isScrubbing) scrubPositionMs else positionMs)} / ${formatTime(durationMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = speedLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onCycleSpeed)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
                IconButton(onClick = onToggleFullscreen) {
                    Icon(
                        imageVector = if (isFullscreen) {
                            Icons.Outlined.FullscreenExit
                        } else {
                            Icons.Outlined.Fullscreen
                        },
                        contentDescription = stringResource(
                            if (isFullscreen) R.string.video_exit_fullscreen
                            else R.string.video_fullscreen
                        ),
                        tint = Color.White
                    )
                }
            }
        }
    }
}

private fun formatTime(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

/**
 * 播放区间采集：仅在播放器持续前进时累计区间；
 * 检测到拖动（时间跳变超过 [MAX_GAP_SECONDS]）立即断开，避免拖动被计入观看时长。
 */
private class WatchSegmentTracker {

    private var startSecond = -1L
    private var lastSecond = -1L
    private val pending = mutableListOf<WatchSegment>()

    fun onTick(seconds: Long) {
        if (seconds < 0) return
        if (startSecond < 0) {
            startSecond = seconds
            lastSecond = seconds
            return
        }
        if (seconds < lastSecond || seconds - lastSecond > MAX_GAP_SECONDS) {
            closeSegment()
            startSecond = seconds
            lastSecond = seconds
            return
        }
        lastSecond = seconds
    }

    fun pause() {
        closeSegment()
    }

    fun drain(): List<WatchSegment> {
        closeSegment()
        if (pending.isEmpty()) return emptyList()
        val result = pending.toList()
        pending.clear()
        return result
    }

    private fun closeSegment() {
        val start = startSecond
        val end = lastSecond
        if (start >= 0 && end - start >= MIN_SEGMENT_SECONDS) {
            pending.add(WatchSegment(start.toInt(), end.toInt()))
        }
        startSecond = -1L
        lastSecond = -1L
    }

    private companion object {
        const val MAX_GAP_SECONDS = 2L
        const val MIN_SEGMENT_SECONDS = 1L
    }
}

/** AI 知识点分片间隔（秒），与后端字幕分片对齐。 */
private const val AI_SEGMENT_SECONDS = 60

/**
 * 视频播放页 AI 知识点面板：可收起展开。
 * 播放 / 拖动进度条时由外层按时间段刷新 [knowledge]；[summary] 为章节整体总结。
 */
@Composable
private fun AiKnowledgePanel(
    expanded: Boolean,
    onToggle: () -> Unit,
    knowledge: String?,
    summary: String?,
    loading: Boolean,
    error: String?,
    onSaveNote: () -> Unit,
    onGetSummary: () -> Unit,
    onGenerateNote: () -> Unit
) {
    val friendlyError = error?.takeIf { it.isNotBlank() }?.let {
        if (it.contains("402") || it.contains("余额")) {
            stringResource(R.string.video_ai_insufficient_balance)
        } else {
            stringResource(R.string.video_ai_error)
        }
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.video_ai_panel_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onToggle) {
                    Text(
                        text = if (expanded) "收起" else "展开",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            if (expanded) {
                Spacer(modifier = Modifier.height(6.dp))
                if (loading) {
                    Text(
                        text = stringResource(R.string.video_ai_loading),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (friendlyError != null) {
                    Text(
                        text = friendlyError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    Text(
                        text = stringResource(R.string.video_ai_knowledge_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = knowledge?.takeIf { it.isNotBlank() }
                            ?: stringResource(R.string.video_ai_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    summary?.takeIf { it.isNotBlank() }?.let { text ->
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.video_ai_summary_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onSaveNote,
                        enabled = knowledge?.isNotBlank() == true,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.video_ai_save_note),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    OutlinedButton(
                        onClick = onGetSummary,
                        enabled = !loading,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.video_ai_get_summary),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    OutlinedButton(
                        onClick = onGenerateNote,
                        enabled = !loading,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.video_ai_generate_note),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}
