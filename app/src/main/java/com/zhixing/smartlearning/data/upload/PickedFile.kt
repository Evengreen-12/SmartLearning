package com.zhixing.smartlearning.data.upload

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import java.util.Locale

/**
 * 从系统文件选择器（Storage Access Framework）返回的 content:// URI 解析出的文件信息。
 *
 * 说明：这里只读取元数据（名称/大小/MIME），不把文件读进内存；
 * 真正的字节流由 [ContentUriRequestBody] 在 OkHttp 写请求体时流式读取。
 */
data class PickedFile(
    val uri: Uri,
    val name: String,
    val sizeBytes: Long,
    val mimeType: String
) {
    /** 扩展名（大写，无点）；无法判断时为空串。 */
    val extension: String
        get() = name.substringAfterLast('.', "").uppercase(Locale.ROOT)

    val sizeText: String
        get() = when {
            sizeBytes <= 0 -> "大小未知"
            sizeBytes >= 1024L * 1024 * 1024 -> String.format(Locale.US, "%.2f GB", sizeBytes / 1024.0 / 1024 / 1024)
            sizeBytes >= 1024L * 1024 -> String.format(Locale.US, "%.1f MB", sizeBytes / 1024.0 / 1024)
            sizeBytes >= 1024L -> String.format(Locale.US, "%.0f KB", sizeBytes / 1024.0)
            else -> "$sizeBytes B"
        }
}

object FileMetaResolver {

    /** 读取显示名、大小与 MIME；失败时退化为占位信息，绝不返回空名称。 */
    fun resolve(context: Context, uri: Uri): PickedFile {
        val resolver = context.contentResolver
        var name = uri.lastPathSegment?.substringAfterLast('/').orEmpty()
        var size = -1L
        runCatching {
            resolver.query(uri, null, null, null, null)?.use { cursor: Cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex >= 0 && !cursor.isNull(nameIndex)) {
                        cursor.getString(nameIndex)?.let { if (it.isNotBlank()) name = it }
                    }
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                        size = cursor.getLong(sizeIndex)
                    }
                }
            }
        }
        if (name.isBlank()) name = "未命名文件"
        val mime = runCatching { resolver.getType(uri) }.getOrNull().orEmpty()
        return PickedFile(uri, name, size, mime)
    }

    /**
     * 读取视频真实时长（秒）。通过 ContentResolver 交给 MediaMetadataRetriever，
     * 不复制文件、不整段读取；失败返回 null，由后端探测兜底。
     */
    fun videoDurationSeconds(context: Context, uri: Uri): Int? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val millis = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: return null
            if (millis <= 0) null else (millis / 1000).toInt()
        } catch (e: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    /** 内容可否读取（部分文件提供方需要临时授权）。 */
    fun canRead(context: Context, uri: Uri): Boolean = runCatching {
        context.contentResolver.openInputStream(uri)?.use { true } ?: false
    }.getOrDefault(false)

    fun sizeOf(contentResolver: ContentResolver, uri: Uri): Long = runCatching {
        contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
    }.getOrDefault(-1L)
}
