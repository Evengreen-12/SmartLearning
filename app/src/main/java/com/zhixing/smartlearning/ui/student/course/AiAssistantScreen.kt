package com.zhixing.smartlearning.ui.student.course

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zhixing.smartlearning.R
import com.zhixing.smartlearning.ui.components.MarkdownText
import com.zhixing.smartlearning.data.repository.AiRepository
import com.zhixing.smartlearning.ui.student.home.SimpleTopBar
import kotlinx.coroutines.launch

private data class AiChatMessage(
    val content: String,
    val fromUser: Boolean,
    val failed: Boolean = false
)

/**
 * AI 课程助教：对话内容来自服务端（DeepSeek）。
 * 未配置 AI_BASE_URL / AI_API_KEY / AI_MODEL 时，服务端返回 50301，这里如实展示错误。
 */
@Composable
fun AiAssistantScreen(
    courseId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    var messages by remember { mutableStateOf<List<AiChatMessage>>(emptyList()) }
    var input by rememberSaveable { mutableStateOf("") }
    var conversationId by rememberSaveable { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }
    val sendFailedText = stringResource(R.string.ai_assistant_failed)

    fun send() {
        //拿输入框文字，去首尾空格
        val text = input.trim()
        //空内容不发；正在发送就忽略，防重复点击
        if (text.isEmpty() || sending) return
        input = ""
        //先把用户问题加进聊天列表，立刻上屏
        messages = messages + AiChatMessage(text, fromUser = true)
        //标记“发送中”，按钮变禁用、显示“思考中”
        sending = true

        //启动协程，去后台发网络请求
        scope.launch {
            try {
                //调用仓库层，拿到回答
                val reply = AiRepository.chat(courseId, text, conversationId)
                conversationId = reply.conversationId
                messages = messages + AiChatMessage(reply.answer, fromUser = false)
            } catch (e: Exception) {
                messages = messages + AiChatMessage(
                    e.message?.takeIf { it.isNotBlank() } ?: sendFailedText,
                    fromUser = false,
                    failed = true
                )
            } finally {
                sending = false
            }
        }
    }

    LaunchedEffect(messages.size, sending) {
        val lastIndex = messages.size
        if (lastIndex >= 0) {
            listState.animateScrollToItem(lastIndex)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = { SimpleTopBar(title = stringResource(R.string.ai_assistant_title), onBack = onBack) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    AssistantBubble(
                        text = stringResource(R.string.ai_assistant_welcome),
                        fromUser = false,
                        failed = false
                    )
                }
                items(messages) { message ->
                    AssistantBubble(
                        text = message.content,
                        fromUser = message.fromUser,
                        failed = message.failed
                    )
                }
                if (sending) {
                    item {
                        Text(
                            text = stringResource(R.string.ai_assistant_thinking),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text(text = stringResource(R.string.ai_assistant_input_hint)) },
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { send() },
                    enabled = input.isNotBlank() && !sending,
                    modifier = Modifier.padding(start = 10.dp)
                ) {
                    Text(text = stringResource(R.string.ai_assistant_send))
                }
            }
        }
    }
}

@Composable
private fun AssistantBubble(text: String, fromUser: Boolean, failed: Boolean) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (fromUser) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Card(
            modifier = Modifier.widthIn(max = 300.dp),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (fromUser) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surface
                }
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
val bubbleColor = when {
                fromUser -> MaterialTheme.colorScheme.onPrimary
                failed -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.onSurface
            }
            if (fromUser) {
                Text(
                    text = text,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Normal,
                    color = bubbleColor
                )
            } else {
                // 大模型回答按 Markdown 渲染（标题 / 列表 / 代码块），避免直接暴露 ### 与 ``` 语法
                MarkdownText(
                    markdown = text,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    color = bubbleColor
                )
            }
        }
    }
}

