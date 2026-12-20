package com.zhixing.smartlearning.data.repository

import android.content.Context
import com.zhixing.smartlearning.data.remote.StudentServiceLocator
import com.zhixing.smartlearning.data.remote.apiCall
import com.zhixing.smartlearning.data.remote.toRemoteId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.Locale

/** 课程资料下载：带登录态请求下载接口并缓存到应用私有目录，供外部应用打开。 */
object ResourceRepository {

    private val downloadMutex = Mutex()

    suspend fun download(context: Context, resourceId: String, fileName: String): File {
        val dir = File(context.cacheDir, "materials").apply { mkdirs() }
        val safeName = fileName.replace(Regex("""[\\/:*?"<>|]"""), "_")
            .ifBlank { "resource_$resourceId" }
        val target = File(dir, "${resourceId}_$safeName")
        val partFile = File(dir, "${resourceId}_$safeName.part")

        // 同一资料的多次点击/并发下载串行化，避免互相截断缓存文件；
        // 流式读取必须在 IO 线程，否则 Android 会抛 NetworkOnMainThreadException
        return withContext(Dispatchers.IO) {
            downloadMutex.withLock {
                val body = apiCall { StudentServiceLocator.api.downloadResource(resourceId.toRemoteId()) }
                body.use { response ->
                    val expected = response.contentLength()
                    response.byteStream().use { input ->
                        partFile.outputStream().use { output -> input.copyTo(output) }
                    }
                    val actual = partFile.length()
                    if (expected >= 0 && actual != expected) {
                        partFile.delete()
                        throw IOException(
                            "文件下载不完整（$actual/$expected 字节），请重试"
                        )
                    }
                }
                if (target.exists()) target.delete()
                if (!partFile.renameTo(target)) {
                    partFile.copyTo(target, overwrite = true)
                    partFile.delete()
                }
                target
            }
        }
    }

    /** 资源标识是否可下载（真实后端资源为数字 ID）。 */
    fun isDownloadable(resourceId: String): Boolean =
        resourceId.toLongOrNull() != null && resourceId.toLong() > 0
}
