package com.zhixing.smartlearning.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.zhixing.smartlearning.R

/**
 * 邮箱验证码输入行：左侧六位数字输入框 + 右侧「获取验证码」按钮。
 *
 * 按钮文案由页面传入的状态决定：
 * - [sending]：正在请求后端发送，按钮禁用；
 * - [countdownSeconds]：后端已确认发送成功，展示倒计时并禁用；
 * - 其余情况展示 [sendButtonText]。
 */
@Composable
fun ZhxEmailCodeField(
    value: String,
    onValueChange: (String) -> Unit,
    onSendClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = stringResource(R.string.label_email_code),
    isError: Boolean = false,
    supportingText: String? = null,
    sending: Boolean = false,
    countdownSeconds: Int? = null,
    enabled: Boolean = true,
    sendButtonText: String = stringResource(R.string.action_send_code)
) {
    val canSend = enabled && !sending && countdownSeconds == null
    val buttonText = when {
        countdownSeconds != null -> stringResource(R.string.action_resend_countdown, countdownSeconds)
        sending -> stringResource(R.string.action_sending)
        else -> sendButtonText
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        ZhxOutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = label,
            modifier = Modifier.weight(1f),
            enabled = enabled,
            isError = isError,
            supportingText = supportingText,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done
            )
        )

        Spacer(modifier = Modifier.width(12.dp))
        
        // 点击发送验证码按钮，进行回调
        OutlinedButton(
            onClick = onSendClick,
            enabled = canSend,

            modifier = Modifier
                .height(56.dp)
                .widthIn(min = 108.dp),
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(
                width = 1.dp,
                color = if (canSend) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outline
                }
            ),
            contentPadding = PaddingValues(horizontal = 12.dp)
        ) {
            Text(
                text = buttonText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}
