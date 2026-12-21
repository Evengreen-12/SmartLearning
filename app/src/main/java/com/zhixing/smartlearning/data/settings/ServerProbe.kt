package com.zhixing.smartlearning.data.settings

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/** 连接测试结果：成功与否 + 可直接展示给用户的原因。 */
data class ProbeResult(val ok: Boolean, val message: String)

/**
 * 服务器连通性探测：直接调用两个服务的真实健康检查接口，不使用假数据。
 * - 业务服务：`GET {api}/api/v1/health`
 * - 直播服务：`GET {live}/api/v1/live/health`
 *
 * 失败时给出可操作的提示（地址格式 / DNS / 连接被拒 / 超时 / HTTP 状态码）。
 */
object ServerProbe {

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .callTimeout(10, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()

    suspend fun checkApi(rawUrl: String?): ProbeResult = probe(
        rawUrl = rawUrl,
        path = "api/v1/health",
        label = "业务服务器"
    )

    suspend fun checkLive(rawUrl: String?): ProbeResult = probe(
        rawUrl = rawUrl,
        path = "api/v1/live/health",
        label = "直播服务器"
    )

    private suspend fun probe(rawUrl: String?, path: String, label: String): ProbeResult =
        withContext(Dispatchers.IO) {
            val base = ServerConfig.normalize(rawUrl)
                ?: return@withContext ProbeResult(false, "$label：地址格式不正确，示例 http://192.168.1.10:8080/")
            val request = Request.Builder().url(base + path).get().build()
            try {
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        return@withContext ProbeResult(
                            false,
                            "$label：HTTP ${response.code}，$base 已连通但接口返回异常"
                        )
                    }
                    val looksHealthy = body.contains("\"ok\"", true) ||
                        body.contains("\"status\":\"ok\"", true) ||
                        body.contains("\"code\":0", true)
                    if (!looksHealthy) {
                        return@withContext ProbeResult(
                            false,
                            "$label：HTTP 200 但返回内容不是健康检查结果，请确认地址与端口"
                        )
                    }
                    ProbeResult(true, "$label：连接成功（HTTP ${response.code}）")
                }
            } catch (e: UnknownHostException) {
                ProbeResult(false, "$label：域名无法解析，请检查地址拼写或改用局域网 IP")
            } catch (e: ConnectException) {
                ProbeResult(false, "$label：连接被拒绝，请确认服务已启动且手机与服务器在同一网络")
            } catch (e: SocketTimeoutException) {
                ProbeResult(false, "$label：连接超时，请检查防火墙是否放行端口、IP 是否可达")
            } catch (e: IOException) {
                ProbeResult(false, "$label：网络异常（${e.javaClass.simpleName}: ${e.message}）")
            } catch (e: Exception) {
                ProbeResult(false, "$label：检测失败（${e.javaClass.simpleName}: ${e.message}）")
            }
        }
}
