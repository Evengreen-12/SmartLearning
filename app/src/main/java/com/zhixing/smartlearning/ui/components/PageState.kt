package com.zhixing.smartlearning.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zhixing.smartlearning.R

/**
 * 通用页面状态。页面数据加载统一用该类型表达，便于统一处理
 * Loading / Success / Empty / Error / Unauthorized / Forbidden 六种状态。
 */
sealed interface PageState<out T> {
    data object Loading : PageState<Nothing>
    data class Success<T>(val data: T) : PageState<T>
    data object Empty : PageState<Nothing>
    data class Error(val message: String? = null) : PageState<Nothing>
    data object Unauthorized : PageState<Nothing>
    data object Forbidden : PageState<Nothing>
}

/**
 * 根据 [PageState] 渲染对应视图：
 * - Success 渲染业务内容 [content]
 * - 其余状态下展示统一的加载 / 空 / 错误 / 未登录 / 无权限视图
 */
@Composable
fun <T> PageStateContent(
    state: PageState<T>,
    modifier: Modifier = Modifier,
    onRetry: () -> Unit = {},
    onGoLogin: () -> Unit = {},
    content: @Composable (T) -> Unit
) {
    when (state) {
        PageState.Loading -> {
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.state_loading),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        is PageState.Success -> content(state.data)

        PageState.Empty -> ZhxStateMessage(
            modifier = modifier,
            icon = Icons.Outlined.Inbox,
            title = stringResource(R.string.state_empty_title),
            message = stringResource(R.string.state_empty_message)
        )

        is PageState.Error -> ZhxStateMessage(
            modifier = modifier,
            icon = Icons.Outlined.ErrorOutline,
            title = stringResource(R.string.state_error_title),
            message = state.message ?: stringResource(R.string.state_error_message),
            actionLabel = stringResource(R.string.action_retry),
            onAction = onRetry
        )

        PageState.Unauthorized -> ZhxStateMessage(
            modifier = modifier,
            icon = Icons.Outlined.Lock,
            title = stringResource(R.string.state_unauthorized_title),
            message = stringResource(R.string.state_unauthorized_message),
            actionLabel = stringResource(R.string.action_go_login),
            onAction = onGoLogin
        )

        PageState.Forbidden -> ZhxStateMessage(
            modifier = modifier,
            icon = Icons.Outlined.Block,
            title = stringResource(R.string.state_forbidden_title),
            message = stringResource(R.string.state_forbidden_message)
        )
    }
}

@Composable
private fun ZhxStateMessage(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(16.dp))
            TextButton(onClick = onAction) {
                Text(text = actionLabel)
            }
        }
    }
}
