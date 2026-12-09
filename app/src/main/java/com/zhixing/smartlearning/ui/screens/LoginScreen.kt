package com.zhixing.smartlearning.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.zhixing.smartlearning.R
import com.zhixing.smartlearning.ui.components.ZhxDecorativeBackground
import com.zhixing.smartlearning.ui.components.ZhxOutlinedTextField
import com.zhixing.smartlearning.ui.components.ZhxPasswordField
import com.zhixing.smartlearning.ui.components.ZhxPrimaryButton
import com.zhixing.smartlearning.ui.components.ZhxRoleSwitchHint
import com.zhixing.smartlearning.ui.components.ZhxSecondaryButton

/**
 * 登录页：白色底 + 浅蓝装饰，整体垂直居中。
 * 仅包含 UI 与页面跳转，不做账号密码校验，也不发起网络请求。
 */
@Composable
fun LoginScreen(
    onLoginClick: () -> Unit,
    onForgotPasswordClick: () -> Unit,
    onRegisterClick: () -> Unit,
    onTeacherContinueClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // 表单状态；rememberSaveable 保证旋转屏幕后输入不丢失
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }

    ZhxDecorativeBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 顶部 logo 占位：待提供图片资源后再替换
            Box(modifier = Modifier.size(80.dp))

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = stringResource(R.string.login_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.login_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(32.dp))

            // 用户名
            ZhxOutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = stringResource(R.string.label_login_username),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 密码（内置显示 / 隐藏切换）
            ZhxPasswordField(
                value = password,
                onValueChange = { password = it }
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 忘记密码
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = stringResource(R.string.login_forgot_password),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onForgotPasswordClick)
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // TODO: 登录逻辑（校验 + 接口）尚未接入
            ZhxPrimaryButton(
                text = stringResource(R.string.action_login),
                onClick = onLoginClick
            )

            Spacer(modifier = Modifier.height(12.dp))

            // 还没有账号？去注册
            ZhxRoleSwitchHint(
                prefix = stringResource(R.string.login_no_account_prefix),
                actionText = stringResource(R.string.link_go_register),
                onClick = onRegisterClick
            )

            Spacer(modifier = Modifier.height(12.dp))

            // 次要操作：以教师身份继续
            ZhxSecondaryButton(
                text = stringResource(R.string.action_continue_teacher),
                onClick = onTeacherContinueClick
            )
        }
    }
}
