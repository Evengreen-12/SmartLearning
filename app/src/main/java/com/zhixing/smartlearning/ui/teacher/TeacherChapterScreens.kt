package com.zhixing.smartlearning.ui.teacher

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhixing.smartlearning.data.repository.TeacherCourseRepository
import com.zhixing.smartlearning.data.model.TeacherChapter
import com.zhixing.smartlearning.data.model.TeacherCourse
import com.zhixing.smartlearning.data.model.TeacherLesson
import com.zhixing.smartlearning.data.model.TeacherMaterial
import com.zhixing.smartlearning.ui.components.PageState
import com.zhixing.smartlearning.ui.components.PageStateContent
import com.zhixing.smartlearning.ui.components.ZhxConfirmDialog
import com.zhixing.smartlearning.ui.student.home.SimpleTopBar
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private data class ChapterEditTarget(val chapterId: String, val title: String)
private data class LessonEditTarget(val chapterId: String, val lesson: TeacherLesson?)
private data class DeleteConfirm(
    val title: String,
    val message: String,
    val onConfirm: () -> Unit
)

/** 待上传视频：系统选择器返回的真实文件 + 从媒体元数据读到的时长（可能为 null，由服务端探测兜底）。 */
private data class VideoUploadTarget(
    val lesson: TeacherLesson,
    val file: com.zhixing.smartlearning.data.upload.PickedFile,
    val durationSeconds: Int?
)

