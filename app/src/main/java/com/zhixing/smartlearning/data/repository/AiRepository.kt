package com.zhixing.smartlearning.data.repository

import com.zhixing.smartlearning.data.remote.AiChatRequest
import com.zhixing.smartlearning.data.remote.StudentServiceLocator
import com.zhixing.smartlearning.data.remote.apiCall
import com.zhixing.smartlearning.data.remote.toRemoteId

/** AI 助教回复 */
data class AiReply(
    val conversationId: String,
    val answer: String
)

/**
 * AI 课程助教：由服务端调用大模型（DeepSeek），客户端不持有任何 API Key。
 * 未配置或上游失败时抛出服务端错误信息，界面如实提示，不伪造回答。
 */

object AiRepository {

    private val api get() = StudentServiceLocator.api

    suspend fun chat(
        courseId: String?,
        message: String,
        conversationId: String?,
        lessonId: String? = null
    ): AiReply {
        val dto = apiCall {
            api.aiChat(
            // 组装请求 = 把页面数据翻译成服务器接口要求的“标准信封”（JSON 的字段名 + 类型 + 空值规则）
                AiChatRequest(
                    //“"3" → 3L”
                    courseId = courseId?.takeIf { it.isNotBlank() }?.toRemoteId(),
                    lessonId = lessonId?.takeIf { it.isNotBlank() }?.toRemoteId(),
                    conversationId = conversationId?.toRemoteId(),
                    message = message.trim()
                )
            )
        }
        return AiReply(
            conversationId = dto.conversationId.toString(),
            answer = dto.answer.orEmpty()
        )
    }
}
