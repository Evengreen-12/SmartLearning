package com.zhixing.smartlearning.data.mock

import com.zhixing.smartlearning.data.auth.AuthServiceLocator
import com.zhixing.smartlearning.data.model.StudentProfile
import com.zhixing.smartlearning.data.model.UserRole
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 学生端个人资料数据源（本地假数据）。
 * 真实接入后替换为 GET /me/profile、PUT /me/profile 等接口。
 */
object MockProfileRepository {

    private val _profile = MutableStateFlow<StudentProfile?>(null)
    val profileFlow: StateFlow<StudentProfile?> = _profile.asStateFlow()

    suspend fun loadProfile(forceRefresh: Boolean = false): StudentProfile {
        delay(400)
        _profile.value?.let { existing ->
            if (!forceRefresh) return existing
            return existing
        }
        val user = AuthServiceLocator.sessionManager.currentSession()?.user
        val displayName = user?.displayName?.takeIf { it.isNotBlank() }
            ?: user?.username
            ?: "同学"
        val profile = StudentProfile(
            nickname = displayName,
            realName = displayName,
            school = "知行大学",
            major = "计算机科学与技术",
            studentNumber = "2024010101",
            email = user?.email?.takeIf { it.isNotBlank() } ?: "student@example.com",
            roleLabel = if (user?.role == UserRole.TEACHER) "教师" else "学生",
            avatarUri = null
        )
        _profile.value = profile
        return profile
    }

    suspend fun updateProfile(
        nickname: String,
        realName: String,
        school: String,
        major: String,
        studentNumber: String,
        avatarUri: String?
    ): StudentProfile {
        delay(500)
        val current = _profile.value ?: loadProfile()
        val updated = current.copy(
            nickname = nickname.trim(),
            realName = realName.trim(),
            school = school.trim(),
            major = major.trim(),
            studentNumber = studentNumber.trim(),
            avatarUri = avatarUri
        )
        _profile.value = updated
        return updated
    }
}
