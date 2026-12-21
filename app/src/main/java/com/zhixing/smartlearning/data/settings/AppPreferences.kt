package com.zhixing.smartlearning.data.settings

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 端内本地偏好设置（消息提醒开关等）。
 *
 * 写入 SharedPreferences 后重启仍保留；未初始化的场景（如预览）退化为内存态。
 */
object AppPreferences {

    private const val PREFS_NAME = "smartlearning_prefs"
    private const val KEY_NOTIFICATIONS_ENABLED = "notifications_enabled"

    private var prefs: SharedPreferences? = null

    private val _notificationsEnabled = MutableStateFlow(true)
    val notificationsEnabled: StateFlow<Boolean> = _notificationsEnabled.asStateFlow()

    /** 应用启动时调用，读取本地持久化值。 */
    fun init(context: Context) {
        val store = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = store
        _notificationsEnabled.value = store.getBoolean(KEY_NOTIFICATIONS_ENABLED, true)
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        _notificationsEnabled.value = enabled
        prefs?.edit()?.putBoolean(KEY_NOTIFICATIONS_ENABLED, enabled)?.apply()
    }
}
