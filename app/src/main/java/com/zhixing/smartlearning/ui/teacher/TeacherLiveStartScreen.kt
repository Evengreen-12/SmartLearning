package com.zhixing.smartlearning.ui.teacher

import android.Manifest
import android.content.pm.PackageManager
import android.view.TextureView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.zhixing.smartlearning.data.auth.AuthServiceLocator
import com.zhixing.smartlearning.data.live.LiveChatSocket
import com.zhixing.smartlearning.data.live.LiveMessageDto
import com.zhixing.smartlearning.data.live.LiveRepository
import com.zhixing.smartlearning.data.live.LiveRoomDto
import com.zhixing.smartlearning.data.live.ZegoHelper
import com.zhixing.smartlearning.data.live.toChatMessage
import com.zhixing.smartlearning.data.model.LiveChatMessage
import com.zhixing.smartlearning.ui.components.PageState
import com.zhixing.smartlearning.ui.components.PageStateContent
import com.zhixing.smartlearning.ui.components.ZhxConfirmDialog
import com.zhixing.smartlearning.ui.components.ZhxPrimaryButton
import com.zhixing.smartlearning.ui.student.home.SimpleTopBar
import im.zego.zegoexpress.ZegoExpressEngine
import im.zego.zegoexpress.callback.IZegoEventHandler
import im.zego.zegoexpress.callback.IZegoRoomLoginCallback
import im.zego.zegoexpress.constants.ZegoPublisherState
import im.zego.zegoexpress.constants.ZegoViewMode
import im.zego.zegoexpress.entity.ZegoCanvas
import im.zego.zegoexpress.entity.ZegoRoomConfig
import im.zego.zegoexpress.entity.ZegoUser
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Locale

private enum class StreamPhase {
    IDLE,
    CONNECTING,
    LIVE,
    FAILED,
    ENDED
}

/**
 * 教师端直播开播页（真实 ZEGO Express 推流）：
 * 1) 从直播后端获取直播间与 Token04；2) 调用后端开播接口更新 live_room 状态；
 * 3) ZEGO 登录房间 + 摄像头预览 + startPublishingStream 推流；
 * 4) 支持切换前后摄像头、麦克风开关、开播计时、结束直播与互动消息。
 */
