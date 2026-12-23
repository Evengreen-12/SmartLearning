package com.zhixing.smartlearning.ui.teacher

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.zhixing.smartlearning.R
import com.zhixing.smartlearning.data.model.CourseLevel
import com.zhixing.smartlearning.data.model.TeacherCourse
import com.zhixing.smartlearning.data.model.TeacherCourseStatus
import com.zhixing.smartlearning.data.settings.ServerConfig
import com.zhixing.smartlearning.data.repository.TeacherCourseRepository
import com.zhixing.smartlearning.data.upload.FileMetaResolver
import com.zhixing.smartlearning.data.upload.PickedFile
import com.zhixing.smartlearning.ui.components.PageState
import com.zhixing.smartlearning.ui.components.PageStateContent
import com.zhixing.smartlearning.ui.components.ZhxConfirmDialog
import kotlinx.coroutines.launch

/** T02 课程管理：课程列表、筛选、搜索、创建/编辑（含封面上传）、发布、下架与删除。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherCoursesScreen(
    onOpenCourse: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pageState by remember { mutableStateOf<PageState<List<TeacherCourse>>>(PageState.Loading) }
    var isRefreshing by remember { mutableStateOf(false) }
    var statusFilter by rememberSaveable { mutableStateOf<TeacherCourseStatus?>(null) }
    var keyword by rememberSaveable { mutableStateOf("") }
    var editingCourse by remember { mutableStateOf<TeacherCourse?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var unpublishTarget by remember { mutableStateOf<TeacherCourse?>(null) }
    var deleteTarget by remember { mutableStateOf<TeacherCourse?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    suspend fun load(showLoading: Boolean = true) {
        if (showLoading) pageState = PageState.Loading
        try {
            pageState = PageState.Success(TeacherCourseRepository.getCourses())
        } catch (e: Exception) {
            pageState = PageState.Error(e.message)
        }
    }

    LaunchedEffect(Unit) { load() }

    LaunchedEffect(notice) {
        val text = notice ?: return@LaunchedEffect
        android.widget.Toast.makeText(context, text, android.widget.Toast.LENGTH_LONG).show()
        notice = null
    }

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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "课程管理",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    editingCourse = null
                    showEditor = true
                },
                shape = RoundedCornerShape(50)
            ) {
                Icon(imageVector = Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = "创建课程")
            }
        }
        OutlinedTextField(
            value = keyword,
            onValueChange = { keyword = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            placeholder = { Text(text = "搜索课程名称 / 简介") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            trailingIcon = {
                if (keyword.isNotEmpty()) {
                    IconButton(onClick = { keyword = "" }) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "清除搜索",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            singleLine = true,
            shape = MaterialTheme.shapes.medium
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = statusFilter == null,
                    onClick = { statusFilter = null },
                    label = { Text(text = "全部") },
                    colors = teacherFilterChipColors()
                )
            }
            items(TeacherCourseStatus.entries) { status ->
                FilterChip(
                    selected = statusFilter == status,
                    onClick = { statusFilter = status },
                    label = { Text(text = status.label) },
                    colors = teacherFilterChipColors()
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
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
            ) { courses ->
                val filtered = courses.filter { course ->
                    (statusFilter == null || course.status == statusFilter) &&
                        (keyword.isBlank() || course.title.contains(keyword.trim(), ignoreCase = true) ||
                            course.description.contains(keyword.trim(), ignoreCase = true))
                }
                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (courses.isEmpty()) "还没有课程，点击右上角创建课程" else "没有符合条件的课程",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filtered, key = { it.id }) { course ->
                            TeacherCourseCard(
                                course = course,
                                onClick = { onOpenCourse(course.id) },
                                onEdit = {
                                    editingCourse = course
                                    showEditor = true
                                },
                                onPublish = {
                                    scope.launch {
                                        try {
                                            TeacherCourseRepository.publishCourse(course.id)
                                            load(showLoading = false)
                                        } catch (e: Exception) {
                                            notice = e.message ?: "发布失败"
                                        }
                                    }
                                },
                                onUnpublish = { unpublishTarget = course },
                                onDelete = { deleteTarget = course }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        CourseEditDialog(
            initial = editingCourse,
            saving = isSaving,
            onDismiss = { showEditor = false },
            onSave = { title, description, category, level, publishNow, cover ->
                scope.launch {
                    val editing = editingCourse
                    isSaving = true
                    try {
                        val courseId = if (editing == null) {
                            TeacherCourseRepository.createCourse(
                                title, description, category, level, publishNow = false, coverUrl = null
                            )
                        } else {
                            TeacherCourseRepository.updateCourse(
                                editing.id, title, description, category, level
                            )
                            editing.id
                        }
                        if (cover != null) {
                            TeacherCourseRepository.uploadCourseCover(
                                context = context,
                                courseId = courseId,
                                uri = cover.uri,
                                name = cover.name,
                                sizeBytes = cover.sizeBytes,
                                mimeType = cover.mimeType
                            )
                        }
                        if (editing == null && publishNow) {
                            TeacherCourseRepository.publishCourse(courseId)
                        }
                        showEditor = false
                        load(showLoading = false)
                        notice = if (cover != null) "课程已保存，封面已上传" else "课程已保存"
                    } catch (e: Exception) {
                        notice = e.message ?: "保存失败"
                    } finally {
                        isSaving = false
                    }
                }
            }
        )
    }

    unpublishTarget?.let { target ->
        ZhxConfirmDialog(
            title = "下架课程",
            message = "确定要下架《${target.title}》吗？下架后学生端将不再展示该课程。",
            confirmText = stringResource(R.string.action_confirm),
            dismissText = stringResource(R.string.action_cancel),
            onConfirm = {
                unpublishTarget = null
                scope.launch {
                    try {
                        TeacherCourseRepository.unpublishCourse(target.id)
                        load(showLoading = false)
                    } catch (e: Exception) {
                        notice = e.message ?: "下架失败"
                    }
                }
            },
            onDismiss = { unpublishTarget = null }
        )
    }

    deleteTarget?.let { target ->
        ZhxConfirmDialog(
            title = "删除课程",
            message = "确定要永久删除《${target.title}》吗？章节、课时、资料与视频将一并删除，且无法恢复。已有学生选课或学习记录的课程不能删除，请改用下架。",
            confirmText = "删除",
            dismissText = stringResource(R.string.action_cancel),
            onConfirm = {
                deleteTarget = null
                scope.launch {
                    try {
                        TeacherCourseRepository.deleteCourse(target.id)
                        load(showLoading = false)
                        notice = "课程已删除"
                    } catch (e: Exception) {
                        notice = e.message ?: "删除失败"
                    }
                }
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
internal fun teacherFilterChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
    selectedLabelColor = MaterialTheme.colorScheme.primary,
    containerColor = MaterialTheme.colorScheme.surface,
    labelColor = MaterialTheme.colorScheme.onSurfaceVariant
)

/** 把服务端返回的封面地址补全为可加载的绝对地址。 */
internal fun coverImageUrl(raw: String?): String? {
    val value = raw?.trim().orEmpty()
    if (value.isEmpty()) return null
    return if (value.startsWith("http://") || value.startsWith("https://")) {
        value
    } else {
        ServerConfig.apiBaseUrl.trimEnd('/') + "/" + value.trimStart('/')
    }
}

