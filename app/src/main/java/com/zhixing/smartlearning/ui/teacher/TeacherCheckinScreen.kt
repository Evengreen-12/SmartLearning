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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.zhixing.smartlearning.data.model.TeacherCheckin
import com.zhixing.smartlearning.data.model.TeacherCheckinDetail
import com.zhixing.smartlearning.data.model.TeacherCourse
import com.zhixing.smartlearning.data.repository.CheckinRepository
import com.zhixing.smartlearning.data.repository.TeacherCourseRepository
import com.zhixing.smartlearning.ui.components.PageState
import com.zhixing.smartlearning.ui.components.PageStateContent
import com.zhixing.smartlearning.ui.components.ZhxConfirmDialog
import kotlinx.coroutines.launch

/** 教师端课堂签到：按课程发起签到（真实时间窗口），查看签到名单，删除场次。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherCheckinScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pageState by remember { mutableStateOf<PageState<List<TeacherCheckin>>>(PageState.Loading) }
    var isRefreshing by remember { mutableStateOf(false) }
    var courses by remember { mutableStateOf<List<TeacherCourse>>(emptyList()) }
    var courseFilter by remember { mutableStateOf<TeacherCourse?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    var detail by remember { mutableStateOf<TeacherCheckinDetail?>(null) }
    var deleteTarget by remember { mutableStateOf<TeacherCheckin?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }

    suspend fun load(showLoading: Boolean = true) {
        if (showLoading) pageState = PageState.Loading
        try {
            pageState = PageState.Success(CheckinRepository.teacherCheckins(courseFilter?.id))
        } catch (e: Exception) {
            pageState = PageState.Error(e.message)
        }
    }

    LaunchedEffect(courseFilter?.id) { load() }

    LaunchedEffect(Unit) {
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
                text = "课堂签到",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = { showCreate = true },
                shape = RoundedCornerShape(50)
            ) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = "发起签到")
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = courseFilter == null,
                    onClick = { courseFilter = null },
                    label = { Text(text = "全部课程") },
                    colors = teacherFilterChipColors()
                )
            }
            items(courses) { course ->
                FilterChip(
                    selected = courseFilter?.id == course.id,
                    onClick = { courseFilter = course },
                    label = { Text(text = course.title) },
                    colors = teacherFilterChipColors()
                )
            }
        }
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
                            text = "还没有签到记录，点击右上角发起签到",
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
                            CheckinCard(
                                item = item,
                                onOpen = {
                                    scope.launch {
                                        try {
                                            detail = CheckinRepository.teacherDetail(item.id)
                                        } catch (e: Exception) {
                                            notice = e.message ?: "加载签到名单失败"
                                        }
                                    }
                                },
                                onDelete = { deleteTarget = item }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        CheckinCreateDialog(
            courses = courses,
            defaultCourse = courseFilter,
            creating = creating,
            onDismiss = { showCreate = false },
            onCreate = { courseId, title, minutes ->
                scope.launch {
                    creating = true
                    try {
                        CheckinRepository.createCheckin(courseId, title, minutes)
                        showCreate = false
                        courseFilter = courses.firstOrNull { it.id == courseId } ?: courseFilter
                        load(showLoading = false)
                        notice = "签到已发起，学生端现在可以签到"
                    } catch (e: Exception) {
                        notice = e.message ?: "发起签到失败"
                    } finally {
                        creating = false
                    }
                }
            }
        )
    }

    detail?.let { data ->
        AlertDialog(
            onDismissRequest = { detail = null },
            title = { Text(text = data.session.title) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "${data.session.courseTitle} · ${data.session.startAt} 至 ${data.session.endAt}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "已签到 ${data.session.checkedCount} / 应到 ${data.session.totalStudents} 人",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    if (data.records.isEmpty()) {
                        Text(
                            text = "还没有学生签到",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        data.records.forEach { record ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = record.studentName.ifBlank { record.username },
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = record.checkedAt,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { detail = null }) { Text(text = "关闭") }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }

    deleteTarget?.let { target ->
        ZhxConfirmDialog(
            title = "删除签到",
            message = "确定删除《${target.title}》吗？该场次的签到记录将一并删除。",
            confirmText = "删除",
            dismissText = stringResource(R.string.action_cancel),
            onConfirm = {
                deleteTarget = null
                scope.launch {
                    try {
                        CheckinRepository.deleteCheckin(target.id)
                        load(showLoading = false)
                        notice = "签到已删除"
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
private fun CheckinCard(
    item: TeacherCheckin,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (item.active) "进行中" else "已结束",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (item.active) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${item.courseTitle} · ${item.startAt} 至 ${item.endAt}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "已签到 ${item.checkedCount} / ${item.totalStudents} 人",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onOpen) { Text(text = "查看名单") }
                TextButton(onClick = onDelete) {
                    Text(text = "删除", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun CheckinCreateDialog(
    courses: List<TeacherCourse>,
    defaultCourse: TeacherCourse?,
    creating: Boolean,
    onDismiss: () -> Unit,
    onCreate: (courseId: String, title: String, minutes: Int) -> Unit
) {
    var selected by remember { mutableStateOf(defaultCourse ?: courses.firstOrNull()) }
    var title by remember { mutableStateOf("课堂签到") }
    var minutes by remember { mutableStateOf(10) }
    var error by remember { mutableStateOf<String?>(null) }
    val durations = listOf(5, 10, 15, 30)

    AlertDialog(
        onDismissRequest = { if (!creating) onDismiss() },
        title = { Text(text = "发起签到") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (courses.isEmpty()) {
                    Text(
                        text = "还没有课程，请先在课程管理中创建课程",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Text(
                    text = "选择课程",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(courses) { course ->
                        FilterChip(
                            selected = selected?.id == course.id,
                            onClick = { selected = course },
                            label = { Text(text = course.title) },
                            colors = teacherFilterChipColors()
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        error = null
                    },
                    label = { Text(text = "签到标题") },
                    singleLine = true,
                    isError = error != null,
                    supportingText = error?.let { { Text(text = it) } },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium
                )
                Text(
                    text = "开放时长",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(durations) { value ->
                        FilterChip(
                            selected = minutes == value,
                            onClick = { minutes = value },
                            label = { Text(text = "$value 分钟") },
                            colors = teacherFilterChipColors()
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !creating,
                onClick = {
                    val course = selected
                    when {
                        course == null -> error = "请选择课程"
                        title.trim().isEmpty() -> error = "请输入签到标题"
                        else -> onCreate(course.id, title.trim(), minutes)
                    }
                }
            ) {
                Text(text = if (creating) "发起中…" else "立即发起")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !creating) {
                Text(text = stringResource(R.string.action_cancel))
            }
        },
        containerColor = MaterialTheme.colorScheme.surface
    )
}
