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
                val dto = runCatching { gson.fromJson(text, LiveMessageDto::class.java) }.getOrNull()
                if (dto != null) {
                    mainHandler.post { listener.onMessage(dto) }
                }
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
