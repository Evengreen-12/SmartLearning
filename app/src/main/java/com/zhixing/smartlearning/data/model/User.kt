package com.zhixing.smartlearning.data.model

/**
 * 用户领域模型（学生 / 教师共用），与后端 user 表的字段一一对应。
 *
 * 命名约定：
 * - 后端 JSON 与数据库使用 snake_case：password_hash、display_name、avatar_url
 * - Kotlin 使用 camelCase：passwordHash、displayName、avatarUrl
 * - 序列化层（成员 B 对接的 DTO）负责两种命名之间的转换
 *
 * 安全说明：
 * - passwordHash 只由服务端生成与保存，客户端不应读写该字段；
 *   注册时客户端只提交明文密码，并且必须通过 HTTPS 传输。
 * - 当前注册页面仅完成 UI，未接入任何网络请求。
 */
data class User(
    val id: Long,
    val username: String,
    val passwordHash: String,
    val displayName: String,
    val role: UserRole,
    val email: String? = null,
    val avatarUrl: String? = null
)

/**
 * 用户角色。
 * wireValue 即接口 / 数据库中的字符串取值，与成员 B 的后端保持一致。
 */
enum class UserRole(val wireValue: String) {
    STUDENT("student"),
    TEACHER("teacher")
}
