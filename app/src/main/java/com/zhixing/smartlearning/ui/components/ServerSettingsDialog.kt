package com.zhixing.smartlearning.ui.components

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.zhixing.smartlearning.R
import com.zhixing.smartlearning.data.network.AppNetwork
import com.zhixing.smartlearning.data.settings.ProbeResult
import com.zhixing.smartlearning.data.settings.ServerConfig
import com.zhixing.smartlearning.data.settings.ServerProbe
import kotlinx.coroutines.launch

/**
 * 服务器设置弹窗：
 * - 业务服务器地址 / 直播服务器地址可编辑；
 * - 「测试连接」真实调用 `/api/v1/health` 与 `/api/v1/live/health`；
 * - 保存后立即重建网络层、清空旧服务器会话与缓存，并提示重新登录；
 * - 「恢复默认」回到构建期默认地址（模拟器 10.0.2.2）。
 */
@Composable
fun ServerSettingsDialog(
    onDismiss: () -> Unit,
    onSaved: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var apiInput by remember { mutableStateOf(ServerConfig.apiBaseUrl) }
    var liveInput by remember { mutableStateOf(ServerConfig.liveBaseUrl) }
    var testing by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<ProbeResult?>(null) }
    var inputError by remember { mutableStateOf<String?>(null) }

    fun runTest() {
        val apiUrl = ServerConfig.normalize(apiInput)
        val liveUrl = ServerConfig.normalize(liveInput)
        if (apiUrl == null || liveUrl == null) {
            inputError = context.getString(R.string.server_settings_invalid)
            result = null
            return
        }
        inputError = null
        testing = true
        scope.launch {
            val apiResult = ServerProbe.checkApi(apiUrl)
            val liveResult = if (apiResult.ok) ServerProbe.checkLive(liveUrl) else null
            result = ProbeResult(
                ok = apiResult.ok && (liveResult?.ok ?: false),
                message = buildString {
                    append(apiResult.message)
                    if (liveResult != null) {
                        append('\n')
                        append(liveResult.message)
                    }
                }
            )
            testing = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.server_settings_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.server_settings_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = apiInput,
                    onValueChange = {
                        apiInput = it.trim()
                        inputError = null
                    },
                    label = { Text(text = stringResource(R.string.server_settings_api_label)) },
                    placeholder = { Text(text = "http://192.168.1.10:8080/") },
                    singleLine = true,
                    enabled = !testing,
                    isError = inputError != null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = liveInput,
                    onValueChange = {
                        liveInput = it.trim()
                        inputError = null
                    },
                    label = { Text(text = stringResource(R.string.server_settings_live_label)) },
                    placeholder = { Text(text = "http://192.168.1.10:8081/") },
                    singleLine = true,
                    enabled = !testing,
                    isError = inputError != null,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = inputError ?: stringResource(R.string.server_settings_tip),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (inputError != null) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )

                result?.let { probe ->
                    Text(
                        text = probe.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (probe.ok) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        }
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TextButton(
                        onClick = ::runTest,
                        enabled = !testing
                    ) {
                        Text(
                            text = stringResource(
                                if (testing) R.string.server_settings_testing
                                else R.string.server_settings_test
                            )
                        )
                    }
                    TextButton(
                        onClick = {
                            ServerConfig.resetToDefault()
                            apiInput = ServerConfig.apiBaseUrl
                            liveInput = ServerConfig.liveBaseUrl
                            inputError = null
                            result = null
                            AppNetwork.applyServerConfig(context)
                        },
                        enabled = !testing
                    ) {
                        Text(text = stringResource(R.string.server_settings_reset))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val saved = ServerConfig.save(apiInput, liveInput)
                    if (!saved) {
                        inputError = context.getString(R.string.server_settings_invalid)
                        return@TextButton
                    }
                    AppNetwork.applyServerConfig(context)
                    Toast.makeText(
                        context,
                        context.getString(R.string.server_settings_saved),
                        Toast.LENGTH_LONG
                    ).show()
                    onSaved()
                    onDismiss()
                },
                enabled = !testing
            ) {
                Text(text = stringResource(R.string.server_settings_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.action_cancel))
            }
        },
        containerColor = MaterialTheme.colorScheme.surface
    )
}
