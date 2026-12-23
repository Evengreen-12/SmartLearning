package com.zhixing.smartlearning.ui.components

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.zhixing.smartlearning.data.repository.ResourceRepository
import kotlinx.coroutines.CancellationException
import java.io.File
import java.util.Locale

/**
 * 学习资料内置查看器。
 *
 * 预览策略（如实区分，不假装支持）：
 *  - PDF：应用内 PdfRenderer 渲染，支持翻页与缩放；
 *  - 图片：应用内显示，支持双指缩放；
 *  - TXT：应用内阅读；
 *  - Office（DOC/DOCX/PPT/PPTX/XLS/XLSX）等：应用内无法原生渲染，下载后交给系统关联应用打开，
 *    未安装兼容应用时给出明确提示，不显示"暂不支持"了事。
 */
@Composable
fun MaterialViewerDialog(
    resourceId: String,
    name: String,
    fileType: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var progress by remember { mutableFloatStateOf(0f) }
    var received by remember { mutableStateOf(0L) }
    var total by remember { mutableStateOf(-1L) }
    var file by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableStateOf(0) }

    LaunchedEffect(resourceId, reloadKey) {
        error = null
        file = null
        progress = 0f
        try {
            file = ResourceRepository.download(
                context = context,
                resourceId = resourceId,
                fileName = name,
                onProgress = { r, t ->
                    received = r
                    total = t
                    progress = if (t > 0) (r.toFloat() / t).coerceIn(0f, 1f) else 0f
                }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message ?: "下载失败，请重试"
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            text = "${fileType.uppercase(Locale.ROOT)} · 应用内预览",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = onDismiss) { Text(text = "关闭") }
                }
                when {
                    error != null -> Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(text = error.orEmpty(), color = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(onClick = { reloadKey++ }) { Text(text = "重试下载") }
                    }

                    file == null -> Column(
                        modifier = Modifier.fillMaxSize().padding(28.dp),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = if (total > 0) {
                                "正在下载 ${formatBytes(received)} / ${formatBytes(total)}"
                            } else {
                                "正在下载 ${formatBytes(received)}"
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    else -> MaterialContent(
                        file = file!!,
                        name = name,
                        fileType = fileType
                    )
                }
            }
        }
    }
}

@Composable
private fun MaterialContent(file: File, name: String, fileType: String) {
    val type = fileType.ifBlank { name.substringAfterLast('.', "") }.uppercase(Locale.ROOT)
    when (type) {
        "PNG", "JPG", "JPEG", "WEBP", "GIF", "BMP" -> ZoomableImage(file)
        "TXT", "MD", "CSV", "LOG", "JSON", "XML" -> TextReader(file)
        "PDF" -> PdfReader(file)
        else -> ExternalOpenPanel(file, name, type)
    }
}

/** 应用内无法渲染的格式：明确说明 + 真实的外部打开/分享入口。 */
@Composable
private fun ExternalOpenPanel(file: File, name: String, type: String) {
    val context = LocalContext.current
    var message by remember { mutableStateOf<String?>(null) }
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "$type 文档需要由 Office 类应用渲染",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "文件已下载到本机（${formatBytes(file.length())}）。点击下方按钮用系统应用打开；" +
                "若手机未安装 WPS / Office 等兼容应用，请先安装，或使用分享发送到其他设备查看。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, mimeTypeOf(type, name))
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(intent)
            } catch (e: Exception) {
                message = "未找到可打开 $type 文件的应用，请安装 WPS / Office 后重试"
            }
        }) { Text(text = "用其他应用打开") }
        Spacer(modifier = Modifier.height(10.dp))
        TextButton(onClick = {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val send = Intent(Intent.ACTION_SEND)
                .setType(mimeTypeOf(type, name))
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            try {
                context.startActivity(Intent.createChooser(send, "分享文件"))
            } catch (e: Exception) {
                message = "没有可用于分享的应用"
            }
        }) { Text(text = "分享文件") }
        message?.let {
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun TextReader(file: File) {
    var text by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(file.absolutePath) {
        runCatching {
            if (file.length() > 512 * 1024) {
                file.inputStream().use { input ->
                    val buffer = ByteArray(512 * 1024)
                    val read = input.read(buffer)
                    String(buffer, 0, read, Charsets.UTF_8) + "\n\n（文件较大，仅显示前 512KB）"
                }
            } else {
                file.readText()
            }
        }.onSuccess { text = it }.onFailure { error = it.message }
    }
    when {
        error != null -> Text(text = "文本读取失败：${error}", modifier = Modifier.padding(24.dp))
        text == null -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(text = "读取中…")
        }
        else -> Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text(
                text = text.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
    }
}

@Composable
private fun ZoomableImage(file: File) {
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var scale by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(file.absolutePath) {
        runCatching { decodeSampled(file, 2048) }
            .onSuccess { bitmap = it }
            .onFailure { error = it.message }
    }
    if (error != null) {
        Text(text = "图片解码失败：$error", modifier = Modifier.padding(24.dp))
        return
    }
    val image = bitmap ?: run {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("加载中…") }
        return
    }
    val transformState = rememberTransformableState { zoomChange, _, _ ->
        scale = (scale * zoomChange).coerceIn(1f, 5f)
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(androidx.compose.ui.graphics.Color.Black)
            .transformable(transformState),
        contentAlignment = Alignment.Center
    ) {
        Image(
            bitmap = image.asImageBitmap(),
            contentDescription = file.name,
            modifier = Modifier.graphicsLayer(scaleX = scale, scaleY = scale),
            contentScale = ContentScale.Fit
        )
        Text(
            text = "双指缩放 · ${(scale * 100).toInt()}%",
            color = androidx.compose.ui.graphics.Color.White,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp)
        )
    }
}

