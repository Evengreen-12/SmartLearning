package com.zhixing.smartlearning.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zhixing.smartlearning.R

/**
 * 功能占位页：本次只搭导航结构，页面内部布局不展开，
 * 仅罗列该 tab 规划中的功能点，便于后续逐页实现。
 */
@Composable
fun FeaturePlaceholderScreen(
    title: String,
    features: List<String>,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(16.dp))

        features.forEach { feature ->
            Text(
                text = "· $feature",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
        }

        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(20.dp))
            TextButton(onClick = onAction) {
                Text(text = actionLabel)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.placeholder_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * 「我的」占位页：在功能占位基础上提供退出登录，
 * 退出属于关键操作，先弹确认框再回调。
 */
@Composable
fun LogoutPlaceholderScreen(
    title: String,
    features: List<String>,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showConfirm by rememberSaveable { mutableStateOf(false) }

    FeaturePlaceholderScreen(
        title = title,
        features = features,
        modifier = modifier,
        actionLabel = stringResource(R.string.action_logout),
        onAction = { showConfirm = true }
    )

    if (showConfirm) {
        ZhxConfirmDialog(
            title = stringResource(R.string.confirm_logout_title),
            message = stringResource(R.string.confirm_logout_message),
            confirmText = stringResource(R.string.action_confirm),
            dismissText = stringResource(R.string.action_cancel),
            onConfirm = {
                showConfirm = false
                onLogout()
            },
            onDismiss = { showConfirm = false }
        )
    }
}

/**
 * 资源详情占位页：展示从列表传入的稳定资源 ID。
 * 返回属于关键操作，系统返回键与左上角返回都先弹确认框。
 */
@Composable
fun ResourceDetailPlaceholder(
    title: String,
    resourceId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showConfirm by rememberSaveable { mutableStateOf(false) }

    // 拦截系统返回键，避免误触直接退出详情
    BackHandler { showConfirm = true }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { showConfirm = true }) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = stringResource(R.string.detail_resource_id, resourceId),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.placeholder_note),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (showConfirm) {
        ZhxConfirmDialog(
            title = stringResource(R.string.confirm_back_title),
            message = stringResource(R.string.confirm_back_message),
            confirmText = stringResource(R.string.action_confirm),
            dismissText = stringResource(R.string.action_cancel),
            onConfirm = {
                showConfirm = false
                onBack()
            },
            onDismiss = { showConfirm = false }
        )
    }
}
