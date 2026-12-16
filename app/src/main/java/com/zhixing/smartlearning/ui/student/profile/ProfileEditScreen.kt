package com.zhixing.smartlearning.ui.student.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import com.zhixing.smartlearning.R
import com.zhixing.smartlearning.data.mock.MockProfileRepository
import com.zhixing.smartlearning.data.model.StudentProfile
import com.zhixing.smartlearning.ui.components.PageState
import com.zhixing.smartlearning.ui.components.PageStateContent
import com.zhixing.smartlearning.ui.components.ZhxErrorBanner
import com.zhixing.smartlearning.ui.components.ZhxPrimaryButton
import com.zhixing.smartlearning.ui.student.home.SimpleTopBar
import kotlinx.coroutines.launch

/**
 * 个人资料编辑页：头像选择、可编辑字段（昵称/姓名/学校/专业/学号）、只读邮箱与角色。
 * 保存成功返回上一页并刷新个人中心；保存失败保留用户输入。
 */
@Composable
fun ProfileEditScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val existingProfile = remember { MockProfileRepository.profileFlow.value }
    var pageState by remember {
        mutableStateOf<PageState<StudentProfile>>(
            existingProfile?.let { PageState.Success(it) } ?: PageState.Loading
        )
    }

    var nickname by rememberSaveable { mutableStateOf(existingProfile?.nickname ?: "") }
    var realName by rememberSaveable { mutableStateOf(existingProfile?.realName ?: "") }
    var school by rememberSaveable { mutableStateOf(existingProfile?.school ?: "") }
    var major by rememberSaveable { mutableStateOf(existingProfile?.major ?: "") }
    var studentNumber by rememberSaveable { mutableStateOf(existingProfile?.studentNumber ?: "") }
    var avatarUri by rememberSaveable { mutableStateOf(existingProfile?.avatarUri) }

    var nicknameError by remember { mutableStateOf<String?>(null) }
    var realNameError by remember { mutableStateOf<String?>(null) }
    var schoolError by remember { mutableStateOf<String?>(null) }
    var majorError by remember { mutableStateOf<String?>(null) }
    var studentNumberError by remember { mutableStateOf<String?>(null) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }

    val nicknameRequired = stringResource(R.string.profile_validation_nickname_required)
    val nicknameLength = stringResource(R.string.profile_validation_nickname_length)
    val realNameRequired = stringResource(R.string.profile_validation_real_name_required)
    val realNameLength = stringResource(R.string.profile_validation_real_name_length)
    val schoolRequired = stringResource(R.string.profile_validation_school_required)
    val schoolLength = stringResource(R.string.profile_validation_school_length)
    val majorRequired = stringResource(R.string.profile_validation_major_required)
    val majorLength = stringResource(R.string.profile_validation_major_length)
    val studentNumberInvalid = stringResource(R.string.profile_validation_student_number)
    val saveFailedText = stringResource(R.string.profile_save_failed)

    suspend fun loadProfile() {
        pageState = PageState.Loading
        try {
            val profile = MockProfileRepository.loadProfile()
            nickname = profile.nickname
            realName = profile.realName
            school = profile.school
            major = profile.major
            studentNumber = profile.studentNumber
            avatarUri = profile.avatarUri
            pageState = PageState.Success(profile)
        } catch (e: Exception) {
            pageState = PageState.Error(e.message)
        }
    }

    LaunchedEffect(Unit) {
        if (existingProfile == null) {
            loadProfile()
        }
    }

    val avatarLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            avatarUri = uri.toString()
        }
    }

    fun validate(): Boolean {
        val nick = nickname.trim()
        nicknameError = when {
            nick.isEmpty() -> nicknameRequired
            nick.length !in 2..20 -> nicknameLength
            else -> null
        }
        val name = realName.trim()
        realNameError = when {
            name.isEmpty() -> realNameRequired
            name.length !in 2..20 -> realNameLength
            else -> null
        }
        val schoolValue = school.trim()
        schoolError = when {
            schoolValue.isEmpty() -> schoolRequired
            schoolValue.length > 30 -> schoolLength
            else -> null
        }
        val majorValue = major.trim()
        majorError = when {
            majorValue.isEmpty() -> majorRequired
            majorValue.length > 30 -> majorLength
            else -> null
        }
        val number = studentNumber.trim()
        studentNumberError = if (Regex("^[A-Za-z0-9]{6,20}$").matches(number)) {
            null
        } else {
            studentNumberInvalid
        }
        return nicknameError == null &&
            realNameError == null &&
            schoolError == null &&
            majorError == null &&
            studentNumberError == null
    }

    fun save() {
        if (saving) return
        saveError = null
        if (!validate()) return
        saving = true
        scope.launch {
            try {
                val updated = MockProfileRepository.updateProfile(
                    nickname = nickname,
                    realName = realName,
                    school = school,
                    major = major,
                    studentNumber = studentNumber,
                    avatarUri = avatarUri
                )
                pageState = PageState.Success(updated)
                onBack()
            } catch (_: Exception) {
                // 保存失败：保留用户输入，仅提示错误
                saveError = saveFailedText
            } finally {
                saving = false
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        SimpleTopBar(title = stringResource(R.string.profile_edit_title), onBack = onBack)
        PageStateContent(
            state = pageState,
            modifier = Modifier.fillMaxSize(),
            onRetry = { scope.launch { loadProfile() } }
        ) { profile ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ProfileAvatar(avatarUri = avatarUri, size = 88.dp)
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(onClick = { avatarLauncher.launch("image/*") }) {
                        Icon(
                            imageVector = Icons.Outlined.CameraAlt,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.height(0.dp))
                        Text(text = " ${stringResource(R.string.profile_avatar_change)}")
                    }
                }

                ProfileEditField(
                    value = nickname,
                    onValueChange = {
                        nickname = it
                        nicknameError = null
                    },
                    label = stringResource(R.string.profile_label_nickname),
                    error = nicknameError
                )
                ProfileEditField(
                    value = realName,
                    onValueChange = {
                        realName = it
                        realNameError = null
                    },
                    label = stringResource(R.string.profile_label_real_name),
                    error = realNameError
                )
                ProfileEditField(
                    value = school,
                    onValueChange = {
                        school = it
                        schoolError = null
                    },
                    label = stringResource(R.string.profile_label_school),
                    error = schoolError
                )
                ProfileEditField(
                    value = major,
                    onValueChange = {
                        major = it
                        majorError = null
                    },
                    label = stringResource(R.string.profile_label_major),
                    error = majorError
                )
                ProfileEditField(
                    value = studentNumber,
                    onValueChange = {
                        studentNumber = it
                        studentNumberError = null
                    },
                    label = stringResource(R.string.profile_label_student_number),
                    error = studentNumberError,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Ascii,
                        imeAction = ImeAction.Done
                    )
                )

                OutlinedTextField(
                    value = profile.email,
                    onValueChange = {},
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(text = stringResource(R.string.profile_label_email)) },
                    supportingText = { Text(text = stringResource(R.string.profile_readonly_hint)) },
                    enabled = false,
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium
                )
                OutlinedTextField(
                    value = profile.roleLabel,
                    onValueChange = {},
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(text = stringResource(R.string.profile_label_role)) },
                    supportingText = { Text(text = stringResource(R.string.profile_readonly_hint)) },
                    enabled = false,
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium
                )

                if (saveError != null) {
                    ZhxErrorBanner(message = saveError!!)
                }

                Spacer(modifier = Modifier.height(4.dp))
                ZhxPrimaryButton(
                    text = stringResource(R.string.profile_action_save),
                    onClick = { save() },
                    loading = saving,
                    enabled = !saving
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun ProfileEditField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    error: String?,
    keyboardOptions: KeyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(text = label) },
        isError = error != null,
        supportingText = error?.let { { Text(text = it) } },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        keyboardOptions = keyboardOptions,
        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            cursorColor = MaterialTheme.colorScheme.primary
        )
    )
}
