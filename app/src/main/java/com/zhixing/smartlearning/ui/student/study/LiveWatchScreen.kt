package com.zhixing.smartlearning.ui.student.study

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.view.TextureView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.People
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.zhixing.smartlearning.data.auth.AuthServiceLocator
import com.zhixing.smartlearning.data.live.LiveChatSocket
import com.zhixing.smartlearning.data.live.LiveCohostDto
import com.zhixing.smartlearning.data.live.LiveMessageDto
import com.zhixing.smartlearning.data.live.LiveOnlineDto
import com.zhixing.smartlearning.data.live.LiveRepository
import com.zhixing.smartlearning.data.live.LiveRoomDto
import com.zhixing.smartlearning.data.live.ZegoHelper
import com.zhixing.smartlearning.data.live.toChatMessage
import com.zhixing.smartlearning.data.model.LiveChatMessage
import com.zhixing.smartlearning.ui.components.DanmakuEntry
import com.zhixing.smartlearning.ui.components.LiveDanmakuOverlay
import com.zhixing.smartlearning.ui.components.PageState
import com.zhixing.smartlearning.ui.components.PageStateContent
import im.zego.zegoexpress.ZegoExpressEngine
import im.zego.zegoexpress.callback.IZegoEventHandler
import im.zego.zegoexpress.callback.IZegoRoomLoginCallback
import im.zego.zegoexpress.constants.ZegoPlayerState
import im.zego.zegoexpress.constants.ZegoViewMode
import im.zego.zegoexpress.entity.ZegoCanvas
import im.zego.zegoexpress.entity.ZegoRoomConfig
import im.zego.zegoexpress.entity.ZegoUser
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * 学生端直播观看页（真实 ZEGO Express 拉流）：
 * 从直播后端获取房间与 Token04，ZEGO 登录房间后 startPlayingStream 播放教师画面；
 * 支持全屏、下拉刷新直播间状态与直播聊天区域。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveWatchScreen(
    liveId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var pageState by remember { mutableStateOf<PageState<LiveRoomDto>>(PageState.Loading) }
    var isRefreshing by remember { mutableStateOf(false) }
    var isFullscreen by rememberSaveable { mutableStateOf(false) }
    var playerLoading by remember { mutableStateOf(false) }
    var playerError by remember { mutableStateOf(false) }
    var playerErrorMessage by remember { mutableStateOf<String?>(null) }
    var retryKey by remember { mutableIntStateOf(0) }
    var input by rememberSaveable { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var messages by remember { mutableStateOf<List<LiveChatMessage>>(emptyList()) }
    var chatConnected by remember { mutableStateOf<Boolean?>(null) }
    var chatError by remember { mutableStateOf<String?>(null) }
    val currentUserId = AuthServiceLocator.sessionManager.currentSession()?.user?.id

    var playerView by remember { mutableStateOf<TextureView?>(null) }
    var zegoEngine by remember { mutableStateOf<ZegoExpressEngine?>(null) }
    var joinedReady by remember { mutableStateOf(false) }
    var playingView by remember { mutableStateOf<TextureView?>(null) }

    // 在线人数（按学生去重）
    var onlineCount by remember { mutableIntStateOf(0) }
    // 弹幕浮层队列
    var danmakuEntries by remember { mutableStateOf<List<DanmakuEntry>>(emptyList()) }
    var danmakuSeq by remember { mutableLongStateOf(0L) }
    // 连麦状态机
    var cohostPhase by remember { mutableStateOf(CohostPhase.NONE) }
    var cohostRequestId by remember { mutableStateOf<Long?>(null) }
    var cohostStreamId by remember { mutableStateOf<String?>(null) }
    var cohostError by remember { mutableStateOf<String?>(null) }
    var localPreviewView by remember { mutableStateOf<TextureView?>(null) }
    var publishing by remember { mutableStateOf(false) }
    var publishRetry by remember { mutableIntStateOf(0) }

    val room = (pageState as? PageState.Success)?.data

    fun mergeMessage(chat: LiveChatMessage) {
        messages = (messages.filterNot { it.id == chat.id } + chat)
            .sortedBy { it.id.toLongOrNull() ?: 0L }
    }

    fun pushDanmaku(author: String, content: String, isTeacher: Boolean) {
        if (content.isBlank()) return
        val entry = DanmakuEntry(
            id = System.nanoTime(),
            text = content,
            author = author,
            isTeacher = isTeacher,
            lane = (danmakuSeq++ % 3L).toInt()
        )
        danmakuEntries = (danmakuEntries + entry).takeLast(24)
    }

    fun hasMediaPermission(): Boolean = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.CAMERA
    ) == PackageManager.PERMISSION_GRANTED && ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.RECORD_AUDIO
    ) == PackageManager.PERMISSION_GRANTED

    val chatListener = remember {
        object : LiveChatSocket.Listener {
            override fun onOpen() {
                chatConnected = true
                chatError = null
            }

            override fun onMessage(message: LiveMessageDto) {
                mergeMessage(message.toChatMessage(currentUserId))
                pushDanmaku(message.author, message.content, message.isTeacher)
            }

            override fun onOnline(online: LiveOnlineDto) {
                onlineCount = online.online
            }

            override fun onCohost(event: LiveCohostDto) {
                // 只处理与自己相关的连麦事件
                if (event.userId != 0L && event.userId != (currentUserId ?: -1L)) return
                when (event.status) {
                    "pending" -> cohostPhase = CohostPhase.PENDING
                    "approved" -> {
                        cohostRequestId = event.requestId
                        cohostStreamId = event.streamId
                        cohostPhase = CohostPhase.CONNECTED
                        cohostError = null
                    }

                    "rejected" -> {
                        cohostPhase = CohostPhase.REJECTED
                        cohostError = "老师拒绝了你的连麦申请"
                    }

                    "ended" -> {
                        cohostPhase = CohostPhase.NONE
                        cohostRequestId = null
                        cohostStreamId = null
                    }
                }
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

    fun cleanupZego() {
        zegoEngine?.let { engine ->
            if (publishing) runCatching { engine.stopPublishingStream() }
            runCatching { engine.stopPreview() }
            room?.let { current ->
                runCatching { engine.stopPlayingStream(current.effectiveStreamId) }
            }
            runCatching { engine.logoutRoom() }
        }
        publishing = false
        zegoEngine = null
        joinedReady = false
        playingView = null
        ZegoHelper.destroyEngine()
    }

    // 连麦权限申请：授权成功后重新触发推流
    val mediaPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        val ok = granted[Manifest.permission.CAMERA] == true &&
            granted[Manifest.permission.RECORD_AUDIO] == true
        if (ok) {
            cohostError = null
            publishRetry++
        } else {
            cohostPhase = CohostPhase.NONE
            cohostError = "需要相机和麦克风权限才能连麦"
        }
    }

    fun applyCohost() {
        val current = room ?: return
        if (cohostPhase == CohostPhase.REQUESTING || cohostPhase == CohostPhase.PENDING) return
        cohostPhase = CohostPhase.REQUESTING
        cohostError = null
        scope.launch {
            LiveRepository.applyCohost(current.roomId)
                .onSuccess { result ->
                    cohostRequestId = result.requestId
                    cohostStreamId = result.streamId
                    cohostPhase = if (result.status == "approved") {
                        CohostPhase.CONNECTED
                    } else {
                        CohostPhase.PENDING
                    }
                }
                .onFailure {
                    cohostPhase = CohostPhase.NONE
                    cohostError = it.message
                }
        }
    }

    fun endCohost() {
        val current = room ?: return
        val requestId = cohostRequestId ?: return
        scope.launch {
            LiveRepository.endCohost(current.roomId, requestId)
                .onSuccess {
                    zegoEngine?.let { engine ->
                        runCatching { engine.stopPublishingStream() }
                        runCatching { engine.stopPreview() }
                    }
                    publishing = false
                    cohostPhase = CohostPhase.NONE
                    cohostRequestId = null
                    cohostStreamId = null
                }
                .onFailure { cohostError = it.message }
        }
    }

    val eventHandler = remember {
        object : IZegoEventHandler() {
            override fun onPlayerStateUpdate(
                streamID: String?,
                state: ZegoPlayerState?,
                errorCode: Int,
                extendedData: JSONObject?
            ) {
                ZegoHelper.runOnMain {
                    if (errorCode != 0) {
                        playerLoading = false
                        playerError = true
                        playerErrorMessage = "拉流失败（错误码 $errorCode）"
                    } else {
                        when (state) {
                            ZegoPlayerState.PLAY_REQUESTING -> playerLoading = true
                            ZegoPlayerState.PLAYING -> {
                                playerLoading = false
                                playerError = false
                                playerErrorMessage = null
                            }

                            else -> Unit
                        }
                    }
                }
            }
        }
    }

    suspend fun load(showLoading: Boolean = true) {
        if (showLoading) pageState = PageState.Loading
        try {
            val loaded = LiveRepository.getRoom(liveId).getOrThrow()
            pageState = PageState.Success(loaded)
            messages = LiveRepository.getLiveMessages(loaded.roomId)
                .getOrElse { emptyList() }
                .map { it.toChatMessage(currentUserId) }
            onlineCount = LiveRepository.getOnline(loaded.roomId).getOrNull()?.online ?: onlineCount
            LiveRepository.getCohostList(loaded.roomId).getOrNull()
                ?.firstOrNull { it.isPending || it.isApproved }
                ?.let { mine ->
                    cohostRequestId = mine.requestId
                    cohostStreamId = mine.streamId
                    cohostPhase = if (mine.isApproved) CohostPhase.CONNECTED else CohostPhase.PENDING
                }
        } catch (e: Exception) {
            pageState = PageState.Error(e.message)
        }
    }

    LaunchedEffect(liveId) { load() }

    // 进入直播间后恢复自己的连麦状态（重新进入页面 / 下拉刷新都会对齐一次）
    LaunchedEffect(room?.roomId, room?.status) {
        val current = room ?: return@LaunchedEffect
        val mine = LiveRepository.getCohostList(current.roomId).getOrNull()
            ?.firstOrNull { it.isPending || it.isApproved } ?: return@LaunchedEffect
        cohostRequestId = mine.requestId
        cohostStreamId = mine.streamId
        cohostPhase = if (mine.isApproved) CohostPhase.CONNECTED else CohostPhase.PENDING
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

    // 直播间为直播中时：获取 Token → ZEGO 登录房间
    LaunchedEffect(room?.roomId, room?.status, retryKey) {
        val current = room
        if (current == null || current.status != 1) {
            cleanupZego()
            playerLoading = false
            playerError = false
            playerErrorMessage = null
            return@LaunchedEffect
        }
        cleanupZego()
        playerError = false
        playerErrorMessage = null
        playerLoading = true
        try {
            val token = LiveRepository.getToken(current.roomId).getOrThrow()
            val engine = ZegoHelper.createEngine(context, token.appId, eventHandler)
            zegoEngine = engine
            val config = ZegoRoomConfig().apply {
                isUserStatusNotify = true
                this.token = token.token
            }
            engine.loginRoom(
                current.roomId,
                ZegoUser(token.userId, "学生"),
                config,
                IZegoRoomLoginCallback { errorCode, _ ->
                    ZegoHelper.runOnMain {
                        if (errorCode == 0) {
                            joinedReady = true
                        } else {
                            playerError = true
                            playerErrorMessage = "进入直播间失败（错误码 $errorCode）"
                            playerLoading = false
                            runCatching { ZegoHelper.destroyEngine() }
                            zegoEngine = null
                            joinedReady = false
                        }
                    }
                }
            )
        } catch (e: Exception) {
            playerError = true
            playerErrorMessage = e.message ?: "直播加载失败，请重试"
            playerLoading = false
            cleanupZego()
        }
    }

    // 登录房间完成后绑定播放渲染视图，或全屏切换后重新绑定新视图
    LaunchedEffect(joinedReady, playerView, room?.streamId) {
        val engine = zegoEngine
        val view = playerView
        val current = room
        if (joinedReady && engine != null && view != null && current != null && playingView !== view) {
            runCatching {
                engine.startPlayingStream(
                    current.effectiveStreamId,
                    ZegoCanvas(view).apply { viewMode = ZegoViewMode.ASPECT_FILL }
                )
            }
            playingView = view
        }
    }

    // 连麦已接通：使用带推流权限的 Token 重新进入房间，本地预览 + 推流，并恢复教师画面
    LaunchedEffect(cohostPhase, localPreviewView, zegoEngine, room?.roomId, publishRetry) {
        if (cohostPhase != CohostPhase.CONNECTED) return@LaunchedEffect
        val current = room ?: return@LaunchedEffect
        if (publishing) return@LaunchedEffect
        val engine = zegoEngine ?: return@LaunchedEffect
        val preview = localPreviewView ?: return@LaunchedEffect
        if (!hasMediaPermission()) {
            mediaPermissionLauncher.launch(
                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
            )
            return@LaunchedEffect
        }
        try {
            val token = LiveRepository.getToken(current.roomId).getOrThrow()
            if (!token.canPublish) {
                cohostError = "服务端未授予推流权限，请重新申请连麦"
                return@LaunchedEffect
            }
            val streamId = cohostStreamId ?: "${current.roomId}_cohost_${currentUserId ?: 0L}"
            // 单房间模式下重复 loginRoom 会报 1002001，必须先退出当前房间再以推流 Token 重进
            runCatching { engine.logoutRoom() }
            joinedReady = false
            playingView = null
            delay(400)
            engine.loginRoom(
                current.roomId,
                ZegoUser(token.userId, "学生"),
                ZegoRoomConfig().apply {
                    isUserStatusNotify = true
                    this.token = token.token
                },
                IZegoRoomLoginCallback { errorCode, _ ->
                    ZegoHelper.runOnMain {
                        if (errorCode == 0) {
                            runCatching { engine.useFrontCamera(true) }
                            runCatching { engine.muteMicrophone(false) }
                            runCatching {
                                engine.startPreview(
                                    ZegoCanvas(preview).apply { viewMode = ZegoViewMode.ASPECT_FILL }
                                )
                            }
                            // 重新登录会中断拉流，这里恢复教师画面
                            playerView?.let { teacherView ->
                                runCatching {
                                    engine.startPlayingStream(
                                        current.effectiveStreamId,
                                        ZegoCanvas(teacherView).apply { viewMode = ZegoViewMode.ASPECT_FILL }
                                    )
                                }
                                playingView = teacherView
                            }
                            // 等预览通道就绪再推流，避免立刻推流返回未就绪错误
                            scope.launch {
                                delay(800)
                                val result = runCatching { engine.startPublishingStream(streamId) }
                                publishing = result.isSuccess
                                joinedReady = true
                                cohostError = result.exceptionOrNull()?.message
                            }
                        } else {
                            cohostError = "连麦推流失败（错误码 $errorCode）"
                        }
                    }
                }
            )
        } catch (e: Exception) {
            cohostError = e.message ?: "连麦推流失败"
        }
    }

    DisposableEffect(Unit) {
        onDispose { cleanupZego() }
    }

    BackHandler(enabled = isFullscreen) { isFullscreen = false }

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

    fun sendMessage() {
        val content = input.trim()
        val current = room
        if (content.isEmpty() || sending || current == null) return
        sending = true
        scope.launch {
            try {
                LiveRepository.sendLiveMessage(current.roomId, content)
                    .onSuccess { saved ->
                        val chat = saved.toChatMessage(currentUserId)
                        mergeMessage(chat)
                        pushDanmaku(chat.author, chat.content, chat.isTeacher)
                        input = ""
                        chatError = null
                        listState.animateScrollToItem((listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0))
                    }
                    .onFailure { chatError = it.message }
            } finally {
                sending = false
            }
        }
    }

    if (isFullscreen && room != null && room.status == 1) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            ZegoPlayerCanvas(
                onViewReady = { playerView = it },
                modifier = Modifier.fillMaxSize()
            )
            if (playerLoading) {
                CircularProgressIndicator(
                    color = Color.White,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(40.dp)
                )
            }
            if (playerError) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = playerErrorMessage ?: "直播加载失败",
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(onClick = { retryKey++ }) {
                        Text(text = "重试", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            // 弹幕浮层（抖音式，从右向左飘）
            LiveDanmakuOverlay(
                entries = danmakuEntries,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .align(Alignment.TopStart)
                    .padding(top = 40.dp),
                onEntryFinished = { id -> danmakuEntries = danmakuEntries.filterNot { it.id == id } }
            )
            LiveOnlineBadge(
                online = onlineCount,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
            )
            IconButton(
                onClick = { isFullscreen = false },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.FullscreenExit,
                    contentDescription = "退出全屏",
                    tint = Color.White
                )
            }
        }
        return
    }

    Column(modifier = modifier.fillMaxSize()) {
        LiveWatchTopBar(room = room, onBack = onBack)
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
            ) { live ->
                Column(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentPadding = PaddingValues(bottom = 12.dp)
                    ) {
                        item {
                            LivePlayerSection(
                                live = live,
                                playerLoading = playerLoading,
                                playerError = playerError,
                                playerErrorMessage = playerErrorMessage,
                                onlineCount = onlineCount,
                                danmakuEntries = danmakuEntries,
                                cohostPhase = cohostPhase,
                                onViewReady = { playerView = it },
                                onLocalPreviewReady = { localPreviewView = it },
                                onDanmakuFinished = { id ->
                                    danmakuEntries = danmakuEntries.filterNot { it.id == id }
                                },
                                onRetry = { retryKey++ },
                                onToggleFullscreen = { isFullscreen = true }
                            )
                        }
                        item {
                            LiveCohostBar(
                                phase = cohostPhase,
                                error = cohostError,
                                live = live.status == 1,
                                onApply = { applyCohost() },
                                onEnd = { endCohost() }
                            )
                        }
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "直播聊天（${messages.size}）",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.weight(1f)
                                )
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = live.courseTitle ?: live.courseId,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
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
                                    if (chatError != null) {
                                        Text(
                                            text = chatError ?: "",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                        if (messages.isEmpty()) {
                            item {
                                Text(
                                    text = "暂无聊天消息，来说点什么吧",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp)
                                )
                            }
                        } else {
                            items(messages, key = { it.id }) { message ->
                                LiveChatRow(message = message)
                            }
                        }
                    }
                    LiveChatInputBar(
                        value = input,
                        onValueChange = { input = it },
                        enabled = live.status == 1,
                        disabledHint = when (live.status) {
                            0 -> "直播开始后可参与讨论"
                            2 -> "直播已结束，无法发送消息"
                            else -> "说点什么…"
                        },
                        sending = sending,
                        onSend = { sendMessage() }
                    )
                }
            }
        }
    }
}

