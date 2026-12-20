package com.zhixing.smartlearning.ui.teacher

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhixing.smartlearning.data.mock.MockTeacherRepository
import com.zhixing.smartlearning.data.model.TeacherDiscussion
import com.zhixing.smartlearning.data.model.TeacherDiscussionStatus
import com.zhixing.smartlearning.ui.components.PageState
import com.zhixing.smartlearning.ui.components.PageStateContent
import com.zhixing.smartlearning.ui.components.ZhxConfirmDialog
import com.zhixing.smartlearning.ui.student.home.SimpleTopBar
import kotlinx.coroutines.launch

/** T09 讨论管理：课程/状态筛选、查看帖子与回复、教师回复、隐藏/删除违规内容。 */
@Composable
fun TeacherDiscussionManageScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var pageState by remember { mutableStateOf<PageState<List<TeacherDiscussion>>>(PageState.Loading) }
    var courseFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var statusFilter by rememberSaveable { mutableStateOf<TeacherDiscussionStatus?>(null) }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var replyText by remember { mutableStateOf("") }
    var confirmHideId by remember { mutableStateOf<String?>(null) }
    var confirmDeleteId by remember { mutableStateOf<String?>(null) }

    suspend fun load() {
        try {
            pageState = PageState.Success(MockTeacherRepository.getDiscussions())
        } catch (e: Exception) {
            pageState = PageState.Error(e.message)
        }
    }

    LaunchedEffect(Unit) { load() }

    Column(modifier = modifier.fillMaxSize()) {
        SimpleTopBar(title = "讨论管理", onBack = onBack)
        PageStateContent(
            state = pageState,
            modifier = Modifier.fillMaxSize(),
            onRetry = { scope.launch { load() } }
        ) { discussions ->
            val courseOptions = discussions.map { it.courseId to it.courseTitle }.distinctBy { it.first }
            val filtered = discussions.filter { discussion ->
                (courseFilter == null || discussion.courseId == courseFilter) &&
                    (statusFilter == null || discussion.status == statusFilter)
            }
            Column(modifier = Modifier.fillMaxSize()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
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
                    items(courseOptions) { (courseId, title) ->
                        FilterChip(
                            selected = courseFilter == courseId,
                            onClick = { courseFilter = courseId },
                            label = { Text(text = title) },
                            colors = teacherFilterChipColors()
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = statusFilter == null,
                            onClick = { statusFilter = null },
                            label = { Text(text = "全部状态") },
                            colors = teacherFilterChipColors()
                        )
                    }
                    items(TeacherDiscussionStatus.entries) { status ->
                        FilterChip(
                            selected = statusFilter == status,
                            onClick = { statusFilter = status },
                            label = { Text(text = status.label) },
                            colors = teacherFilterChipColors()
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "暂无符合条件的讨论",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filtered, key = { it.id }) { discussion ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedId = discussion.id
                                        replyText = ""
                                    },
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = discussion.courseTitle,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = discussion.status.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = when (discussion.status) {
                                                TeacherDiscussionStatus.PENDING -> MaterialTheme.colorScheme.error
                                                TeacherDiscussionStatus.REPLIED -> MaterialTheme.colorScheme.primary
                                                TeacherDiscussionStatus.HIDDEN -> MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = discussion.content,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "${discussion.author} · ${discussion.createdAt} · ${discussion.replies.size} 条回复",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val selected = (pageState as? PageState.Success)?.data?.firstOrNull { it.id == selectedId }
    if (selected != null) {
        AlertDialog(
            onDismissRequest = { selectedId = null },
            title = { Text(text = "讨论详情") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = selected.courseTitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${selected.author} · ${selected.createdAt} · ${selected.status.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = selected.content,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        if (selected.status != TeacherDiscussionStatus.HIDDEN) {
                            TextButton(
                                onClick = {
                                    confirmHideId = selected.id
                                    selectedId = null
                                }
                            ) {
                                Text(text = "隐藏")
                            }
                        }
                        TextButton(
                            onClick = {
                                confirmDeleteId = selected.id
                                selectedId = null
                            }
                        ) {
                            Text(text = "删除", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "回复（${selected.replies.size}）",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (selected.replies.isEmpty()) {
                        Text(
                            text = "暂无回复",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        selected.replies.forEach { reply ->
                            Column {
                                Text(
                                    text = "${reply.author} · ${reply.createdAt}" + if (reply.isTeacher) " · 教师" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (reply.isTeacher) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = reply.content,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    OutlinedTextField(
                        value = replyText,
                        onValueChange = { replyText = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(text = "回复学生…") },
                        maxLines = 3,
                        shape = MaterialTheme.shapes.medium
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val text = replyText.trim()
                        if (text.isEmpty()) return@TextButton
                        scope.launch {
                            MockTeacherRepository.replyDiscussion(selected.id, text)
                            replyText = ""
                            load()
                        }
                    },
                    enabled = replyText.isNotBlank()
                ) {
                    Text(text = "发送回复")
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedId = null }) { Text(text = "关闭") }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }

    confirmHideId?.let { id ->
        ZhxConfirmDialog(
            title = "隐藏讨论",
            message = "隐藏后学生端将不再展示该讨论，确认隐藏？",
            confirmText = "确定",
            dismissText = "取消",
            onConfirm = {
                confirmHideId = null
                scope.launch {
                    MockTeacherRepository.hideDiscussion(id)
                    load()
                }
            },
            onDismiss = { confirmHideId = null }
        )
    }

    confirmDeleteId?.let { id ->
        ZhxConfirmDialog(
            title = "删除讨论",
            message = "删除后讨论及其回复将无法恢复，确认删除？",
            confirmText = "确定",
            dismissText = "取消",
            onConfirm = {
                confirmDeleteId = null
                scope.launch {
                    MockTeacherRepository.deleteDiscussion(id)
                    load()
                }
            },
            onDismiss = { confirmDeleteId = null }
        )
    }
}