@Composable
private fun PdfReader(file: File) {
    var pageCount by remember { mutableStateOf(0) }
    var pageIndex by remember { mutableStateOf(0) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var scale by remember { mutableFloatStateOf(1f) }
    var renderer by remember { mutableStateOf<PdfRenderer?>(null) }
    var descriptor by remember { mutableStateOf<ParcelFileDescriptor?>(null) }

    DisposableEffect(file.absolutePath) {
        runCatching {
            val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            descriptor = pfd
            val r = PdfRenderer(pfd)
            renderer = r
            pageCount = r.pageCount
        }.onFailure { error = it.message }
        onDispose {
            runCatching { renderer?.close() }
            runCatching { descriptor?.close() }
        }
    }

    LaunchedEffect(pageIndex, pageCount) {
        val r = renderer ?: return@LaunchedEffect
        if (pageCount <= 0) return@LaunchedEffect
        runCatching {
            r.openPage(pageIndex).use { page ->
                val width = (page.width * 1.5f).toInt().coerceAtLeast(600)
                val height = (page.height * 1.5f).toInt().coerceAtLeast(800)
                val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(AndroidColor.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bitmap?.recycle()
                bitmap = bmp
            }
        }.onFailure { error = it.message }
    }

    if (error != null) {
        Text(text = "PDF 渲染失败：$error", modifier = Modifier.padding(24.dp))
        return
    }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (pageCount > 0) "第 ${pageIndex + 1} / $pageCount 页" else "加载中…",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { scale = (scale - 0.25f).coerceAtLeast(1f) }) { Text("缩小") }
            TextButton(onClick = { scale = (scale + 0.25f).coerceAtMost(4f) }) { Text("放大") }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(androidx.compose.ui.graphics.Color(0xFF303030)),
            contentAlignment = Alignment.Center
        ) {
            val bmp = bitmap
            if (bmp == null) {
                Text(text = "渲染中…", color = androidx.compose.ui.graphics.Color.White)
            } else {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "PDF 第 ${pageIndex + 1} 页",
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer(scaleX = scale, scaleY = scale),
                    contentScale = ContentScale.Fit
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(
                enabled = pageIndex > 0,
                onClick = { pageIndex-- }
            ) { Text(text = "上一页") }
            TextButton(
                enabled = pageIndex < pageCount - 1,
                onClick = { pageIndex++ }
            ) { Text(text = "下一页") }
        }
    }
}

private fun decodeSampled(file: File, maxSize: Int): Bitmap {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    var sample = 1
    while (bounds.outWidth / sample > maxSize || bounds.outHeight / sample > maxSize) {
        sample *= 2
    }
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeFile(file.absolutePath, options)
        ?: throw IllegalStateException("无法解码图片")
}

private fun formatBytes(bytes: Long): String = when {
    bytes <= 0 -> "0 B"
    bytes >= 1024L * 1024 -> String.format(Locale.US, "%.1f MB", bytes / 1024.0 / 1024)
    bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

private fun mimeTypeOf(fileType: String, fileName: String): String {
    val type = fileType.ifBlank { fileName.substringAfterLast('.', "") }.uppercase(Locale.ROOT)
    return when (type) {
        "PDF" -> "application/pdf"
        "DOC" -> "application/msword"
        "DOCX" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "PPT" -> "application/vnd.ms-powerpoint"
        "PPTX" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
        "XLS" -> "application/vnd.ms-excel"
        "XLSX" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        "TXT" -> "text/plain"
        "PNG" -> "image/png"
        "JPG", "JPEG" -> "image/jpeg"
        "MP4" -> "video/mp4"
        else -> "*/*"
    }
}