@Composable
private fun ZegoPlayerCanvas(
    onViewReady: (TextureView) -> Unit,
    modifier: Modifier = Modifier
) {
    AndroidView(
        factory = { ctx ->
            TextureView(ctx).also { view ->
                onViewReady(view)
            }
        },
        update = { view -> onViewReady(view) },
        modifier = modifier
    )
}

@Composable
private fun LiveWatchTopBar(room: LiveRoomDto?, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "返回",
                tint = MaterialTheme.colorScheme.onBackground
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = room?.title ?: "直播观看",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (room != null) {
                Text(
                    text = "开播时间：${room.startTime ?: "待开播"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (room != null) {
            LiveStatusBadge(status = room.status)
        }
    }
}

@Composable
private fun LiveStatusBadge(status: Int) {
    val text = when (status) {
        0 -> "未开播"
        1 -> "直播中"
        2 -> "已结束"
        else -> "未知"
    }
    val background = when (status) {
        1 -> MaterialTheme.colorScheme.errorContainer
        0 -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val contentColor = when (status) {
        1 -> MaterialTheme.colorScheme.error
        0 -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = contentColor,
        modifier = Modifier
            .padding(start = 8.dp)
            .clip(RoundedCornerShape(50))
            .background(background)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

@Composable
private fun LivePlayerSection(
    live: LiveRoomDto,
    playerLoading: Boolean,
    playerError: Boolean,
    playerErrorMessage: String?,
    onlineCount: Int,
    danmakuEntries: List<DanmakuEntry>,
    cohostPhase: CohostPhase,
    onViewReady: (TextureView) -> Unit,
    onLocalPreviewReady: (TextureView) -> Unit,
    onDanmakuFinished: (Long) -> Unit,
    onRetry: () -> Unit,
    onToggleFullscreen: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        if (live.status == 0) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Outlined.LiveTv,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(40.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "直播尚未开始",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "可下拉刷新直播间状态",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.75f)
                )
            }
        } else if (live.status == 2) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Outlined.LiveTv,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(40.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "直播已结束",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
            }
        } else {
            ZegoPlayerCanvas(
                onViewReady = onViewReady,
                modifier = Modifier.fillMaxSize()
            )
            if (playerLoading) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "正在连接直播间…",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White
                    )
                }
            }
            if (playerError) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = playerErrorMessage ?: "直播加载失败，请检查网络后重试",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(onClick = onRetry) {
                        Text(text = "重试", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            IconButton(
                onClick = onToggleFullscreen,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Fullscreen,
                    contentDescription = "全屏",
                    tint = Color.White
                )
            }
            LiveDanmakuOverlay(
                entries = danmakuEntries,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .align(Alignment.TopStart)
                    .padding(top = 34.dp),
                onEntryFinished = onDanmakuFinished
            )
            LiveOnlineBadge(
                online = onlineCount,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
            )
            if (cohostPhase == CohostPhase.CONNECTED) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                        .width(88.dp)
                        .aspectRatio(3f / 4f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.Black)
                ) {
                    AndroidView(
                        factory = { ctx ->
                            TextureView(ctx).also { view -> onLocalPreviewReady(view) }
                        },
                        update = { view -> onLocalPreviewReady(view) },
                        modifier = Modifier.fillMaxSize()
                    )
                    Text(
                        text = "我·连麦中",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.45f))
                            .padding(vertical = 2.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }
    }
}

