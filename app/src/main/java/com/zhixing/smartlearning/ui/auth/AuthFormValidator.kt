package com.zhixing.smartlearning.ui.auth

/**
 * 认证表单的统一校验规则（纯 Kotlin，无 Android 依赖，可直接单元测试）。
 *
 * 所有长度、字符与格式限制与后端 Pydantic Schema 保持一致：
 * - username：去空白后转小写，3~32 位小写字母 / 数字 / 下划线，不含 @；
 * - display_name：去空白后 1~64 个字符；
 * - password / new_password：8~128 位（后端不要求字母数字组合）；
 * - email：合法邮箱（后端 EmailStr 语义）；
 * - code：6 位数字，始终按字符串处理。
 *
 * 返回 null 表示校验通过，否则返回给用户看的错误文案。
 */
object AuthFormValidator {

    const val MIN_PASSWORD_LENGTH = 8
    const val MAX_PASSWORD_LENGTH = 128
    const val MAX_DISPLAY_NAME_LENGTH = 64
    const val EMAIL_CODE_LENGTH = 6

    private val EMAIL_PATTERN =
        Regex("""^[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\.[A-Za-z0-9-]+)*\.[A-Za-z]{2,}$""")
    private val USERNAME_PATTERN = Regex("""^[a-z0-9_]{3,32}$""")
    private val EMAIL_CODE_PATTERN = Regex("""^\d{6}$""")

    fun validateUsername(value: String): String? {
        val trimmed = value.trim()
        return when {
            trimmed.isEmpty() -> "请输入用户名"
            !USERNAME_PATTERN.matches(trimmed.lowercase()) -> "用户名为 3-32 位字母、数字或下划线"
            else -> null
        }
    }

    fun validateDisplayName(value: String): String? {
        val trimmed = value.trim()
        return when {
            trimmed.isEmpty() -> "请输入姓名"
            trimmed.length > MAX_DISPLAY_NAME_LENGTH -> "姓名不能超过 $MAX_DISPLAY_NAME_LENGTH 个字符"
            else -> null
        }
    }

    fun validateEmail(value: String): String? {
        val trimmed = value.trim()
        return when {
            trimmed.isEmpty() -> "请输入邮箱"
            !EMAIL_PATTERN.matches(trimmed) -> "请输入正确的邮箱地址"
            else -> null
        }
    }

    fun validateEmailCode(value: String): String? = when {
        value.isEmpty() -> "请输入邮箱验证码"
        !EMAIL_CODE_PATTERN.matches(value) -> "验证码为 6 位数字"
        else -> null
    }

    /** 注册 / 重置密码时的密码规则：仅校验长度（与后端一致），不额外要求字母数字组合。 */
    fun validatePassword(value: String): String? = when {
        value.isEmpty() -> "请输入密码"
        value.length < MIN_PASSWORD_LENGTH -> "密码至少 $MIN_PASSWORD_LENGTH 位"
        value.length > MAX_PASSWORD_LENGTH -> "密码不能超过 $MAX_PASSWORD_LENGTH 位"
        else -> null
    }

    fun validateConfirmPassword(password: String, confirmPassword: String): String? = when {
        confirmPassword.isEmpty() -> "请再次输入密码"
        confirmPassword != password -> "两次输入的密码不一致"
        else -> null
    }

    /** 登录账号：允许用户名或邮箱；仅做轻量格式检查，不使用注册密码复杂度。 */
    fun validateLoginAccount(value: String): String? {
        val trimmed = value.trim()
        return when {
            trimmed.isEmpty() -> "请输入账号或邮箱"
            trimmed.contains("@") && !EMAIL_PATTERN.matches(trimmed) -> "请输入有效的邮箱地址"
            !trimmed.contains("@") && !USERNAME_PATTERN.matches(trimmed.lowercase()) ->
                "请输入符合要求的用户名"
            else -> null
        }
    }

    /** 登录时的密码只要求非空，不在客户端复述后端的密码策略。 */
    fun validateLoginPassword(value: String): String? =
        if (value.isEmpty()) "请输入密码" else null
}
