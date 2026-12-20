package com.zhixing.smartlearning.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.FileProvider
import com.zhixing.smartlearning.data.repository.ResourceRepository
import kotlinx.coroutines.CancellationException
import java.util.Locale

/** 下载课程资料并用系统关联应用打开（PDF / Office / 图片等）。 */
suspend fun tryOpenMaterial(
    context: Context,
    resourceId: String,
    name: String,
    fileType: String,
    onError: (String) -> Unit
) {
    try {
        val file = ResourceRepository.download(context, resourceId, name)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, mimeTypeOf(fileType, name))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    } catch (e: CancellationException) {
        throw e
    } catch (e: ActivityNotFoundException) {
        onError("未找到可打开该文件的应用，请安装 PDF / Office 查看器")
    } catch (e: Exception) {
        Log.e("MaterialOpener", "打开资料失败 resourceId=$resourceId", e)
        onError(e.message ?: "打开文件失败（${e.javaClass.simpleName}）")
    }
}

private fun mimeTypeOf(fileType: String, fileName: String): String {
    val type = fileType.ifBlank { fileName.substringAfterLast('.', "") }.uppercase(Locale.ROOT)
    return when (type) {
        "PDF" -> "application/pdf"
        "DOC" -> "application/msword"
        "DOCX" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "PPT" -> "application/vnd.ms-powerpoint"
        "PPTX" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
        "MP4" -> "video/mp4"
        "ZIP" -> "application/zip"
        "TXT" -> "text/plain"
        "PNG" -> "image/png"
        "JPG", "JPEG" -> "image/jpeg"
        else -> "*/*"
    }
}
