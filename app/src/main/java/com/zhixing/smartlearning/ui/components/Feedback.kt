package com.zhixing.smartlearning.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/**
 * 表单级错误提示条（如「用户名或密码错误」「请求失败」）。
 * [message] 为空时整条不渲染，页面无需额外判断。
 */
@Composable
fun ZhxErrorBanner(message: String?, modifier: Modifier = Modifier) {
    ZhxNoticeBanner(
        message = message,
        modifier = modifier,
        icon = Icons.Outlined.ErrorOutline,
        tint = MaterialTheme.colorScheme.error,
        background = MaterialTheme.colorScheme.error.copy(alpha = 0.08f)
    )
}

/**
 * 信息提示条（如「若该邮箱符合条件，验证码将发送至您的邮箱」防账号枚举统一提示）。
 * 持续显示在表单中，不采用一闪而过的 Toast。
 */
@Composable
fun ZhxInfoBanner(message: String?, modifier: Modifier = Modifier) {
    ZhxNoticeBanner(
        message = message,
        modifier = modifier,
        icon = Icons.Outlined.Info,
        tint = MaterialTheme.colorScheme.primary,
        background = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
    )
}

/**
 * 成功提示条（如「注册成功」「密码重置成功」）。
 * 重要成功操作与真实后端结果绑定后展示。
 */
@Composable
fun ZhxSuccessBanner(message: String?, modifier: Modifier = Modifier) {
    ZhxNoticeBanner(
        message = message,
        modifier = modifier,
        icon = Icons.Outlined.CheckCircle,
        tint = SuccessGreen,
        background = SuccessGreen.copy(alpha = 0.10f)
    )
}

private val SuccessGreen = Color(0xFF2E7D32)

@Composable
private fun ZhxNoticeBanner(
    message: String?,
    modifier: Modifier,
    icon: ImageVector,
    tint: Color,
    background: Color
) {
    if (message.isNullOrBlank()) return

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .background(background)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = tint
        )
    }
}
