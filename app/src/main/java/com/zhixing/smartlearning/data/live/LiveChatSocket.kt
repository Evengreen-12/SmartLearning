package com.zhixing.smartlearning.data.live

import android.net.Uri
import android.os.Handler
import android.os.Looper
import com.google.gson.Gson
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

/**
 * 直播弹幕 WebSocket 客户端：
 * 连接后端 /ws/live/{roomId}，断线后自动重连；鉴权通过 OkHttp 拦截器附带 Authorization 头。
 */
class LiveChatSocket(
    private val url: String,
    private val client: OkHttpClient,
    private val gson: Gson,
    private val listener: Listener
) {
    interface Listener {
        fun onOpen()
        fun onMessage(message: LiveMessageDto)
        fun onClosed()
        fun onFailure(message: String)

        /** 在线人数事件（type=ONLINE）。 */
        fun onOnline(online: LiveOnlineDto) {}

        /** 连麦状态事件（type=COHOST）。 */
        fun onCohost(event: LiveCohostDto) {}
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var webSocket: WebSocket? = null

    @Volatile
    private var closedByUser = false
    private var retryScheduled = false

    fun connect() {
        closedByUser = false
        open()
    }

    private fun open() {
        if (closedByUser) return
        val request = Request.Builder().url(url).build()
        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                mainHandler.post { listener.onOpen() }
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                dispatch(text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                mainHandler.post { listener.onClosed() }
                scheduleReconnect()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                mainHandler.post { listener.onFailure(t.message ?: "聊天连接失败") }
                scheduleReconnect()
            }
        })
    }

    /** 按 type 字段分发：ONLINE 在线人数、COHOST 连麦状态、其余按聊天消息处理。 */
    private fun dispatch(text: String) {
        val envelope = runCatching { gson.fromJson(text, LiveMessageDto::class.java) }.getOrNull() ?: return
        when (envelope.type) {
            "ONLINE" -> {
                val online = runCatching { gson.fromJson(text, LiveOnlineDto::class.java) }.getOrNull()
                    ?: LiveOnlineDto(online = envelope.id.toInt())
                mainHandler.post { listener.onOnline(online) }
            }

            "COHOST" -> {
                val cohost = runCatching { gson.fromJson(text, LiveCohostDto::class.java) }.getOrNull() ?: return
                mainHandler.post { listener.onCohost(cohost) }
            }

            else -> mainHandler.post { listener.onMessage(envelope) }
        }
    }

    private fun scheduleReconnect() {
        if (closedByUser || retryScheduled) return
        retryScheduled = true
        mainHandler.postDelayed({
            retryScheduled = false
            open()
        }, RECONNECT_DELAY_MS)
    }

    fun close() {
        closedByUser = true
        mainHandler.removeCallbacksAndMessages(null)
        retryScheduled = false
        runCatching { webSocket?.close(1000, "leave") }
        webSocket = null
    }

    companion object {
        private const val RECONNECT_DELAY_MS = 2000L

        fun buildUrl(baseUrl: String, roomId: String): String {
            val wsBase = baseUrl.trim().trimEnd('/')
                .replaceFirst("http://", "ws://")
                .replaceFirst("https://", "wss://")
            return "$wsBase/ws/live/${Uri.encode(roomId)}"
        }
    }
}
