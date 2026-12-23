package com.zhixing.smartlearning.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

/** 单条弹幕。[lane] 决定所在轨道（从 0 开始）。 */
data class DanmakuEntry(
    val id: Long,
    val text: String,
    val author: String = "",
    val isTeacher: Boolean = false,
    val lane: Int = 0
)

/**
 * 抖音式弹幕浮层：条目从右向左匀速飘过，飘完通过 [onEntryFinished] 通知调用方移除。
 * 教师发送的弹幕以金色显示，其余为白色。
 */
@Composable
fun LiveDanmakuOverlay(
    entries: List<DanmakuEntry>,
    modifier: Modifier = Modifier,
    laneCount: Int = 3,
    durationMillis: Int = 9000,
    onEntryFinished: (Long) -> Unit
) {
    BoxWithConstraints(modifier = modifier) {
        val density = LocalDensity.current
        val containerWidthPx = with(density) { maxWidth.toPx() }
        val laneHeightPx = with(density) { 30.dp.toPx() }
        val topPaddingPx = with(density) { 8.dp.toPx() }

        entries.forEach { entry ->
            key(entry.id) {
                var itemWidthPx by remember { mutableFloatStateOf(0f) }
                val progress = remember { Animatable(0f) }
                LaunchedEffect(entry.id) {
                    progress.snapTo(0f)
                    progress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = durationMillis, easing = LinearEasing)
                    )
                    onEntryFinished(entry.id)
                }
                val startX = containerWidthPx
                val endX = -itemWidthPx - with(density) { 16.dp.toPx() }
                val currentX = startX + (endX - startX) * progress.value
                val laneY = topPaddingPx + (entry.lane.coerceAtLeast(0) % laneCount) * laneHeightPx

                Text(
                    text = if (entry.author.isBlank()) entry.text else "${entry.author}：${entry.text}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = if (entry.isTeacher) Color(0xFFFFD54F) else Color.White,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier
                        .offset { IntOffset(currentX.toInt(), laneY.toInt()) }
                        .onSizeChanged { itemWidthPx = it.width.toFloat() }
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.32f))
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
        }
    }
}