/** 在线人数徽标（红点 + 人数）。 */
@Composable
private fun LiveOnlineBadge(online: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.5f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.People,
            contentDescription = null,
            tint = Color(0xFFFF6B6B),
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = "在线 $online 人",
            style = MaterialTheme.typography.labelMedium,
            color = Color.White
        )
    }
}

/** 学生端连麦控制条：申请 / 等待 / 已接通 / 被拒绝。 */
@Composable
private fun LiveCohostBar(
    phase: CohostPhase,
    error: String?,
    live: Boolean,
    onApply: () -> Unit,
    onEnd: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.Mic,
            contentDescription = null,
            tint = when (phase) {
                CohostPhase.CONNECTED -> MaterialTheme.colorScheme.error
                CohostPhase.PENDING -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = when (phase) {
                    CohostPhase.NONE -> "想发言？可申请连麦"
                    CohostPhase.REQUESTING -> "正在提交连麦申请…"
                    CohostPhase.PENDING -> "已申请连麦，等待老师同意"
                    CohostPhase.CONNECTED -> "连麦中，你的画面已推送到直播间"
                    CohostPhase.REJECTED -> "老师暂未同意本次连麦"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (error != null) {
                Text(
                    text = error,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        when (phase) {
            CohostPhase.CONNECTED -> {
                OutlinedButton(onClick = onEnd, shape = RoundedCornerShape(50)) {
                    Text(text = "结束连麦")
                }
            }

            CohostPhase.PENDING, CohostPhase.REQUESTING -> {
                AssistChip(
                    onClick = {},
                    enabled = false,
                    label = { Text(text = "等待中") },
                    colors = AssistChipDefaults.assistChipColors(
                        disabledLabelColor = MaterialTheme.colorScheme.primary
                    )
                )
            }

            else -> {
                AssistChip(
                    onClick = onApply,
                    enabled = live,
                    label = { Text(text = if (live) "申请连麦" else "直播中可用") }
                )
            }
        }
    }
}

/** 学生连麦状态机。 */
internal enum class CohostPhase { NONE, REQUESTING, PENDING, CONNECTED, REJECTED }

@Composable
private fun LiveChatRow(message: LiveChatMessage) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = if (message.isMine) Arrangement.End else Arrangement.Start
    ) {
        Column(horizontalAlignment = if (message.isMine) Alignment.End else Alignment.Start) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!message.isMine) {
                    Text(
                        text = message.author + if (message.isTeacher) "（老师）" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (message.isTeacher) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = message.time,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (message.isMine) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surface
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (message.isMine) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onBackground
                )
            }
        }
    }
}

@Composable
private fun LiveChatInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    enabled: Boolean,
    disabledHint: String,
    sending: Boolean,
    onSend: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            placeholder = { Text(text = if (enabled) "说点什么…" else disabledHint) },
            enabled = enabled,
            maxLines = 3,
            shape = RoundedCornerShape(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Button(
            onClick = onSend,
            enabled = enabled && value.isNotBlank() && !sending,
            shape = RoundedCornerShape(50)
        ) {
            if (sending) {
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

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
