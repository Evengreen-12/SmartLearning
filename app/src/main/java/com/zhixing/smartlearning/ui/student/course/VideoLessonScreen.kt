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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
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
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.zhixing.smartlearning.R
import com.zhixing.smartlearning.data.local.AppDatabase
import com.zhixing.smartlearning.data.local.LessonProgressEntity
import com.zhixing.smartlearning.data.mock.MockCourseContentRepository
import com.zhixing.smartlearning.data.mock.MockLessonRepository
import com.zhixing.smartlearning.data.model.LessonMaterial
import com.zhixing.smartlearning.ui.components.PageState
import com.zhixing.smartlearning.ui.components.PageStateContent
import com.zhixing.smartlearning.util.AppScope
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
    val nextLessonId: String?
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
 * - GET /lesson（video_url、duration、materials）-> [MockLessonRepository.getLesson]
 * - GET /progress（服务端进度，最终标准）-> [MockLessonRepository.getProgress]
 * - POST /progress（节流上报）-> [MockLessonRepository.reportProgress]
 * 本地 Room 缓存用于快速展示 / 断点续播，服务端进度为准。
 */
@Composable
fun VideoLessonScreen(
    courseId: String,
    lessonId: String,
    onBack: () -> Unit,
    onOpenLesson: (courseId: String, lessonId: String) -> Unit,
    onOpenAiAssistant: (courseId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val dao = remember { AppDatabase.get(context).lessonProgressDao() }
    val scope = rememberCoroutineScope()

    val exoPlayer = remember { ExoPlayer.Builder(context).build() }

    var pageState by remember { mutableStateOf<PageState<VideoUiData>>(PageState.Loading) }

    suspend fun report(positionSeconds: Long, watchedSeconds: Long, completed: Boolean) {
        // 节流后的上报：POST /progress
        MockLessonRepository.reportProgress(lessonId, positionSeconds, watchedSeconds, completed)
        // 同步写入本地 Room 缓存
        dao.upsert(
            LessonProgressEntity(
                lessonId = lessonId,
                positionSeconds = positionSeconds,
                watchedSeconds = watchedSeconds,
                completed = completed,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun load() {
        pageState = PageState.Loading
        try {
            val chapters = MockCourseContentRepository.getChapters(courseId)
            val flatLessons = chapters.flatMap { it.lessons }
            val index = flatLessons.indexOfFirst { it.id == lessonId }
            val currentLesson = flatLessons.getOrNull(index)

            val lesson = MockLessonRepository.getLesson(lessonId)
            val serverProgress = MockLessonRepository.getProgress(lessonId)
            val cached = dao.get(lessonId)
            // 以服务端进度为最终标准；服务端无记录时回退本地缓存
            val initial = if (serverProgress > 0) serverProgress else (cached?.positionSeconds ?: 0L)
            dao.upsert(
                LessonProgressEntity(
                    lessonId = lessonId,
                    positionSeconds = initial,
                    watchedSeconds = maxOf(initial, cached?.watchedSeconds ?: 0L),
                    completed = cached?.completed ?: false,
                    updatedAt = System.currentTimeMillis()
                )
            )

            pageState = PageState.Success(
                VideoUiData(
                    title = currentLesson?.title ?: lesson.title,
                    videoUrl = lesson.videoUrl,
                    description = lesson.description,
                    materials = lesson.materials,
                    initialPositionSeconds = initial,
                    prevLessonId = if (index > 0) flatLessons[index - 1].id else null,
                    nextLessonId = if (index in 0 until flatLessons.lastIndex) flatLessons[index + 1].id else null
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
        exoPlayer.setMediaItem(MediaItem.fromUri(current.videoUrl))
        exoPlayer.prepare()
        if (current.initialPositionSeconds > 0) {
            exoPlayer.seekTo(current.initialPositionSeconds * 1000)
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
                    val seconds = (exoPlayer.currentPosition / 1000).coerceAtLeast(0L)
                    scope.launch { report(seconds, seconds, completed = false) }
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    val seconds = exoPlayer.currentPosition / 1000
                    scope.launch { report(seconds, seconds, completed = true) }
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
                    report(seconds, seconds, completed = false)
                }
            }
        }
    }

    // 退出 / 离开页面时上报并释放播放器（使用应用级作用域确保上报完成）
    DisposableEffect(exoPlayer, lessonId) {
        onDispose {
            val seconds = (exoPlayer.currentPosition / 1000).coerceAtLeast(0L)
            val duration = exoPlayer.duration
            val completed = duration > 0 && seconds * 1000 >= duration - 2000
            exoPlayer.release()
            AppScope.scope.launch { report(seconds, seconds, completed) }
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))
            .clickable {
                // TODO: 打开资料链接（material.url）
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
