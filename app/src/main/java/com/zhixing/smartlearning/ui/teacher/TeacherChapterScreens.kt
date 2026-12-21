package com.zhixing.smartlearning.ui.teacher

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.zhixing.smartlearning.ui.components.tryOpenMaterial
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

    suspend fun load() {
        try {
            pageState = PageState.Success(TeacherCourseRepository.getCourse(courseId))
        } catch (e: Exception) {
            pageState = PageState.Error(e.message)
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        val lesson = pendingLesson
        pendingLesson = null
        if (uri == null || lesson == null) return@rememberLauncherForActivityResult
        uploadingLessonId = lesson.id
        scope.launch {
            try {
                TeacherCourseRepository.uploadLessonVideo(
                    context = context,
                    lessonId = lesson.id,
                    uri = uri,
                    name = queryDisplayName(context, uri) ?: "lesson-video.mp4"
                )
                uploadNotice = "视频已上传并绑定到「${lesson.title}」"
                load()
            } catch (e: Exception) {
                uploadNotice = e.message ?: "视频上传失败"
            } finally {
                uploadingLessonId = null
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
                            videoPicker.launch("video/*")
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenLesson(lesson) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { onMoveLesson(lesson, true) },
                                enabled = index > 0
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.KeyboardArrowUp,
                                    contentDescription = "上移课时",
                                    tint = if (index > 0) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                            }
                            IconButton(
                                onClick = { onMoveLesson(lesson, false) },
                                enabled = index < chapter.lessons.lastIndex
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.KeyboardArrowDown,
                                    contentDescription = "下移课时",
                                    tint = if (index < chapter.lessons.lastIndex) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = lesson.title,
                                    style = MaterialTheme.typography.bodyMedium,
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
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(
                                onClick = { onUploadVideo(lesson) },
                                enabled = uploadingLessonId != lesson.id
                            ) {
                                Text(text = if (lesson.hasVideo) "换视频" else "上传视频")
                            }
                            IconButton(onClick = { onEditLesson(lesson) }) {
                                Icon(
                                    imageVector = Icons.Outlined.ChevronRight,
                                    contentDescription = "编辑课时"
                                )
                            }
                            TextButton(onClick = { onDeleteLesson(lesson) }) {
                                Text(text = "删除", color = MaterialTheme.colorScheme.error)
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

/** T04 资料管理：查看课时资料，选择文件上传并模拟上传进度。 */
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

    fun startUpload(uri: Uri, name: String, type: String) {
        if (uploading) return
        scope.launch {
            uploading = true
            uploadError = null
            uploadMessage = null
            uploadProgress = 0f
            try {
                val upload = async {
                    TeacherCourseRepository.uploadMaterial(
                        context, courseId, chapterId, lessonId, uri, name, type
                    )
                }
                var progress = 0.05f
                while (!upload.isCompleted) {
                    uploadProgress = progress.coerceAtMost(0.95f)
                    delay(80)
                    progress += 0.05f
                }
                upload.await()
                uploadProgress = 1f
                uploadMessage = "上传成功：$name"
                load()
            } catch (e: Exception) {
                uploadError = e.message ?: "上传失败，请重试"
            } finally {
                uploading = false
            }
        }
    }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val resolver = context.contentResolver
            var displayName = "未命名文件"
            var sizeBytes: Long? = null
            resolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIndex >= 0) displayName = cursor.getString(nameIndex) ?: displayName
                    if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) sizeBytes = cursor.getLong(sizeIndex)
                }
            }
            val extension = displayName.substringAfterLast('.', "").uppercase(Locale.getDefault())
            val allowed = setOf("PDF", "DOC", "DOCX", "PPT", "PPTX", "MP4", "ZIP", "TXT", "PNG", "JPG")
            if (extension !in allowed) {
                uploadError = "不支持的文件类型：${if (extension.isBlank()) "未知" else extension}（仅支持 PDF/DOC/PPT/MP4/ZIP/TXT/PNG/JPG）"
            } else if (sizeBytes != null && sizeBytes > 100L * 1024 * 1024) {
                uploadError = "文件超过 100 MB 限制，请选择较小的文件"
            } else {
                startUpload(uri, displayName, extension)
            }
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
                                    onClick = { picker.launch("*/*") },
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
                                    text = "上传中 ${(uploadProgress * 100).toInt()}%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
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
                                .clickable(enabled = openingMaterialId == null) {
                                    openingMaterialId = material.id
                                    scope.launch {
                                        try {
                                            tryOpenMaterial(
                                                context, material.id, material.name, material.type
                                            ) { msg ->
                                                android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                        } finally {
                                            openingMaterialId = null
                                        }
                                    }
                                },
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
                            }
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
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
