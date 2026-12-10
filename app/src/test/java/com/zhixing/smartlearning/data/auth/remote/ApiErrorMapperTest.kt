package com.zhixing.smartlearning.data.auth.remote

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class ApiErrorMapperTest {

    private fun httpException(code: Int, body: String): HttpException {
        val responseBody = body.toResponseBody("application/json; charset=utf-8".toMediaType())
        return HttpException(retrofit2.Response.error<Any>(code, responseBody))
    }

    @Test
    fun `业务错误解析后端中文消息`() {
        val error = ApiErrorMapper.toError(
            httpException(401, """{"code":40101,"message":"用户名或密码错误","detail":null}""")
        )
        assertEquals("用户名或密码错误", error.message)
        assertTrue(error.fieldErrors.isEmpty())
    }

    @Test
    fun `409 用户名重复映射到用户名字段`() {
        val error = ApiErrorMapper.toError(
            httpException(409, """{"code":40901,"message":"用户名已存在","detail":null}""")
        )
        assertEquals("用户名已存在", error.fieldErrors["username"])
    }

    @Test
    fun `409 邮箱重复映射到邮箱字段`() {
        val error = ApiErrorMapper.toError(
            httpException(409, """{"code":40902,"message":"邮箱已被注册","detail":null}""")
        )
        assertEquals("邮箱已被注册", error.fieldErrors["email"])
    }

    @Test
    fun `422 字段校验错误映射到对应输入框`() {
        val body = """{"code":1001,"message":"请求参数校验失败","detail":[
            {"loc":["body","username"],"msg":"用户名仅允许小写字母、数字、下划线","type":"value_error"},
            {"loc":["body","email"],"msg":"value is not a valid email address","type":"value_error.email"}
        ]}"""
        val error = ApiErrorMapper.toError(httpException(422, body))
        assertEquals("用户名仅允许小写字母、数字、下划线", error.fieldErrors["username"])
        assertEquals("value is not a valid email address", error.fieldErrors["email"])
    }

    @Test
    fun `网络异常返回友好提示`() {
        assertEquals("无法连接服务器，请检查网络连接", ApiErrorMapper.toError(UnknownHostException()).message)
        assertEquals("请求超时，请稍后重试", ApiErrorMapper.toError(SocketTimeoutException()).message)
        assertEquals("网络异常，请稍后重试", ApiErrorMapper.toError(IOException()).message)
    }

    @Test
    fun `服务器异常优先使用后端消息`() {
        val error = ApiErrorMapper.toError(
            httpException(500, """{"code":1000,"message":"服务器内部错误","detail":null}""")
        )
        assertEquals("服务器内部错误", error.message)
    }

    @Test
    fun `无法解析的响应回落到通用提示`() {
        val error = ApiErrorMapper.toError(httpException(500, "not a json"))
        assertEquals("服务暂时不可用，请稍后重试", error.message)
    }

    @Test
    fun `401 判定`() {
        val unauthorized = httpException(401, """{"code":40103,"message":"令牌已过期","detail":null}""")
        assertTrue(ApiErrorMapper.isUnauthorized(unauthorized))
        val badRequest = httpException(400, """{"code":40001,"message":"验证码错误","detail":null}""")
        assertFalse(ApiErrorMapper.isUnauthorized(badRequest))
    }
}
