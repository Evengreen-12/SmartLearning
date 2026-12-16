package com.zhixing.smartlearning.ui.student.course

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.zhixing.smartlearning.R
import kotlin.math.roundToInt

/**
 * 悬浮可拖动的 AI 课程助教按钮：默认停靠屏幕右侧，可沿右侧上下拖动，点击进入 AI 助教。
 */
@Composable
fun FloatingAiAssistantButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    initialFraction: Float = 0.55f,
    draggable: Boolean = true
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val maxYPx = remember(maxHeight) {
            with(density) {
                (maxHeight - 24.dp - BUTTON_HEIGHT).toPx().coerceAtLeast(0f)
            }
        }
        var offsetY by rememberSaveable { mutableFloatStateOf(-1f) }
        val resolvedY = if (offsetY < 0f) {
            maxYPx * initialFraction
        } else {
            offsetY.coerceIn(0f, maxYPx)
        }

        Box(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            Surface(
                onClick = onClick,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset { IntOffset(0, resolvedY.roundToInt()) }
                    .then(
                        if (draggable) {
                            Modifier.pointerInput(maxYPx) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    val start = if (offsetY < 0f) resolvedY else offsetY
                                    offsetY = (start + dragAmount.y).coerceIn(0f, maxYPx)
                                }
                            }
                        } else {
                            Modifier
                        }
                    ),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.primary,
                shadowElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SmartToy,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.ai_floating_label),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

private val BUTTON_HEIGHT = 44.dp
