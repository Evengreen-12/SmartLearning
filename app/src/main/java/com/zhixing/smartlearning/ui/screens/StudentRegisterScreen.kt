package com.zhixing.smartlearning.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.zhixing.smartlearning.R
import com.zhixing.smartlearning.ui.components.ZhxDecorativeBackground
import com.zhixing.smartlearning.ui.components.ZhxOutlinedTextField
import com.zhixing.smartlearning.ui.components.ZhxPasswordField
import com.zhixing.smartlearning.ui.components.ZhxPrimaryButton
import com.zhixing.smartlearning.ui.components.ZhxRegisterHeader
import com.zhixing.smartlearning.ui.components.ZhxRoleSwitchHint

/**
 * 页面 2：学生注册页。
 * 仅包含 UI 与页面跳转，不校验账号密码，也不发起网络请求。
 */
@Composable
fun StudentRegisterScreen(
    onBackClick: () -> Unit,
    onGoTeacherRegister: () -> Unit,
    onRegisterClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // 表单状态；rememberSaveable 保证旋转屏幕后输入不丢失
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }

    ZhxDecorativeBackground(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 28.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // 返回身份选择页
            IconButton(onClick = onBackClick) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 头像 + 标题
            ZhxRegisterHeader(
                title = stringResource(R.string.student_register_title),
                subtitle = stringResource(R.string.student_register_subtitle),
                avatarIcon = Icons.Outlined.School
            )

            Spacer(modifier = Modifier.height(36.dp))

            // 账号
            ZhxOutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = stringResource(R.string.label_username),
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

            Spacer(modifier = Modifier.height(28.dp))

            // TODO: 注册逻辑（校验 + 调用成员 B 的注册接口）尚未接入
            ZhxPrimaryButton(
                text = stringResource(R.string.action_register),
                onClick = onRegisterClick
            )

            Spacer(modifier = Modifier.height(24.dp))

            // 切换到教师注册
            ZhxRoleSwitchHint(
                prefix = stringResource(R.string.student_to_teacher_prefix),
                actionText = stringResource(R.string.link_click_here),
                onClick = onGoTeacherRegister
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