@Composable
private fun CourseCoverThumb(url: String?) {
    val resolved = coverImageUrl(url)
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        if (resolved != null) {
            AsyncImage(
                model = resolved,
                contentDescription = "课程封面",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Outlined.Image,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TeacherCourseCard(
    course: TeacherCourse,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onPublish: () -> Unit,
    onUnpublish: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CourseCoverThumb(url = course.coverImg)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = course.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = course.status.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = when (course.status) {
                                TeacherCourseStatus.PUBLISHED -> MaterialTheme.colorScheme.primary
                                TeacherCourseStatus.DRAFT -> MaterialTheme.colorScheme.onSurfaceVariant
                                TeacherCourseStatus.UNPUBLISHED -> MaterialTheme.colorScheme.error
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = course.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${course.category} · ${course.level} · ${course.studentCount} 名学生 · 更新于 ${course.updatedAt}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onEdit) {
                    Text(text = "编辑")
                }
                when (course.status) {
                    TeacherCourseStatus.DRAFT, TeacherCourseStatus.UNPUBLISHED -> {
                        TextButton(onClick = onPublish) {
                            Text(text = "发布")
                        }
                    }

                    TeacherCourseStatus.PUBLISHED -> {
                        TextButton(onClick = onUnpublish) {
                            Text(
                                text = "下架",
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
                TextButton(onClick = onDelete) {
                    Text(text = "删除", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun CourseEditDialog(
    initial: TeacherCourse?,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: (title: String, description: String, category: String, level: String,
             publishNow: Boolean, cover: PickedFile?) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var description by remember { mutableStateOf(initial?.description.orEmpty()) }
    var pickedCover by remember { mutableStateOf<PickedFile?>(null) }
    val uploading = saving
    // 分类来自后端 /course-categories；加载失败时退回占位项，仍可提交到已缓存分类
    var categories by remember { mutableStateOf(emptyList<String>()) }
    var category by remember { mutableStateOf(initial?.category.orEmpty()) }
    var level by remember {
        mutableStateOf(initial?.level?.takeIf { it in CourseLevel.labels } ?: CourseLevel.labels[1])
    }
    var error by remember { mutableStateOf<String?>(null) }
    val levels = CourseLevel.labels

    val coverPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        val file = FileMetaResolver.resolve(context, uri)
        when {
            file.extension !in setOf("JPG", "JPEG", "PNG", "WEBP") ->
                error = "封面仅支持 JPG / PNG / WEBP（当前：${file.extension.ifBlank { "未知" }}）"
            file.sizeBytes > 5L * 1024 * 1024 ->
                error = "封面不能超过 5 MB（当前 ${file.sizeText}）"
            else -> {
                pickedCover = file
                error = null
            }
        }
    }

    LaunchedEffect(Unit) {
        categories = runCatching { TeacherCourseRepository.categoryNames() }.getOrDefault(emptyList())
        if (category.isBlank()) category = categories.firstOrNull().orEmpty()
    }

    fun validate(): Boolean {
        error = when {
            title.trim().isEmpty() -> "请输入课程名称"
            title.trim().length > 30 -> "课程名称不能超过 30 个字符"
            description.trim().isEmpty() -> "请输入课程简介"
            category.isBlank() -> "请选择课程分类"
            else -> null
        }
        return error == null
    }

    AlertDialog(
        onDismissRequest = { if (!uploading) onDismiss() },
        title = { Text(text = if (initial == null) "创建课程" else "编辑课程") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        error = null
                    },
                    label = { Text(text = "课程名称") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { { Text(text = it) } },
                    shape = MaterialTheme.shapes.medium
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(text = "课程简介") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                    shape = MaterialTheme.shapes.medium
                )
                Text(
                    text = "课程封面（可选，JPG/PNG/WEBP，≤5MB）",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val preview = pickedCover?.uri ?: initial?.coverImg?.let { coverImageUrl(it) }
                    Box(
                        modifier = Modifier
                            .size(88.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        if (preview != null) {
                            AsyncImage(
                                model = preview,
                                contentDescription = "封面预览",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Image,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        OutlinedButton(
                            onClick = { coverPicker.launch(arrayOf("image/*")) },
                            enabled = !uploading
                        ) {
                            Text(text = if (preview == null) "选择封面图片" else "更换封面")
                        }
                        pickedCover?.let {
                            Text(
                                text = "${it.name} · ${it.sizeText}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Text(
                    text = "分类",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (categories.isEmpty()) {
                        item {
                            Text(
                                text = "分类加载失败，请关闭弹窗后重试",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    items(categories) { item ->
                        FilterChip(
                            selected = category == item,
                            onClick = { category = item },
                            label = { Text(text = item) },
                            colors = teacherFilterChipColors()
                        )
                    }
                }
                Text(
                    text = "难度",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(levels) { item ->
                        FilterChip(
                            selected = level == item,
                            onClick = { level = item },
                            label = { Text(text = item) },
                            colors = teacherFilterChipColors()
                        )
                    }
                }
                if (uploading) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(text = "正在保存…", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            Row {
                if (initial == null) {
                    TextButton(
                        enabled = !uploading,
                        onClick = {
                            if (validate()) {
                                onSave(title, description, category, level, false, pickedCover)
                            }
                        }
                    ) {
                        Text(text = "保存草稿")
                    }
                    TextButton(
                        enabled = !uploading,
                        onClick = {
                            if (validate()) {
                                onSave(title, description, category, level, true, pickedCover)
                            }
                        }
                    ) {
                        Text(text = "发布")
                    }
                } else {
                    TextButton(
                        enabled = !uploading,
                        onClick = {
                            if (validate()) {
                                onSave(title, description, category, level, false, pickedCover)
                            }
                        }
                    ) {
                        Text(text = "保存")
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !uploading) {
                Text(text = stringResource(R.string.action_cancel))
            }
        },
        containerColor = MaterialTheme.colorScheme.surface
    )
}
