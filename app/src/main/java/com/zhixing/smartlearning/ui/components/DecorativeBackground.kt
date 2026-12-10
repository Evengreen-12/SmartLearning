package com.zhixing.smartlearning.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp

/**
 * 页面背景容器：白色底 + 柔和蓝色装饰色块。
 * 所有注册相关页面统一使用，保证视觉一致。
 */
@Composable
fun ZhxDecorativeBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val blobColor = MaterialTheme.colorScheme.primaryContainer
    val accentColor = MaterialTheme.colorScheme.secondaryContainer

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .drawBehind {
                // 右上角大色块（部分移出屏幕，形成柔和边角）
                drawCircle(
                    color = blobColor.copy(alpha = 0.55f),
                    radius = 160.dp.toPx(),
                    center = Offset(
                        x = size.width + 40.dp.toPx(),
                        y = -30.dp.toPx()
                    )
                )
                // 左下角大色块
                drawCircle(
                    color = blobColor.copy(alpha = 0.40f),
                    radius = 120.dp.toPx(),
                    center = Offset(
                        x = -30.dp.toPx(),
                        y = size.height - 60.dp.toPx()
                    )
                )
                // 左上角小圆点，增加层次感
                drawCircle(
                    color = accentColor.copy(alpha = 0.50f),
                    radius = 32.dp.toPx(),
                    center = Offset(
                        x = 36.dp.toPx(),
                        y = 96.dp.toPx()
                    )
                )
            },
        content = content
    )
}