@Composable
fun TeacherLiveStartScreen(
    liveId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentSessionUser = AuthServiceLocator.sessionManager.currentSession()?.user
    val currentUserId = currentSessionUser?.id
    val teacherName = currentSessionUser?.displayName ?: "教师"

    var pageState by remember { mutableStateOf<PageState<LiveRoomDto>>(PageState.Loading) }
    var phase by remember { mutableStateOf(StreamPhase.IDLE) }
    var elapsedSeconds by rememberSaveable { mutableIntStateOf(0) }
    var selectedCamera by rememberSaveable { mutableStateOf("后置摄像头") }
    var micEnabled by rememberSaveable { mutableStateOf(true) }
    var showCameraDialog by remember { mutableStateOf(false) }
    var showEndConfirm by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var messages by remember { mutableStateOf<List<LiveChatMessage>>(emptyList()) }
    var chatConnected by remember { mutableStateOf<Boolean?>(null) }
    var chatError by remember { mutableStateOf<String?>(null) }
    var messageInput by rememberSaveable { mutableStateOf("") }
    var sendingMessage by remember { mutableStateOf(false) }
    var previewView by remember { mutableStateOf<TextureView?>(null) }
    var zegoEngine by remember { mutableStateOf<ZegoExpressEngine?>(null) }
    var zegoPublished by remember { mutableStateOf(false) }
    var pendingStartAfterPermission by remember { mutableStateOf(false) }
    var startToken by remember { mutableIntStateOf(0) }

    val room = (pageState as? PageState.Success)?.data

    fun mergeMessage(chat: LiveChatMessage) {
        messages = (messages.filterNot { it.id == chat.id } + chat)
            .sortedBy { it.id.toLongOrNull() ?: 0L }
    }

    val chatListener = remember {
        object : LiveChatSocket.Listener {
            override fun onOpen() {
                chatConnected = true
                chatError = null
            }

            override fun onMessage(message: LiveMessageDto) {
                mergeMessage(message.toChatMessage(currentUserId))
            }

            override fun onClosed() {
                chatConnected = false
            }

            override fun onFailure(message: String) {
                chatConnected = false
            }
        }
    }

    DisposableEffect(liveId) {
        val socket = LiveRepository.openChatSocket(liveId, chatListener)
        onDispose { socket.close() }
    }

    fun hasLivePermissions(): Boolean {
        return ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.CAMERA] == true &&
            result[Manifest.permission.RECORD_AUDIO] == true
        if (granted) {
            if (pendingStartAfterPermission) {
                pendingStartAfterPermission = false
                startToken++
            }
        } else {
            pendingStartAfterPermission = false
            phase = StreamPhase.FAILED
            errorMessage = "需要相机和麦克风权限才能开播"
        }
    }

    val eventHandler = remember {
        object : IZegoEventHandler() {
            override fun onPublisherStateUpdate(
                streamID: String?,
                state: ZegoPublisherState?,
                errorCode: Int,
                extendedData: JSONObject?
            ) {
                if (errorCode != 0) {
                    ZegoHelper.runOnMain {
                        phase = StreamPhase.FAILED
                        errorMessage = "推流失败（错误码 $errorCode）"
                    }
                }
            }
        }
    }

    fun cleanupZego() {
        zegoPublished = false
        zegoEngine?.let { engine ->
            runCatching { engine.stopPublishingStream() }
            runCatching { engine.stopPreview() }
            runCatching { engine.logoutRoom() }
        }
        zegoEngine = null
        ZegoHelper.destroyEngine()
    }

    suspend fun performStart() {
        val currentRoom = room ?: return
        if (!hasLivePermissions()) {
            pendingStartAfterPermission = true
            permissionLauncher.launch(
                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
            )
            return
        }
        cleanupZego()
        errorMessage = null
        elapsedSeconds = 0
        phase = StreamPhase.CONNECTING
        try {
            val streamId = currentRoom.effectiveStreamId
            val token = LiveRepository.getToken(currentRoom.roomId, streamId).getOrThrow()
            LiveRepository.startRoom(currentRoom.roomId).getOrThrow()

            val engine = ZegoHelper.createEngine(context, token.appId, eventHandler)
            zegoEngine = engine
            val user = ZegoUser(token.userId, teacherName)
            val roomConfig = ZegoRoomConfig().apply {
                isUserStatusNotify = true
                this.token = token.token
            }
            engine.loginRoom(
                currentRoom.roomId,
                user,
                roomConfig,
                IZegoRoomLoginCallback { errorCode, _ ->
                    ZegoHelper.runOnMain {
                        if (errorCode == 0) {
                            phase = StreamPhase.LIVE
                        } else {
                            phase = StreamPhase.FAILED
                            errorMessage = "进入直播间失败（错误码 $errorCode）"
                            runCatching { ZegoHelper.destroyEngine() }
                            zegoEngine = null
                        }
                    }
                }
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            phase = StreamPhase.FAILED
            errorMessage = e.message ?: "推流失败，请检查网络后重试"
            cleanupZego()
        }
    }

    suspend fun load() {
        pageState = PageState.Loading
        try {
            val loaded = LiveRepository.getRoom(liveId).getOrThrow()
            pageState = PageState.Success(loaded)
            messages = LiveRepository.getLiveMessages(loaded.roomId)
                .getOrElse { emptyList() }
                .map { it.toChatMessage(currentUserId) }
            phase = when (loaded.status) {
                0 -> StreamPhase.IDLE
                1 -> StreamPhase.LIVE
                2 -> StreamPhase.ENDED
                else -> StreamPhase.IDLE
            }
            if (loaded.status == 1) {
                startToken++
            }
        } catch (e: Exception) {
            pageState = PageState.Error(e.message)
        }
    }

    LaunchedEffect(liveId) { load() }

    LaunchedEffect(startToken) {
        if (startToken > 0) {
            performStart()
        }
    }

    // 进入直播间后启动本地预览并开始推流
    LaunchedEffect(phase, previewView, zegoEngine, room?.streamId) {
        val engine = zegoEngine
        val view = previewView
        val currentRoom = room
        if (phase == StreamPhase.LIVE && engine != null && currentRoom != null && !zegoPublished) {
            if (view != null) {
                engine.useFrontCamera(selectedCamera == "前置摄像头")
                engine.muteMicrophone(!micEnabled)
                engine.startPreview(
                    ZegoCanvas(view).apply { viewMode = ZegoViewMode.ASPECT_FILL }
                )
                zegoPublished = true
                engine.startPublishingStream(currentRoom.effectiveStreamId)
            }
        }
    }

    LaunchedEffect(phase) {
        if (phase == StreamPhase.LIVE) {
            while (true) {
                delay(1000)
                elapsedSeconds++
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { cleanupZego() }
    }

    fun sendMessage() {
        val content = messageInput.trim()
        val currentRoom = room
        if (content.isEmpty() || sendingMessage || currentRoom == null) return
        sendingMessage = true
        scope.launch {
            try {
                LiveRepository.sendLiveMessage(currentRoom.roomId, content)
                    .onSuccess { saved ->
                        mergeMessage(saved.toChatMessage(currentUserId))
                        messageInput = ""
                        chatError = null
                    }
                    .onFailure { chatError = it.message }
            } finally {
                sendingMessage = false
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        SimpleTopBar(title = room?.title ?: "直播开播", onBack = onBack)
        PageStateContent(
            state = pageState,
            modifier = Modifier.fillMaxSize(),
            onRetry = { scope.launch { load() } }
        ) { currentRoom ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 摄像头预览区
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(18.dp))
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
                    AndroidView(
                        factory = { ctx ->
                            TextureView(ctx).also { view ->
                                previewView = view
                            }
                        },
                        update = { view -> previewView = view },
                        modifier = Modifier.fillMaxSize()
                    )
                    if (phase != StreamPhase.LIVE) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Outlined.Videocam,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(46.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = when (phase) {
                                    StreamPhase.IDLE -> "点击开始直播后将开启摄像头预览"
                                    StreamPhase.CONNECTING -> "正在获取推流地址并进入直播间…"
                                    StreamPhase.FAILED -> "推流未开启"
                                    StreamPhase.ENDED -> "直播已结束"
                                    else -> ""
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                    Text(
                        text = phaseLabel(phase),
                        style = MaterialTheme.typography.labelMedium,
                        color = phaseColor(phase),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                    if (phase == StreamPhase.CONNECTING) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                    }
                    if (phase == StreamPhase.LIVE) {
                        Text(
                            text = "已开播 ${formatElapsed(elapsedSeconds)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(10.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.Black.copy(alpha = 0.55f))
                                .padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }

                // 设备控制
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "直播设置",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showCameraDialog = true },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(50),
                                enabled = phase != StreamPhase.CONNECTING && phase != StreamPhase.ENDED
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Videocam,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(text = "选择摄像头", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = {
                                    selectedCamera = if (selectedCamera == "前置摄像头") {
                                        "后置摄像头"
                                    } else {
                                        "前置摄像头"
                                    }
                                    if (phase == StreamPhase.LIVE) {
                                        zegoEngine?.useFrontCamera(selectedCamera == "前置摄像头")
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(50),
                                enabled = phase != StreamPhase.CONNECTING && phase != StreamPhase.ENDED
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.SwapHoriz,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(text = "切换摄像头", maxLines = 1)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (micEnabled) Icons.Outlined.Mic else Icons.Outlined.MicOff,
                                contentDescription = null,
                                tint = if (micEnabled) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "麦克风（当前：$selectedCamera）",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = if (micEnabled) "已开启" else "已关闭",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = micEnabled,
                                onCheckedChange = { enabled ->
                                    micEnabled = enabled
                                    if (phase == StreamPhase.LIVE) {
                                        zegoEngine?.muteMicrophone(!enabled)
                                    }
                                }
                            )
                        }
                    }
                }

                // 直播状态
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "关联课程：${currentRoom.courseTitle ?: currentRoom.courseId}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "直播状态：",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = phaseLabel(phase),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = phaseColor(phase)
                            )
                        }
                        if (phase == StreamPhase.LIVE) {
                            Text(
                                text = "开播时长：${formatElapsed(elapsedSeconds)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Text(
                            text = "直播间：${currentRoom.roomId} · 流ID：${currentRoom.effectiveStreamId}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (errorMessage != null) {
                            Text(
                                text = errorMessage ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        if (phase == StreamPhase.ENDED) {
                            Text(
                                text = "直播已结束",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // 互动消息区
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "互动消息（${messages.size}）",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = when (chatConnected) {
                                    true -> "实时聊天已连接"
                                    false -> "聊天连接断开，重连中…"
                                    null -> "聊天连接中…"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = when (chatConnected) {
                                    true -> MaterialTheme.colorScheme.primary
                                    false -> MaterialTheme.colorScheme.error
                                    null -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        if (chatError != null) {
                            Text(
                                text = chatError ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        if (messages.isEmpty()) {
                            Text(
                                text = "暂无互动消息",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp)
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                messages.forEach { message ->
                                    Column {
                                        Text(
                                            text = "${message.author} · ${message.time}" +
                                                if (message.isTeacher) " · 教师" else "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (message.isTeacher) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = message.content,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                    }
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = messageInput,
                                onValueChange = { messageInput = it },
                                modifier = Modifier.weight(1f),
                                placeholder = {
                                    Text(
                                        text = if (phase == StreamPhase.ENDED) {
                                            "直播已结束，无法发送消息"
                                        } else {
                                            "回复学生消息…"
                                        }
                                    )
                                },
                                enabled = phase != StreamPhase.ENDED,
                                maxLines = 3,
                                shape = MaterialTheme.shapes.medium
                            )
                            Button(
                                onClick = { sendMessage() },
                                enabled = phase != StreamPhase.ENDED &&
                                    messageInput.isNotBlank() && !sendingMessage,
                                shape = RoundedCornerShape(50)
                            ) {
                                if (sendingMessage) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Text(text = "发送")
                                }
                            }
                        }
                    }
                }

                when (phase) {
                    StreamPhase.IDLE, StreamPhase.FAILED -> {
                        ZhxPrimaryButton(
                            text = if (phase == StreamPhase.FAILED) "重试推流" else "开始直播",
                            onClick = { startToken++ }
                        )
                    }

                    StreamPhase.CONNECTING -> {
                        ZhxPrimaryButton(
                            text = "加载中…",
                            onClick = {},
                            loading = true,
                            enabled = false
                        )
                    }

                    StreamPhase.LIVE -> {
                        OutlinedButton(
                            onClick = { showEndConfirm = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Text(
                                text = "结束直播",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }

                    StreamPhase.ENDED -> {
                        ZhxPrimaryButton(
                            text = "直播已结束",
                            onClick = {},
                            enabled = false
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }

    if (showCameraDialog) {
        val cameras = listOf("后置摄像头", "前置摄像头")
        AlertDialog(
            onDismissRequest = { showCameraDialog = false },
            title = { Text(text = "选择摄像头") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    cameras.forEach { camera ->
                        TextButton(
                            onClick = {
                                selectedCamera = camera
                                if (phase == StreamPhase.LIVE) {
                                    zegoEngine?.useFrontCamera(camera == "前置摄像头")
                                }
                                showCameraDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = camera,
                                color = if (camera == selectedCamera) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCameraDialog = false }) { Text(text = "关闭") }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }

    if (showEndConfirm) {
        ZhxConfirmDialog(
            title = "结束直播",
            message = "确定要结束当前直播吗？结束后学生将无法继续观看。",
            confirmText = "确定",
            dismissText = "取消",
            onConfirm = {
                showEndConfirm = false
                scope.launch {
                    cleanupZego()
                    LiveRepository.endRoom(liveId).onFailure {
                        errorMessage = it.message
                    }
                    phase = StreamPhase.ENDED
                }
            },
            onDismiss = { showEndConfirm = false }
        )
    }
}

private fun phaseLabel(phase: StreamPhase): String = when (phase) {
    StreamPhase.IDLE -> "未开播"
    StreamPhase.CONNECTING -> "加载中"
    StreamPhase.LIVE -> "直播中"
    StreamPhase.FAILED -> "推流失败"
    StreamPhase.ENDED -> "已结束"
}

@Composable
private fun phaseColor(phase: StreamPhase): Color = when (phase) {
    StreamPhase.IDLE -> MaterialTheme.colorScheme.onSurfaceVariant
    StreamPhase.CONNECTING -> MaterialTheme.colorScheme.primary
    StreamPhase.LIVE -> MaterialTheme.colorScheme.error
    StreamPhase.FAILED -> MaterialTheme.colorScheme.error
    StreamPhase.ENDED -> MaterialTheme.colorScheme.onSurfaceVariant
}

private fun formatElapsed(totalSeconds: Int): String {
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.getDefault(), "%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
    }
}
