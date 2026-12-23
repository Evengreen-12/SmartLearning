package com.zhixing.smartlearning.data.repository

import com.zhixing.smartlearning.data.model.FavoriteItem
import com.zhixing.smartlearning.data.model.LearningRecord
import com.zhixing.smartlearning.data.model.NoteItem
import com.zhixing.smartlearning.data.model.PostItem
import com.zhixing.smartlearning.data.model.StudentProfile
import com.zhixing.smartlearning.data.remote.AddFavoriteRequest
import com.zhixing.smartlearning.data.remote.SaveNoteRequest
import com.zhixing.smartlearning.data.remote.StudentServiceLocator
import com.zhixing.smartlearning.data.remote.UpdateProfileRequest
import com.zhixing.smartlearning.data.remote.apiCall
import com.zhixing.smartlearning.data.remote.apiCallOrNull
import com.zhixing.smartlearning.data.remote.toRemoteId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 个人中心资料：读取与更新均走服务端，成功后同步内存状态。 */
object ProfileRepository {

    private val api get() = StudentServiceLocator.api

    private val _profile = MutableStateFlow<StudentProfile?>(null)
    val profileFlow: StateFlow<StudentProfile?> = _profile.asStateFlow()

    suspend fun loadProfile(forceRefresh: Boolean = false): StudentProfile {
        if (!forceRefresh) {
            _profile.value?.let { return it }
        }
        val profile = apiCall { api.profile() }.toStudentProfile()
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
        val profile = apiCall {
            api.updateProfile(
                UpdateProfileRequest(
                    nickname = nickname.trim(),
                    realName = realName.trim(),
                    school = school.trim(),
                    major = major.trim(),
                    studentNumber = studentNumber.trim(),
                    avatarUrl = avatarUri
                )
            )
        }.toStudentProfile()
        _profile.value = profile
        return profile
    }
}

/** 个人学习资产：收藏、笔记、我的帖子与学习记录。 */
object AssetsRepository {

    private val api get() = StudentServiceLocator.api

    suspend fun getFavorites(): List<FavoriteItem> =
        apiCall { api.favorites() }.items.map { it.toFavorite() }

    /**
     * 新增收藏（服务端幂等：同一课程重复收藏不会产生重复记录）。
     * 收藏会写入 behavior 埋点，作为推荐协同过滤的主动兴趣信号。
     */
    suspend fun addFavorite(
        courseId: String,
        title: String? = null,
        summary: String? = null
    ): FavoriteItem = apiCall {
        api.addFavorite(
            AddFavoriteRequest(
                courseId = courseId.toRemoteId(),
                title = title?.takeIf { it.isNotBlank() },
                summary = summary?.takeIf { it.isNotBlank() }
            )
        )
    }.toFavorite()

    suspend fun cancelFavorite(favoriteId: String) {
        apiCall { api.deleteFavorite(favoriteId.toRemoteId()) }
    }

    suspend fun getNotes(): List<NoteItem> =
        apiCall { api.notes() }.items.map { it.toNote() }

    suspend fun saveNote(note: NoteItem): NoteItem {
        val body = SaveNoteRequest(
            courseId = note.courseId.toLongOrNull(),
            lessonId = note.lessonId?.toLongOrNull(),
            content = note.content.trim()
        )
        val dto = if (note.id.isBlank()) {
            apiCall { api.createNote(body) }
        } else {
            apiCall { api.updateNote(note.id.toRemoteId(), body) }
        }
        return dto.toNote()
    }

    suspend fun deleteNote(noteId: String) {
        apiCall { api.deleteNote(noteId.toRemoteId()) }
    }

    suspend fun getPosts(): List<PostItem> =
        apiCall { api.posts() }.items.map { it.toPost() }

    suspend fun findPost(postId: String): PostItem? =
        apiCallOrNull { api.post(postId.toRemoteId()) }?.toPost()

    suspend fun getLearningRecords(): List<LearningRecord> =
        apiCall { api.learningRecords() }.items.map { it.toLearningRecord() }
}

/** 设置项本地状态（消息提醒开关等，属客户端偏好，不落服务端）。 */
object SettingsRepository {
    private val _notificationsEnabled = MutableStateFlow(true)
    val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled.asStateFlow()

    fun setNotificationsEnabled(enabled: Boolean) {
        _notificationsEnabled.value = enabled
    }
}
