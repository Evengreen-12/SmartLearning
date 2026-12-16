package com.zhixing.smartlearning.ui.student.profile

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zhixing.smartlearning.BuildConfig
import com.zhixing.smartlearning.R
import com.zhixing.smartlearning.data.local.AppDatabase
import com.zhixing.smartlearning.data.mock.MockSettingsRepository
import com.zhixing.smartlearning.ui.components.ZhxConfirmDialog
import com.zhixing.smartlearning.ui.student.home.SimpleTopBar
import kotlinx.coroutines.launch

private data class DocumentDialog(val title: String, val content: String)

/** 设置与账号安全页：消息提醒、协议、清理缓存、版本信息、退出登录。 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val notificationsEnabled by MockSettingsRepository.notificationsEnabled.collectAsState()
    var showLogoutDialog by remember { mutableStateOf(false) }
    var documentDialog by remember { mutableStateOf<DocumentDialog?>(null) }

    val cacheClearedText = stringResource(R.string.settings_cache_cleared)
    val versionLatestText = stringResource(R.string.settings_version_latest)
    val privacyTitle = stringResource(R.string.settings_privacy_policy)
    val privacyContent = stringResource(R.string.settings_privacy_content)
    val agreementTitle = stringResource(R.string.settings_user_agreement)
    val agreementContent = stringResource(R.string.settings_agreement_content)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = { SimpleTopBar(title = stringResource(R.string.settings_title), onBack = onBack) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column {
                    SettingsRow(
                        icon = Icons.Outlined.NotificationsNone,
                        label = stringResource(R.string.settings_notification),
                        onClick = null,
                        trailing = {
                            Switch(
                                checked = notificationsEnabled,
                                onCheckedChange = { MockSettingsRepository.setNotificationsEnabled(it) }
                            )
                        }
                    )
                    SettingsDivider()
                    SettingsRow(
                        icon = Icons.Outlined.Security,
                        label = privacyTitle,
                        onClick = { documentDialog = DocumentDialog(privacyTitle, privacyContent) }
                    )
                    SettingsDivider()
                    SettingsRow(
                        icon = Icons.Outlined.Description,
                        label = agreementTitle,
                        onClick = { documentDialog = DocumentDialog(agreementTitle, agreementContent) }
                    )
                    SettingsDivider()
                    SettingsRow(
                        icon = Icons.Outlined.DeleteSweep,
                        label = stringResource(R.string.settings_clear_cache),
                        onClick = {
                            scope.launch {
                                clearLocalCache(context)
                                snackbarHostState.showSnackbar(cacheClearedText)
                            }
                        }
                    )
                    SettingsDivider()
                    SettingsRow(
                        icon = Icons.Outlined.Info,
                        label = stringResource(R.string.settings_version),
                        onClick = {
                            scope.launch { snackbarHostState.showSnackbar(versionLatestText) }
                        },
                        trailing = {
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    )
                    SettingsDivider()
                    SettingsRow(
                        icon = Icons.Outlined.Logout,
                        label = stringResource(R.string.settings_logout),
                        onClick = { showLogoutDialog = true },
                        tint = MaterialTheme.colorScheme.error,
                        labelColor = MaterialTheme.colorScheme.error,
                        trailing = null
                    )
                }
            }
        }
    }

    if (showLogoutDialog) {
        ZhxConfirmDialog(
            title = stringResource(R.string.confirm_logout_title),
            message = stringResource(R.string.confirm_logout_message),
            confirmText = stringResource(R.string.action_confirm),
            dismissText = stringResource(R.string.action_cancel),
            onConfirm = {
                showLogoutDialog = false
                onLogout()
            },
            onDismiss = { showLogoutDialog = false }
        )
    }

    documentDialog?.let { dialog ->
        AlertDialog(
            onDismissRequest = { documentDialog = null },
            title = { Text(text = dialog.title) },
            text = { Text(text = dialog.content) },
            confirmButton = {
                TextButton(onClick = { documentDialog = null }) {
                    Text(text = stringResource(R.string.action_confirm))
                }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant,
        modifier = Modifier.padding(horizontal = 18.dp)
    )
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    label: String,
    onClick: (() -> Unit)?,
    trailing: (@Composable () -> Unit)? = {
        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    },
    tint: Color = MaterialTheme.colorScheme.primary,
    labelColor: Color = MaterialTheme.colorScheme.onBackground
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = labelColor,
            modifier = Modifier.weight(1f)
        )
        trailing?.invoke()
    }
}

private suspend fun clearLocalCache(context: Context) {
    // 仅清理本地缓存数据（Room 学习进度缓存 + 应用缓存目录），不触碰登录会话与后端数据
    runCatching { AppDatabase.get(context).lessonProgressDao().clearAll() }
    runCatching {
        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
    }
}
