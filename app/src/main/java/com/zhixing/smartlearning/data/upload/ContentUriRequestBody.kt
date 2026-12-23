package com.zhixing.smartlearning.data.upload

import android.content.Context
import android.net.Uri
import okhttp3.MediaType
import okhttp3.RequestBody
import okio.BufferedSink
import java.io.IOException

/** 用户主动取消上传时抛出（与网络失败区分，便于 UI 不做"重试"提示）。 */
class UploadCancelledException : IOException("已取消上传")

/**
 * 直接从 content:// URI 流式写入 OkHttp 请求体的 RequestBody。
 *
 * 特点：
 *  - 64KB 缓冲分块读写，绝不把整个视频读进内存；
 *  - 每写完一块回调已发送字节数，用于界面展示真实进度；
 *  - 每块前检查取消标志，取消后立即中断连接。
 */
class ContentUriRequestBody(
    private val context: Context,
    private val uri: Uri,
    private val mediaType: MediaType?,
    private val declaredLength: Long,
    private val onProgress: (sentBytes: Long, totalBytes: Long) -> Unit = { _, _ -> },
    private val isCancelled: () -> Boolean = { false }
) : RequestBody() {

    override fun contentType(): MediaType? = mediaType

    override fun contentLength(): Long = if (declaredLength > 0) declaredLength else -1L

    override fun writeTo(sink: BufferedSink) {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IOException("无法读取所选文件，请重新选择")
        input.use { stream ->
            val total = if (declaredLength > 0) declaredLength else -1L
            val buffer = ByteArray(BUFFER_SIZE)
            var sent = 0L
            while (true) {
                if (isCancelled()) throw UploadCancelledException()
                val read = stream.read(buffer)
                if (read == -1) break
                sink.write(buffer, 0, read)
                sent += read
                onProgress(sent, if (total > 0) total else sent)
            }
            if (total > 0 && sent != total) {
                // 源文件在读取期间被修改（大小不一致），交给服务端校验，不在此静默修补
                onProgress(sent, total)
            }
        }
    }

    private companion object {
        const val BUFFER_SIZE = 64 * 1024
    }
}
