package com.zhixing.smartlearning.data.auth.remote

import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonParseException
import com.zhixing.smartlearning.data.auth.AuthFieldKeys
import retrofit2.HttpException
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * 解析后的 API 错误：面向用户的中文提示，以及可映射到输入框的字段级错误。
 * 键为 UI 字段名（account / username / displayName / email / emailCode / password / newPassword）。
 */
data class ApiError(
    val message: String,
    val fieldErrors: Map<String, String> = emptyMap()
)

/**
 * 将网络 / 业务异常转换为可展示给用户的中文提示，
 * 绝不把 Java / Kotlin / Python 异常堆栈、SQL 错误或完整原始响应暴露给用户。
 */
object ApiErrorMapper {

    private val gson = Gson()

    fun toError(throwable: Throwable): ApiError = when (throwable) {
        is HttpException -> parseHttpException(throwable)
        is UnknownHostException -> ApiError("无法连接服务器，请检查网络连接")
        is ConnectException -> ApiError("无法连接服务器，请检查网络连接")
        is SocketTimeoutException -> ApiError("请求超时，请稍后重试")
        is InterruptedIOException -> ApiError("请求超时，请稍后重试")
        is JsonParseException -> ApiError("服务器响应异常，请稍后重试")
        is IOException -> ApiError("网络异常，请稍后重试")
        else -> ApiError("请求失败，请稍后重试")
    }

    /** 判断是否为 HTTP 401（用于触发 Access Token 刷新）。 */
    fun isUnauthorized(throwable: Throwable): Boolean =
        throwable is HttpException && throwable.code() == 401

    private fun parseHttpException(e: HttpException): ApiError {
        val rawBody = try {
            e.response()?.errorBody()?.string()
        } catch (_: Exception) {
            null
        }
        val parsed = rawBody?.let { parseBody(it) }

        // 注册接口的字段级冲突错误：40901 -> 用户名，40902 -> 邮箱
        if (parsed != null) {
            when (parsed.code) {
                CODE_USERNAME_TAKEN -> {
                    val msg = parsed.message ?: "用户名已存在"
                    return ApiError(msg, mapOf(AuthFieldKeys.USERNAME to msg))
                }
                CODE_EMAIL_TAKEN -> {
                    val msg = parsed.message ?: "邮箱已被注册"
                    return ApiError(msg, mapOf(AuthFieldKeys.EMAIL to msg))
                }
            }
        }

        // 422：将 Pydantic 校验错误映射到对应输入框
        if (e.code() == 422 && parsed != null) {
            val fieldErrors = parseValidationDetail(parsed.detail)
            val message = fieldErrors.values.firstOrNull() ?: (parsed.message ?: "请求参数校验失败")
            return ApiError(message, fieldErrors)
        }

        val message = parsed?.message?.takeIf { it.isNotBlank() } ?: genericHttpMessage(e.code())
        return ApiError(message)
    }

    private fun parseBody(raw: String): ApiErrorResponseDto? = try {
        gson.fromJson(raw, ApiErrorResponseDto::class.java)
    } catch (_: Exception) {
        null
    }

    /** 解析 422 的 detail（[{loc, msg, type}]），将 loc 的最后一个字段映射为 UI 字段名。 */
    private fun parseValidationDetail(detail: JsonElement?): Map<String, String> {
        if (detail !is JsonArray) return emptyMap()
        val result = linkedMapOf<String, String>()
        for (element in detail) {
            val obj = try {
                element.asJsonObject
            } catch (_: Exception) {
                continue
            }
            val loc = try {
                obj.get("loc")?.asJsonArray?.map { it.asString } ?: emptyList()
            } catch (_: Exception) {
                emptyList()
            }
            val msg = try {
                obj.get("msg")?.asString
            } catch (_: Exception) {
                null
            }
            val key = mapFieldKey(loc)
            if (key != null && msg != null && result[key] == null) {
                result[key] = msg
            }
        }
        return result
    }

    private fun mapFieldKey(loc: List<String>): String? {
        val field = loc.lastOrNull() ?: return null
        return when (field) {
            "username" -> AuthFieldKeys.USERNAME
            "display_name" -> AuthFieldKeys.DISPLAY_NAME
            "email" -> AuthFieldKeys.EMAIL
            "code" -> AuthFieldKeys.EMAIL_CODE
            "password" -> AuthFieldKeys.PASSWORD
            "new_password" -> AuthFieldKeys.NEW_PASSWORD
            "identifier" -> AuthFieldKeys.ACCOUNT
            else -> null
        }
    }

    private fun genericHttpMessage(code: Int): String = when {
        code >= 500 -> "服务暂时不可用，请稍后重试"
        else -> "请求失败（HTTP $code），请稍后重试"
    }

    private const val CODE_USERNAME_TAKEN = 40901
    private const val CODE_EMAIL_TAKEN = 40902
}
