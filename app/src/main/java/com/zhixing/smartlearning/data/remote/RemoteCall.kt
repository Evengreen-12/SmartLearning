package com.zhixing.smartlearning.data.remote

import com.zhixing.smartlearning.data.auth.remote.ApiErrorMapper
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException

/**
 * 统一包装业务请求：网络 / HTTP 异常转换为面向用户的中文错误信息，
 * 页面捕获后直接把 message 展示为错误态，不暴露堆栈或原始响应。
 */
internal suspend fun <T> apiCall(block: suspend () -> T): T = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (e: Throwable) {
    throw IllegalStateException(ApiErrorMapper.toError(e).message, e)
}

/** 404 视为「无此资源」，用于详情类页面的空态判断。 */
internal suspend fun <T> apiCallOrNull(block: suspend () -> T): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (e: HttpException) {
    if (e.code() == 404) null else throw IllegalStateException(ApiErrorMapper.toError(e).message, e)
} catch (e: Throwable) {
    throw IllegalStateException(ApiErrorMapper.toError(e).message, e)
}

/** 服务端资源 ID 为数字字符串，非法值视为页面参数错误。 */
internal fun String.toRemoteId(): Long =
    toLongOrNull() ?: throw IllegalStateException("资源标识无效，请返回后重试")
