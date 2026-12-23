package com.zhixing.smartlearning.ui.teacher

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhixing.smartlearning.R
import com.zhixing.smartlearning.data.model.TeacherAnnouncement
import com.zhixing.smartlearning.data.model.TeacherCourse
import com.zhixing.smartlearning.data.repository.TeacherAnnouncementRepository
import com.zhixing.smartlearning.data.repository.TeacherCourseRepository
import com.zhixing.smartlearning.ui.components.PageState
import com.zhixing.smartlearning.ui.components.PageStateContent
import com.zhixing.smartlearning.ui.components.ZhxConfirmDialog
import kotlinx.coroutines.launch

/**
 * 教师端公告管理：列表（真实接口）、发布、编辑、撤回。
 * 公告可绑定某一门课程，也可作为全站公告（courseId = null）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherAnnouncementScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pageState by remember { mutableStateOf<PageState<List<TeacherAnnouncement>>>(PageState.Loading) }
    var isRefreshing by remember { mutableStateOf(false) }
    var courses by remember { mutableStateOf<List<TeacherCourse>>(emptyList()) }
    var editing by remember { mutableStateOf<TeacherAnnouncement?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<TeacherAnnouncement?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }

    suspend fun load(showLoading: Boolean = true) {
        if (showLoading) pageState = PageState.Loading
        try {
            pageState = PageState.Success(TeacherAnnouncementRepository.list())
        } catch (e: Exception) {
            pageState = PageState.Error(e.message)
        }
    }

    LaunchedEffect(Unit) {
        load()
        courses = runCatching { TeacherCourseRepository.getCourses() }.getOrDefault(emptyList())
    }

    LaunchedEffect(notice) {
        val text = notice ?: return@LaunchedEffect
        android.widget.Toast.makeText(context, text, android.widget.Toast.LENGTH_LONG).show()
        notice = null
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 16.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回")
            }
            Text(
                text = "公告管理",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    editing = null
                    showEditor = true
                },
                shape = RoundedCornerShape(50)
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = "发布公告")
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                scope.launch {
                    isRefreshing = true
                    try {
                        load(showLoading = false)
                    } finally {
                        isRefreshing = false
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            PageStateContent(
                state = pageState,
                modifier = Modifier.fillMaxSize(),
                onRetry = { scope.launch { load() } }
            ) { list ->
                if (list.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "还没有发布公告，点击右上角发布",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(list, key = { it.id }) { item ->
                            AnnouncementCard(
                                item = item,
                                onEdit = {
                                    editing = item
                                    showEditor = true
                                },
                                onDelete = { deleteTarget = item }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        AnnouncementEditorDialog(
            initial = editing,
            courses = courses,
            saving = saving,
            onDismiss = { showEditor = false },
            onSave = { courseId, title, content ->
                scope.launch {
                    saving = true
                    try {
                        val target = editing
                        if (target == null) {
                            TeacherAnnouncementRepository.create(courseId, title, content)
                        } else {
                            TeacherAnnouncementRepository.update(target.id, courseId, title, content)
                        }
                        showEditor = false
                        load(showLoading = false)
                        notice = "公告已保存，学生端即刻可见"
                    } catch (e: Exception) {
                        notice = e.message ?: "保存失败"
                    } finally {
                        saving = false
                    }
                }
            }
        )
    }

    deleteTarget?.let { target ->
        ZhxConfirmDialog(
            title = "撤回公告",
            message = "确定撤回《${target.title}》吗？撤回后学生端将不再显示该公告。",
            confirmText = "撤回",
            dismissText = stringResource(R.string.action_cancel),
            onConfirm = {
                deleteTarget = null
                scope.launch {
                    try {
                        TeacherAnnouncementRepository.delete(target.id)
                        load(showLoading = false)
                        notice = "公告已撤回"
                    } catch (e: Exception) {
                        notice = e.message ?: "撤回失败"
                    }
                }
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun AnnouncementCard(
    item: TeacherAnnouncement,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = buildString {
                    append(item.publishedAt)
                    append(" · ")
                    append(item.courseTitle?.takeIf { it.isNotBlank() } ?: "全站公告")
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = item.content,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onEdit) { Text(text = "编辑") }
                TextButton(onClick = onDelete) {
                    Text(text = "撤回", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun AnnouncementEditorDialog(
    initial: TeacherAnnouncement?,
    courses: List<TeacherCourse>,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: (courseId: String?, title: String, content: String) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title.orEmpty()) }
    var content by remember { mutableStateOf(initial?.content.orEmpty()) }
    var courseId by remember { mutableStateOf(initial?.courseId) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text(text = if (initial == null) "发布公告" else "编辑公告") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        error = null
                    },
                    label = { Text(text = "公告标题") },
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { { Text(text = it) } },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text(text = "公告内容") },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium
                )
                Text(
                    text = "发布范围",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = courseId == null,
                            onClick = { courseId = null },
                            label = { Text(text = "全站") },
                            colors = teacherFilterChipColors()
                        )
                    }
                    items(courses) { course ->
                        FilterChip(
                            selected = courseId == course.id,
                            onClick = { courseId = course.id },
                            label = { Text(text = course.title) },
                            colors = teacherFilterChipColors()
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving,
                onClick = {
                    when {
                        title.trim().isEmpty() -> error = "请输入公告标题"
                        title.trim().length > 60 -> error = "公告标题不能超过 60 个字符"
                        content.trim().isEmpty() -> error = "请输入公告内容"
                        else -> onSave(courseId, title.trim(), content.trim())
                    }
                }
            ) {
                Text(text = if (saving) "保存中…" else "保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving) {
                Text(text = stringResource(R.string.action_cancel))
            }
        },
        containerColor = MaterialTheme.colorScheme.surface
    )
}