private fun formatBytes(bytes: Long): String = when {
    bytes <= 0 -> "大小未知"
    bytes >= 1024L * 1024 * 1024 -> String.format(Locale.US, "%.2f GB", bytes / 1024.0 / 1024 / 1024)
    bytes >= 1024L * 1024 -> String.format(Locale.US, "%.1f MB", bytes / 1024.0 / 1024)
    bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

/** T03 章节管理：维护课程章节与课时结构、排序、编辑与删除。 */
@Composable
fun TeacherChapterScreen(
    courseId: String,
    onBack: () -> Unit,
    onOpenLessonMaterials: (courseId: String, chapterId: String, lessonId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var pageState by remember { mutableStateOf<PageState<TeacherCourse>>(PageState.Loading) }
    var chapterDialog by remember { mutableStateOf<ChapterEditTarget?>(null) }
    var showAddChapter by remember { mutableStateOf(false) }
    var lessonDialog by remember { mutableStateOf<LessonEditTarget?>(null) }
    var deleteConfirm by remember { mutableStateOf<DeleteConfirm?>(null) }
    val context = LocalContext.current
    var pendingLesson by remember { mutableStateOf<TeacherLesson?>(null) }
    var uploadingLessonId by remember { mutableStateOf<String?>(null) }
    var uploadNotice by remember { mutableStateOf<String?>(null) }
    var uploadTarget by remember { mutableStateOf<VideoUploadTarget?>(null) }
    var uploadProgress by remember { mutableFloatStateOf(0f) }
    var failedUpload by remember { mutableStateOf<Pair<VideoUploadTarget, String>?>(null) }
    var previewVideo by remember { mutableStateOf<Pair<String, String>?>(null) }
    val cancelFlag = remember { java.util.concurrent.atomic.AtomicBoolean(false) }

    suspend fun load() {
        try {
            pageState = PageState.Success(TeacherCourseRepository.getCourse(courseId))
        } catch (e: Exception) {
            pageState = PageState.Error(e.message)
        }
    }

    fun startVideoUpload(target: VideoUploadTarget) {
        if (uploadTarget != null) return
        uploadTarget = target
        uploadingLessonId = target.lesson.id
        uploadProgress = 0f
        failedUpload = null
        cancelFlag.set(false)
        scope.launch {
            try {
                val dto = TeacherCourseRepository.uploadLessonVideo(
                    context = context,
                    lessonId = target.lesson.id,
                    uri = target.file.uri,
                    name = target.file.name,
                    durationSeconds = target.durationSeconds,
                    sizeBytes = target.file.sizeBytes,
                    mimeType = target.file.mimeType,
                    onProgress = { uploadProgress = it },
                    isCancelled = { cancelFlag.get() }
                )
                uploadProgress = 1f
                uploadNotice = "视频已上传：${dto.originalName ?: target.file.name}" +
                    "（${dto.durationSeconds} 秒 · ${formatBytes(dto.fileSize)}）"
                val play = dto.streamUrl
                if (!play.isNullOrBlank()) {
                    previewVideo = target.lesson.title to play
                }
                load()
            } catch (e: com.zhixing.smartlearning.data.upload.UploadCancelledException) {
                uploadNotice = "已取消上传"
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = e.message.orEmpty()
                if (message.contains("已取消")) {
                    uploadNotice = "已取消上传"
                } else {
                    failedUpload = target to (message.ifBlank { "视频上传失败，请重试" })
                }
            } finally {
                uploadTarget = null
                uploadingLessonId = null
            }
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val lesson = pendingLesson
        pendingLesson = null
        if (uri == null || lesson == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val file = com.zhixing.smartlearning.data.upload.FileMetaResolver.resolve(context, uri)
        val ext = file.extension
        when {
            ext !in setOf("MP4") ->
                failedUpload = VideoUploadTarget(lesson, file, null) to
                    "仅支持 MP4 视频（当前文件：${if (ext.isBlank()) "未知格式" else ext}）"
            file.sizeBytes > 200L * 1024 * 1024 ->
                failedUpload = VideoUploadTarget(lesson, file, null) to
                    "视频超过 200 MB 上限（当前 ${file.sizeText}），请压缩后再上传"
            else -> {
                val duration =
                    com.zhixing.smartlearning.data.upload.FileMetaResolver
                        .videoDurationSeconds(context, uri)
                startVideoUpload(VideoUploadTarget(lesson, file, duration))
            }
        }
    }

    LaunchedEffect(courseId) { load() }

    LaunchedEffect(uploadNotice) {
        val notice = uploadNotice ?: return@LaunchedEffect
        android.widget.Toast.makeText(context, notice, android.widget.Toast.LENGTH_LONG).show()
        uploadNotice = null
    }

    fun reload() {
        scope.launch { load() }
    }

    fun applyChange(block: suspend () -> Unit) {
        scope.launch {
            try {
                block()
                load()
            } catch (e: Exception) {
                pageState = PageState.Error(e.message)
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        SimpleTopBar(title = "章节管理", onBack = onBack)
        PageStateContent(
            state = pageState,
            modifier = Modifier.fillMaxSize(),
            onRetry = { reload() }
        ) { course ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = course.title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${course.category} · ${course.level} · ${course.status.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "章节列表",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { showAddChapter = true },
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(text = "新增章节")
                        }
                    }
                }
                if (course.chapters.isEmpty()) {
                    item {
                        Text(
                            text = "暂无章节，点击新增章节开始创建",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                items(course.chapters.size, key = { course.chapters[it].id }) { chapterIndex ->
                    val chapter = course.chapters[chapterIndex]
                    ChapterCard(
                        chapter = chapter,
                        canMoveUp = chapterIndex > 0,
                        canMoveDown = chapterIndex < course.chapters.lastIndex,
                        onMoveUp = {
                            applyChange { TeacherCourseRepository.moveChapter(courseId, chapter.id, true) }
                        },
                        onMoveDown = {
                            applyChange { TeacherCourseRepository.moveChapter(courseId, chapter.id, false) }
                        },
                        onEditChapter = { chapterDialog = ChapterEditTarget(chapter.id, chapter.title) },
                        onDeleteChapter = {
                            deleteConfirm = DeleteConfirm(
                                title = "删除章节",
                                message = "该章节包含 ${chapter.lessons.size} 个课时，删除后相关课时与资料将一并移除，确认删除？",
                                onConfirm = {
                                    applyChange { TeacherCourseRepository.deleteChapter(courseId, chapter.id) }
                                }
                            )
                        },
                        onAddLesson = { lessonDialog = LessonEditTarget(chapter.id, null) },
                        onEditLesson = { lesson -> lessonDialog = LessonEditTarget(chapter.id, lesson) },
                        onDeleteLesson = { lesson ->
                            deleteConfirm = DeleteConfirm(
                                title = "删除课时",
                                message = "该课时包含 ${lesson.materials.size} 个资料，删除后确认移除？",
                                onConfirm = {
                                    applyChange { TeacherCourseRepository.deleteLesson(courseId, chapter.id, lesson.id) }
                                }
                            )
                        },
                        onMoveLesson = { lesson, up ->
                            applyChange { TeacherCourseRepository.moveLesson(courseId, chapter.id, lesson.id, up) }
                        },
                        onOpenLesson = { lesson ->
                            onOpenLessonMaterials(courseId, chapter.id, lesson.id)
                        },
                        onUploadVideo = { lesson ->
                            pendingLesson = lesson
                            videoPicker.launch(arrayOf("video/mp4"))
                        },
                        onPreviewVideo = { lesson ->
                            scope.launch {
                                try {
                                    val videos = TeacherCourseRepository.lessonVideos(lesson.id)
                                    val play = videos.firstOrNull()?.streamUrl
                                    if (play.isNullOrBlank()) {
                                        uploadNotice = "该课时暂无可预览的托管视频"
                                    } else {
                                        previewVideo = lesson.title to play
                                    }
                                } catch (e: Exception) {
                                    uploadNotice = e.message ?: "获取视频信息失败"
                                }
                            }
                        },
                        uploadingLessonId = uploadingLessonId
                    )
                }
                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }

    if (showAddChapter) {
        TextInputDialog(
            title = "新增章节",
            initial = "",
            label = "章节名称",
            onDismiss = { showAddChapter = false },
            onConfirm = { title ->
                showAddChapter = false
                applyChange { TeacherCourseRepository.addChapter(courseId, title) }
            }
        )
    }

    chapterDialog?.let { target ->
        TextInputDialog(
            title = "编辑章节",
            initial = target.title,
            label = "章节名称",
            onDismiss = { chapterDialog = null },
            onConfirm = { title ->
                chapterDialog = null
                applyChange { TeacherCourseRepository.renameChapter(courseId, target.chapterId, title) }
            }
        )
    }

    lessonDialog?.let { target ->
        LessonEditDialog(
            initial = target.lesson,
            onDismiss = { lessonDialog = null },
            onConfirm = { title, duration ->
                val existing = target.lesson
                lessonDialog = null
                applyChange {
                    if (existing == null) {
                        TeacherCourseRepository.addLesson(courseId, target.chapterId, title, duration)
                    } else {
                        TeacherCourseRepository.updateLesson(courseId, target.chapterId, existing.id, title, duration)
                    }
                }
            }
        )
    }

    deleteConfirm?.let { confirm ->
        ZhxConfirmDialog(
            title = confirm.title,
            message = confirm.message,
            confirmText = "确定",
            dismissText = "取消",
            onConfirm = {
                confirm.onConfirm()
                deleteConfirm = null
            },
            onDismiss = { deleteConfirm = null }
        )
    }

    uploadTarget?.let { target ->
        com.zhixing.smartlearning.ui.components.UploadProgressDialog(
            title = "上传课时视频",
            fileName = target.file.name,
            detail = "课时「${target.lesson.title}」· ${target.file.sizeText}" +
                (target.durationSeconds?.let { " · $it 秒" } ?: ""),
            progress = uploadProgress,
            onCancel = {
                cancelFlag.set(true)
                uploadNotice = "正在取消上传…"
            }
        )
    }

    failedUpload?.let { (target, message) ->
        AlertDialog(
            onDismissRequest = { failedUpload = null },
            title = { Text(text = "视频上传未完成") },
            text = {
                Column {
                    Text(text = message, style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${target.file.name} · ${target.file.sizeText}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val retry = target
                    failedUpload = null
                    startVideoUpload(retry)
                }) { Text(text = "重试") }
            },
            dismissButton = {
                TextButton(onClick = { failedUpload = null }) { Text(text = "关闭") }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }

    previewVideo?.let { (title, url) ->
        com.zhixing.smartlearning.ui.components.VideoPreviewDialog(
            title = title,
            streamPathOrUrl = url,
            onDismiss = { previewVideo = null }
        )
    }
}

@Composable
private fun ChapterCard(
    chapter: TeacherChapter,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEditChapter: () -> Unit,
    onDeleteChapter: () -> Unit,
    onAddLesson: () -> Unit,
    onEditLesson: (TeacherLesson) -> Unit,
    onDeleteLesson: (TeacherLesson) -> Unit,
    onMoveLesson: (TeacherLesson, Boolean) -> Unit,
    onOpenLesson: (TeacherLesson) -> Unit,
    onUploadVideo: (TeacherLesson) -> Unit,
    onPreviewVideo: (TeacherLesson) -> Unit = {},
    uploadingLessonId: String? = null
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onMoveUp, enabled = canMoveUp) {
                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowUp,
                        contentDescription = "上移章节",
                        tint = if (canMoveUp) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant
                    )
                }
                IconButton(onClick = onMoveDown, enabled = canMoveDown) {
                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowDown,
                        contentDescription = "下移章节",
                        tint = if (canMoveDown) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant
                    )
                }
                Text(
                    text = chapter.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onEditChapter) { Text(text = "编辑") }
                TextButton(onClick = onDeleteChapter) {
                    Text(text = "删除", color = MaterialTheme.colorScheme.error)
                }
            }
            if (chapter.lessons.isEmpty()) {
                Text(
                    text = "暂无课时",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    chapter.lessons.forEachIndexed { index, lesson ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onOpenLesson(lesson) }
                                .padding(vertical = 6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                LessonIndexBadge(index = index + 1)
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(start = 10.dp)
                                ) {
                                    Text(
                                        text = lesson.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${lesson.durationMinutes} 分钟 · ${lesson.materials.size} 个资料 · " +
                                            when {
                                                uploadingLessonId == lesson.id -> "上传中…"
                                                lesson.hasVideo -> "已有视频"
                                                else -> "未上传视频"
                                            },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (lesson.hasVideo) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Outlined.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(start = 34.dp, top = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CompactAction(
                                    text = "上移",
                                    enabled = index > 0,
                                    onClick = { onMoveLesson(lesson, true) }
                                )
                                CompactAction(
                                    text = "下移",
                                    enabled = index < chapter.lessons.lastIndex,
                                    onClick = { onMoveLesson(lesson, false) }
                                )
                                if (lesson.hasVideo) {
                                    CompactAction(text = "预览", onClick = { onPreviewVideo(lesson) })
                                }
                                CompactAction(
                                    text = if (lesson.hasVideo) "换视频" else "上传视频",
                                    enabled = uploadingLessonId != lesson.id,
                                    onClick = { onUploadVideo(lesson) }
                                )
                                Spacer(modifier = Modifier.weight(1f))
                                CompactAction(
                                    text = "删除",
                                    color = MaterialTheme.colorScheme.error,
                                    onClick = { onDeleteLesson(lesson) }
                                )
                            }
                        }
                    }
                }
            }
            TextButton(onClick = onAddLesson) {
                Text(text = "＋ 新增课时")
            }
        }
    }
}

@Composable
private fun TextInputDialog(
    title: String,
    initial: String,
    label: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var value by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = {
                    value = it
                    error = null
                },
                label = { Text(text = label) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                isError = error != null,
                supportingText = error?.let { { Text(text = it) } },
                shape = MaterialTheme.shapes.medium
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (value.trim().isEmpty()) {
                        error = "请输入内容"
                    } else {
                        onConfirm(value.trim())
                    }
                }
            ) {
                Text(text = "保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(text = "取消") }
        },
        containerColor = MaterialTheme.colorScheme.surface
    )
}

@Composable
private fun LessonEditDialog(
    initial: TeacherLesson?,
    onDismiss: () -> Unit,
    onConfirm: (String, Int) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var duration by remember { mutableStateOf((initial?.durationMinutes ?: 20).toString()) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = if (initial == null) "新增课时" else "编辑课时") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        error = null
                    },
                    label = { Text(text = "课时名称") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = error != null,
                    shape = MaterialTheme.shapes.medium
                )
                OutlinedTextField(
                    value = duration,
                    onValueChange = { duration = it.filter { ch -> ch.isDigit() }.take(4) },
                    label = { Text(text = "时长（分钟）") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium
                )
                if (error != null) {
                    Text(
                        text = error!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val minutes = duration.toIntOrNull()
                    error = when {
                        title.trim().isEmpty() -> "请输入课时名称"
                        minutes == null || minutes <= 0 -> "请输入有效时长"
                        else -> null
                    }
                    if (error == null) onConfirm(title.trim(), minutes!!)
                }
            ) {
                Text(text = "保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(text = "取消") }
        },
        containerColor = MaterialTheme.colorScheme.surface
    )
}

private data class MaterialsData(
    val courseTitle: String,
    val chapterTitle: String,
    val lessonTitle: String,
    val materials: List<TeacherMaterial>
)

/** T04 资料管理：查看课时资料，选择真实文件上传（进度取自实际发送字节），支持替换与删除。 */
@Composable
fun TeacherMaterialScreen(
    courseId: String,
    chapterId: String,
    lessonId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pageState by remember { mutableStateOf<PageState<MaterialsData>>(PageState.Loading) }
    var uploading by remember { mutableStateOf(false) }
    var uploadProgress by remember { mutableFloatStateOf(0f) }
    var uploadMessage by remember { mutableStateOf<String?>(null) }
    var uploadError by remember { mutableStateOf<String?>(null) }
    var openingMaterialId by remember { mutableStateOf<String?>(null) }
    var pendingUpload by remember { mutableStateOf<com.zhixing.smartlearning.data.upload.PickedFile?>(null) }
    var uploadingName by remember { mutableStateOf("") }
    var replacingMaterial by remember { mutableStateOf<TeacherMaterial?>(null) }
    var deleteTarget by remember { mutableStateOf<TeacherMaterial?>(null) }
    var previewMaterial by remember { mutableStateOf<TeacherMaterial?>(null) }
    val cancelFlag = remember { java.util.concurrent.atomic.AtomicBoolean(false) }

    suspend fun load() {
        try {
            val course = TeacherCourseRepository.getCourse(courseId)
            val chapter = course.chapters.firstOrNull { it.id == chapterId }
            val lesson = chapter?.lessons?.firstOrNull { it.id == lessonId }
            if (chapter == null || lesson == null) {
                pageState = PageState.Empty
            } else {
                pageState = PageState.Success(
                    MaterialsData(
                        courseTitle = course.title,
                        chapterTitle = chapter.title,
                        lessonTitle = lesson.title,
                        materials = lesson.materials.toList()
                    )
                )
            }
        } catch (e: Exception) {
            pageState = PageState.Error(e.message)
        }
    }

    LaunchedEffect(courseId, chapterId, lessonId) { load() }

    fun startUpload(file: com.zhixing.smartlearning.data.upload.PickedFile, replaceId: String? = null) {
        if (uploading) return
        pendingUpload = file
        uploadingName = file.name
        uploading = true
        uploadError = null
        uploadMessage = null
        uploadProgress = 0f
        cancelFlag.set(false)
        scope.launch {
            try {
                TeacherCourseRepository.uploadMaterial(
                    context = context,
                    courseId = courseId,
                    chapterId = chapterId,
                    lessonId = lessonId,
                    uri = file.uri,
                    name = file.name,
                    type = file.extension,
                    sizeBytes = file.sizeBytes,
                    mimeType = file.mimeType,
                    onProgress = { uploadProgress = it },
                    isCancelled = { cancelFlag.get() }
                )
                uploadProgress = 1f
                if (replaceId != null) {
                    // 替换 = 删除旧资料 + 上传新文件，两步都真实落库；旧文件删除失败不回滚新文件
                    runCatching { TeacherCourseRepository.deleteMaterial(replaceId) }
                }
                uploadMessage = "上传成功：${file.name}（${file.sizeText}）"
                load()
            } catch (e: com.zhixing.smartlearning.data.upload.UploadCancelledException) {
                uploadError = "已取消上传"
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = e.message.orEmpty()
                uploadError = if (message.contains("已取消")) "已取消上传" else message.ifBlank { "上传失败，请重试" }
            } finally {
                uploading = false
                pendingUpload = null
                uploadingName = ""
            }
        }
    }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) {
            replacingMaterial = null
            return@rememberLauncherForActivityResult
        }
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val file = com.zhixing.smartlearning.data.upload.FileMetaResolver.resolve(context, uri)
        val extension = file.extension
        val allowed = setOf(
            "PDF", "DOC", "DOCX", "PPT", "PPTX", "XLS", "XLSX", "TXT", "PNG", "JPG", "JPEG"
        )
        val replaceId = replacingMaterial?.id
        replacingMaterial = null
        when {
            extension !in allowed -> uploadError =
                "不支持的文件类型：${if (extension.isBlank()) "未知" else extension}" +
                    "（支持 PDF/DOC/DOCX/PPT/PPTX/XLS/XLSX/TXT/PNG/JPG）"
            file.sizeBytes > 100L * 1024 * 1024 -> uploadError =
                "文件超过 100 MB 限制（当前 ${file.sizeText}）"
            else -> startUpload(file, replaceId)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        SimpleTopBar(title = "资料管理", onBack = onBack)
        PageStateContent(
            state = pageState,
            modifier = Modifier.fillMaxSize(),
            onRetry = { scope.launch { load() } }
        ) { data ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = data.lessonTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${data.courseTitle} · ${data.chapterTitle}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = {
                                        replacingMaterial = null
                                        picker.launch(
                                            arrayOf(
                                                "application/pdf",
                                                "application/msword",
                                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                                "application/vnd.ms-powerpoint",
                                                "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                                                "application/vnd.ms-excel",
                                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                                "text/plain",
                                                "image/*"
                                            )
                                        )
                                    },
                                    enabled = !uploading,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(text = "选择文件上传")
                                }
                            }
                            if (uploading) {
                                Spacer(modifier = Modifier.height(12.dp))
                                LinearProgressIndicator(
                                    progress = { uploadProgress },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "正在上传 ${uploadingName}：${(uploadProgress * 100).toInt()}%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(onClick = { cancelFlag.set(true) }) {
                                    Text(text = "取消上传", color = MaterialTheme.colorScheme.error)
                                }
                            }
                            uploadMessage?.let { message ->
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            uploadError?.let { err ->
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
                item {
                    Text(
                        text = "资料列表（${data.materials.size}）",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                if (data.materials.isEmpty()) {
                    item {
                        Text(
                            text = "暂无资料，请上传课件、视频或练习资料",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(data.materials.size, key = { data.materials[it].id }) { index ->
                        val material = data.materials[index]
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { previewMaterial = material },
                            shape = RoundedCornerShape(14.dp),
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
                                    Text(
                                        text = material.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "${material.type} · ${material.sizeText}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = material.uploadStatus,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                TextButton(
                                    enabled = !uploading,
                                    onClick = {
                                        replacingMaterial = material
                                        picker.launch(
                                            arrayOf(
                                                "application/pdf",
                                                "application/msword",
                                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                                "application/vnd.ms-powerpoint",
                                                "application/vnd.openxmlformats-officedocument.presentationml.presentation",
                                                "application/vnd.ms-excel",
                                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                                "text/plain",
                                                "image/*"
                                            )
                                        )
                                    }
                                ) { Text(text = "替换") }
                                TextButton(
                                    enabled = !uploading,
                                    onClick = { deleteTarget = material }
                                ) {
                                    Text(text = "删除", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }

    if (uploading) {
        com.zhixing.smartlearning.ui.components.UploadProgressDialog(
            title = "上传学习资料",
            fileName = uploadingName,
            detail = pendingUpload?.sizeText.orEmpty(),
            progress = uploadProgress,
            onCancel = { cancelFlag.set(true) }
        )
    }

    previewMaterial?.let { material ->
        com.zhixing.smartlearning.ui.components.MaterialViewerDialog(
            resourceId = material.id,
            name = material.name,
            fileType = material.type,
            onDismiss = { previewMaterial = null }
        )
    }

    deleteTarget?.let { material ->        ZhxConfirmDialog(
            title = "删除资料",
            message = "确认删除「${material.name}」？删除后学生端将不再显示该资料，文件会从服务器移除。",
            confirmText = "删除",
            dismissText = "取消",
            onConfirm = {
                deleteTarget = null
                scope.launch {
                    try {
                        TeacherCourseRepository.deleteMaterial(material.id)
                        uploadMessage = "已删除：${material.name}"
                        load()
                    } catch (e: Exception) {
                        uploadError = e.message ?: "删除失败，请重试"
                    }
                }
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

/** 从 content:// Uri 读取文件名，供上传时作为展示名与后缀判断依据。 */
private fun queryDisplayName(context: android.content.Context, uri: android.net.Uri): String? {
    if (uri.scheme == "file") return uri.lastPathSegment
    return try {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
        }
    } catch (e: Exception) {
        null
    }
}


@Composable
private fun LessonIndexBadge(index: Int) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = index.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun CompactAction(
    text: String,
    enabled: Boolean = true,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit
) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
        modifier = Modifier.height(32.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = if (enabled) color else MaterialTheme.colorScheme.outlineVariant
        )
    }
}






