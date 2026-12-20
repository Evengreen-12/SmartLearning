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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhixing.smartlearning.data.auth.AuthServiceLocator
import com.zhixing.smartlearning.data.live.LiveRepository
import com.zhixing.smartlearning.data.live.LiveRoomDto
import com.zhixing.smartlearning.data.live.toChatMessage
import com.zhixing.smartlearning.data.mock.MockTeacherRepository
import com.zhixing.smartlearning.data.model.LiveChatMessage
import com.zhixing.smartlearning.data.model.TeacherCourse
import com.zhixing.smartlearning.ui.components.PageState
import com.zhixing.smartlearning.ui.components.PageStateContent
import com.zhixing.smartlearning.ui.student.home.SimpleTopBar
import kotlinx.coroutines.launch

private data class LiveManageData(
    val rooms: List<LiveRoomDto>,
    val courses: List<TeacherCourse>
)

/** T08 直播管理：对接 server-live 后端，创建直播间、进入开播页、查看与回复互动消息。 */
@Composable
fun TeacherLiveManageScreen(
    onBack: () -> Unit,
    onOpenLiveStart: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var pageState by remember { mutableStateOf<PageState<LiveManageData>>(PageState.Loading) }
    var showCreate by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var messageRoomId by remember { mutableStateOf<String?>(null) }
    var dialogMessages by remember { mutableStateOf<List<LiveChatMessage>>(emptyList()) }

    val currentSessionUser = AuthServiceLocator.sessionManager.currentSession()?.user
    val currentUserId = currentSessionUser?.id
    val teacherName = currentSessionUser?.displayName ?: "教师"

    suspend fun load(showLoading: Boolean = true) {
        if (showLoading) pageState = PageState.Loading
        try {
            val rooms = LiveRepository.getRooms().getOrThrow()
            val courses = MockTeacherRepository.getCourses()
            pageState = PageState.Success(LiveManageData(rooms, courses))
        } catch (e: Exception) {
            pageState = PageState.Error(e.message)
        }
    }

    LaunchedEffect(Unit) { load() }

    Column(modifier = modifier.fillMaxSize()) {
        SimpleTopBar(title = "直播管理", onBack = onBack)
        PageStateContent(
            state = pageState,
            modifier = Modifier.fillMaxSize(),
            onRetry = { scope.launch { load() } }
        ) { data ->
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "共 ${data.rooms.size} 场直播",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            message = null
                            showCreate = true
                        },
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(text = "创建直播")
                    }
                }
                message?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                    )
                }
                if (data.rooms.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "暂无直播，点击右上角创建直播",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(data.rooms, key = { it.roomId }) { room ->
                            val statusLabel = when (room.status) {
                                0 -> "未开播"
                                1 -> "直播中"
                                2 -> "已结束"
                                else -> "未知"
                            }
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = room.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.padding(start = 6.dp))
                                        Text(
                                            text = statusLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = when (room.status) {
                                                1 -> MaterialTheme.colorScheme.error
                                                0 -> MaterialTheme.colorScheme.primary
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "${room.courseTitle ?: room.courseId} · 直播间：${room.roomId}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "直播方式：ZEGO 云直播",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        TextButton(
                                            onClick = {
                                                messageRoomId = room.roomId
                                                dialogMessages = emptyList()
                                                scope.launch {
                                                    LiveRepository.getLiveMessages(room.roomId)
                                                        .onSuccess { list ->
                                                            dialogMessages = list.map {
                                                                it.toChatMessage(currentUserId)
                                                            }
                                                        }
                                                }
                                            }
                                        ) {
                                            Text(text = "互动消息")
                                        }
                                        when (room.status) {
                                            0 -> {
                                                Button(
                                                    onClick = { onOpenLiveStart(room.roomId) },
                                                    shape = RoundedCornerShape(50)
                                                ) {
                                                    Text(text = "进入开播页")
                                                }
                                            }

                                            1 -> {
                                                OutlinedButton(
                                                    onClick = { onOpenLiveStart(room.roomId) },
                                                    shape = RoundedCornerShape(50)
                                                ) {
                                                    Text(text = "直播控制")
                                                }
                                            }

                                            else -> Unit
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        val courses = (pageState as? PageState.Success)?.data?.courses.orEmpty()
        LiveCreateDialog(
            courses = courses,
            onDismiss = { showCreate = false },
            onSave = { title, courseId ->
                scope.launch {
                    LiveRepository.createRoom(courseId, title)
                        .onSuccess {
                            showCreate = false
                            load()
                        }
                        .onFailure {
                            showCreate = false
                            message = it.message
                        }
                }
            }
        )
    }

    messageRoomId?.let { roomId ->
        val roomTitle = (pageState as? PageState.Success)?.data?.rooms
            ?.firstOrNull { it.roomId == roomId }?.title ?: "互动消息"
        LiveMessagesDialog(
            roomTitle = roomTitle,
            messages = dialogMessages,
            onDismiss = { messageRoomId = null },
            onSend = { content ->
                scope.launch {
                    LiveRepository.sendLiveMessage(roomId, content)
                        .onSuccess { saved ->
                            val chat = saved.toChatMessage(currentUserId)
                            dialogMessages = (dialogMessages.filterNot { it.id == chat.id } + chat)
                                .sortedBy { it.id.toLongOrNull() ?: 0L }
                        }
                        .onFailure {
                            message = it.message
                        }
                }
            }
        )
    }
}

@Composable
private fun LiveMessagesDialog(
    roomTitle: String,
    messages: List<LiveChatMessage>,
    onDismiss: () -> Unit,
    onSend: (String) -> Unit
) {
    var input by remember(roomTitle) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "互动消息 · $roomTitle") },
        text = {
            Column(modifier = Modifier.heightIn(max = 420.dp)) {
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (messages.isEmpty()) {
                        Text(
                            text = "暂无互动消息",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        messages.forEach { message ->
                            Column {
                                Text(
                                    text = "${message.author} · ${message.time}" +
                                        if (message.isTeacher) " · 教师" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (message.isTeacher) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = message.content,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(text = "回复学生消息…") },
                    maxLines = 3,
                    shape = MaterialTheme.shapes.medium
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (input.isNotBlank()) {
                        onSend(input.trim())
                        input = ""
                    }
                },
                enabled = input.isNotBlank()
            ) {
                Text(text = "发送")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(text = "关闭") }
        },
        containerColor = MaterialTheme.colorScheme.surface
    )
}

@Composable
private fun LiveCreateDialog(
    courses: List<TeacherCourse>,
    onDismiss: () -> Unit,
    onSave: (title: String, courseId: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var courseId by remember { mutableStateOf(courses.firstOrNull()?.id.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "创建直播") },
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
                    label = { Text(text = "直播标题") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium
                )
                Text(
                    text = "关联课程（仅可为本人名下课程创建）",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(courses) { course ->
                        FilterChip(
                            selected = courseId == course.id,
                            onClick = { courseId = course.id },
                            label = { Text(text = course.title) },
                            colors = teacherFilterChipColors()
                        )
                    }
                }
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
                    error = when {
                        title.trim().isEmpty() -> "请输入直播标题"
                        courseId.isBlank() -> "请选择关联课程"
                        else -> null
                    }
                    if (error == null) onSave(title.trim(), courseId)
                }
            ) {
                Text(text = "创建")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(text = "取消") }
        },
        containerColor = MaterialTheme.colorScheme.surface
    )
}
