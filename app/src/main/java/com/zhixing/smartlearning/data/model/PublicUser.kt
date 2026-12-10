package com.zhixing.smartlearning.data.model

/**
 * 用户公开信息（学生 / 教师共用），与后端 `UserPublic` 响应字段一一对应。
 *
 * 安全约定：
 * - 客户端绝不包含 `password_hash` 等敏感字段，角色由服务端返回的 [role] 决定；
 * - 序列化层（DTO）负责 snake_case 与 camelCase 之间的转换。
 */
data class PublicUser(
    val id: Long,
    val username: String,
    val displayName: String,
    val email: String,
    val role: UserRole,
    val avatarUrl: String? = null
)

/**
 * 用户角色。wireValue 即后端接口中的字符串取值。
 */
enum class UserRole(val wireValue: String) {
    STUDENT("student"),
    TEACHER("teacher");

    companion object {
        /** 由后端 wireValue 解析；未知值视为响应异常并抛出。 */
        fun fromWireValue(value: String): UserRole =
            entries.firstOrNull { it.wireValue == value }
                ?: throw IllegalArgumentException("未知的用户角色: $value")
    }
}
