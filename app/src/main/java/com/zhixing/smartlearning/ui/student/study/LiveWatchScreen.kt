package com.zhixing.smartlearning.ui.student.study

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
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
import im.zego.zegoexpress.ZegoExpressEngine
import im.zego.zegoexpress.callback.IZegoEventHandler
import im.zego.zegoexpress.callback.IZegoRoomLoginCallback
import im.zego.zegoexpress.constants.ZegoPlayerState
import im.zego.zegoexpress.constants.ZegoViewMode
import im.zego.zegoexpress.entity.ZegoCanvas
import im.zego.zegoexpress.entity.ZegoRoomConfig
import im.zego.zegoexpress.entity.ZegoUser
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

    fun cleanupZego() {
        zegoEngine?.let { engine ->
            room?.let { current ->
                runCatching { engine.stopPlayingStream(current.effectiveStreamId) }
            }
            runCatching { engine.logoutRoom() }
        }
        zegoEngine = null
        joinedReady = false
        playingView = null
        ZegoHelper.destroyEngine()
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
        } catch (e: Exception) {
            pageState = PageState.Error(e.message)
        }
    }

    LaunchedEffect(liveId) { load() }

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
                        mergeMessage(saved.toChatMessage(currentUserId))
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
                                onViewReady = { playerView = it },
                                onRetry = { retryKey++ },
                                onToggleFullscreen = { isFullscreen = true }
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
    onViewReady: (TextureView) -> Unit,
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
        }
    }
}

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
