package com.zhixing.smartlearning.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zhixing.smartlearning.data.auth.AuthRepository
import com.zhixing.smartlearning.data.auth.AuthResult
import com.zhixing.smartlearning.data.auth.AuthServiceLocator
import com.zhixing.smartlearning.data.model.AuthSession
import com.zhixing.smartlearning.data.model.UserRole
import com.zhixing.smartlearning.data.session.SessionManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 登录成功后的过渡页状态。 */
data class HomeUiState(
    val username: String = "",
    val displayName: String = "",
    val email: String = "",
    val role: UserRole? = null,
    val isLoggingOut: Boolean = false,
    val loggedOut: Boolean = false,
    val logoutNotice: String? = null
)

/**
 * 登录成功过渡页状态管理：展示当前会话用户信息，并提供退出登录。
 * 角色来自服务端返回的会话数据，不信任客户端自行选择。
 */
class HomeViewModel(
    private val repository: AuthRepository = AuthServiceLocator.authRepository,
    private val sessionManager: SessionManager = AuthServiceLocator.sessionManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        sessionManager.currentSession()?.let(::applySession)
        viewModelScope.launch {
            sessionManager.session.collect { session ->
                session?.let(::applySession)
            }
        }
    }

    /** 退出登录：无论远端是否撤销成功，本地会话都会被清除。 */
    fun logout() {
        if (_uiState.value.isLoggingOut) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoggingOut = true, logoutNotice = null) }
            val result = repository.logout()
            val notice = when (result) {
                is AuthResult.Success -> null
                is AuthResult.Failure -> "已退出登录，但远端会话撤销失败：${result.message}"
            }
            _uiState.update {
                it.copy(isLoggingOut = false, loggedOut = true, logoutNotice = notice)
            }
        }
    }

    private fun applySession(session: AuthSession) {
        _uiState.update {
            it.copy(
                username = session.user.username,
                displayName = session.user.displayName,
                email = session.user.email,
                role = session.user.role
            )
        }
    }
}
