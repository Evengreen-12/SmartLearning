package com.zhixing.smartlearning.data.settings

import android.content.Context
import android.content.SharedPreferences
import com.zhixing.smartlearning.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.URI

/**
 * 运行时服务器地址配置。
 *
 * - 构建期默认值来自 `BuildConfig.API_BASE_URL` / `LIVE_API_BASE_URL`（默认 10.0.2.2，仅适用模拟器）。
 * - 运行期可在登录页「服务器设置」中改成任意局域网地址，无需重新打包。
 * - 保存后由 [com.zhixing.smartlearning.data.network.AppNetwork] 重建网络层并清空旧服务器的会话与缓存。
 * - 切换过的地址持久化在 SharedPreferences，重启后仍然生效。
 */
object ServerConfig {

    private const val PREFS_NAME = "smartlearning_server_config"
    private const val KEY_API_BASE_URL = "api_base_url"
    private const val KEY_LIVE_BASE_URL = "live_base_url"

    /** 构建期默认业务地址（模拟器 10.0.2.2）。 */
    val defaultApiBaseUrl: String = normalize(BuildConfig.API_BASE_URL) ?: "http://10.0.2.2:8080/"

    /** 构建期默认直播地址（模拟器 10.0.2.2）。 */
    val defaultLiveBaseUrl: String = normalize(BuildConfig.LIVE_API_BASE_URL) ?: "http://10.0.2.2:8081/"

    @Volatile
    var apiBaseUrl: String = defaultApiBaseUrl
        private set

    @Volatile
    var liveBaseUrl: String = defaultLiveBaseUrl
        private set

    private var prefs: SharedPreferences? = null

    private val _version = MutableStateFlow(0)

    /** 配置版本号：每次保存/恢复默认自增，界面可据此刷新展示。 */
    val version: StateFlow<Int> = _version.asStateFlow()

    /** 应用启动时调用：读取已保存的地址，没有则用构建期默认值。 */
    fun init(context: Context) {
        val store = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = store
        apiBaseUrl = normalize(store.getString(KEY_API_BASE_URL, null).orEmpty()) ?: defaultApiBaseUrl
        liveBaseUrl = normalize(store.getString(KEY_LIVE_BASE_URL, null).orEmpty()) ?: defaultLiveBaseUrl
    }

    /** 当前配置是否为构建期默认值。 */
    val usingDefault: Boolean
        get() = apiBaseUrl == defaultApiBaseUrl && liveBaseUrl == defaultLiveBaseUrl

    /**
     * 规范化服务器地址：
     * - 缺少 scheme 时补 `http://`；
     * - 仅接受 http/https；
     * - 丢弃 path/query，只保留 scheme + host + port，并补结尾 `/`；
     * - 非法输入返回 null。
     */
    fun normalize(raw: String?): String? {
        var value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null
        if (!value.startsWith("http://", ignoreCase = true) &&
            !value.startsWith("https://", ignoreCase = true)
        ) {
            value = "http://$value"
        }
        return try {
            val uri = URI(value)
            val scheme = uri.scheme?.lowercase()
            if (scheme != "http" && scheme != "https") return null
            val host = uri.host?.trim().orEmpty()
            if (host.isEmpty()) return null
            if (host.contains(' ')) return null
            val port = if (uri.port > 0) ":${uri.port}" else ""
            "$scheme://$host$port/"
        } catch (e: Exception) {
            null
        }
    }

    /**
     * 保存配置。
     * @return true 保存成功；false 表示地址非法（此时不写入任何值）。
     */
    fun save(api: String?, live: String?): Boolean {
        val apiUrl = normalize(api) ?: return false
        val liveUrl = normalize(live) ?: return false
        apiBaseUrl = apiUrl
        liveBaseUrl = liveUrl
        prefs?.edit()
            ?.putString(KEY_API_BASE_URL, apiUrl)
            ?.putString(KEY_LIVE_BASE_URL, liveUrl)
            ?.apply()
        _version.value = _version.value + 1
        return true
    }


    /** 把服务端返回的相对资源路径（如 `/api/v1/covers/24`）补成可直接加载的绝对地址。 */
    fun absoluteUrl(path: String?): String? {
        val value = path?.trim().orEmpty()
        if (value.isEmpty()) return null
        if (value.startsWith("http://", ignoreCase = true) ||
            value.startsWith("https://", ignoreCase = true)
        ) {
            return value
        }
        val base = apiBaseUrl.trimEnd('/')
        return if (value.startsWith("/")) base + value else "$base/$value"
    }

    /** 恢复为构建期默认地址。 */
    fun resetToDefault() {
        apiBaseUrl = defaultApiBaseUrl
        liveBaseUrl = defaultLiveBaseUrl
        prefs?.edit()
            ?.remove(KEY_API_BASE_URL)
            ?.remove(KEY_LIVE_BASE_URL)
            ?.apply()
        _version.value = _version.value + 1
    }
}

