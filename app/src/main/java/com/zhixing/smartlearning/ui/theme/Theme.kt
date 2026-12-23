package com.zhixing.smartlearning.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// 设计为纯白背景的浅色主题，暂不跟随系统深色模式
private val LightColors = lightColorScheme(
    primary = BluePrimary,
    onPrimary = Color.White,
    primaryContainer = BlueContainer,
    onPrimaryContainer = BluePrimaryDark,
    secondary = BluePrimaryDark,
    onSecondary = Color.White,
    secondaryContainer = BlueContainer,
    onSecondaryContainer = BluePrimaryDark,
    background = PageBackground,
    onBackground = TextPrimary,
    surface = Color.White,
    onSurface = TextPrimary,
    surfaceVariant = BlueContainer,
    onSurfaceVariant = TextSecondary,
    outline = BlueOutline,
    outlineVariant = BlueOutline,
    error = ErrorRed,
    onError = Color.White
)

/**
 * 应用统一主题。所有页面与公共组件都从 MaterialTheme 取颜色 / 字体 / 圆角，
 * 后续换肤只需修改本文件。
 */
@Composable
fun ZhxTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = ZhxTypography,
        shapes = ZhxShapes,
        content = content
    )
}

