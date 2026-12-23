package com.zhixing.smartlearning.ui.theme

import androidx.compose.ui.unit.dp

/**
 * 全局间距与圆角规范：所有页面统一从这里取值，避免各页面各写一套魔法数字。
 */
object ZhxSpace {
    val xxs = 2.dp
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val xxxl = 32.dp
}

object ZhxRadius {
    val xs = 8.dp
    val sm = 10.dp
    val md = 14.dp
    val lg = 18.dp
    val xl = 22.dp
    val pill = 999.dp
}

/** 页面左右安全边距，双端保持一致。 */
val ZhxPagePadding = 18.dp
