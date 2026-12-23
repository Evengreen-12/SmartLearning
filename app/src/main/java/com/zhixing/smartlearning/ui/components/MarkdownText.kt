package com.zhixing.smartlearning.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 轻量 Markdown 渲染：标题、加粗、行内代码、代码块、有序/无序列表、引用。
 *
 * 只覆盖大模型回答里真实出现的语法子集，避免引入完整 Markdown 解析库；
 * 未识别的行按普通段落渲染，保证不会丢内容。
 */
@Composable
fun MarkdownText(
    markdown: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified
) {
    val blocks = remember(markdown) { parseMarkdown(markdown) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Heading -> Text(
                    text = inline(block.text),
                    style = if (block.level <= 2) {
                        MaterialTheme.typography.titleSmall
                    } else {
                        MaterialTheme.typography.bodyMedium
                    },
                    fontWeight = FontWeight.Bold,
                    color = color
                )

                is MdBlock.Paragraph -> Text(
                    text = inline(block.text),
                    style = MaterialTheme.typography.bodyMedium,
                    color = color
                )

                is MdBlock.Bullet -> Row(verticalAlignment = androidx.compose.ui.Alignment.Top) {
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodyMedium,
                        color = color,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    Text(
                        text = inline(block.text),
                        style = MaterialTheme.typography.bodyMedium,
                        color = color
                    )
                }

                is MdBlock.Ordered -> Row(verticalAlignment = androidx.compose.ui.Alignment.Top) {
                    Text(
                        text = "${block.index}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = color,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    Text(
                        text = inline(block.text),
                        style = MaterialTheme.typography.bodyMedium,
                        color = color
                    )
                }

                is MdBlock.Quote -> Row {
                    Box(
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                            .clip(RoundedCornerShape(1.dp))
                    ) {
                        Text(text = " ", style = MaterialTheme.typography.bodySmall)
                    }
                    Text(
                        text = inline(block.text),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                is MdBlock.Code -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF1E2430))
                        .padding(10.dp)
                ) {
                    if (block.language.isNotBlank()) {
                        Text(
                            text = block.language,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF8FB6FF)
                        )
                    }
                    Text(
                        text = block.code,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            lineHeight = 18.sp
                        ),
                        color = Color(0xFFE6EDF7),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    )
                }
            }
        }
    }
}

/** 行内样式：**加粗**、`行内代码`。 */
private fun inline(raw: String): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < raw.length) {
        val bold = raw.indexOf("**", i)
        val code = raw.indexOf('`', i)
        val next = listOf(bold, code).filter { it >= 0 }.minOrNull() ?: -1
        if (next < 0) {
            append(raw.substring(i))
            break
        }
        if (next > i) append(raw.substring(i, next))
        if (next == bold) {
            val end = raw.indexOf("**", next + 2)
            if (end < 0) {
                append(raw.substring(next))
                break
            }
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                append(raw.substring(next + 2, end))
            }
            i = end + 2
        } else {
            val end = raw.indexOf('`', next + 1)
            if (end < 0) {
                append(raw.substring(next))
                break
            }
            withStyle(
                SpanStyle(
                    fontFamily = FontFamily.Monospace,
                    background = Color(0x1A2E7BC8)
                )
            ) {
                append(raw.substring(next + 1, end))
            }
            i = end + 1
        }
    }
}

private sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
    data class Bullet(val text: String) : MdBlock
    data class Ordered(val index: Int, val text: String) : MdBlock
    data class Quote(val text: String) : MdBlock
    data class Code(val language: String, val code: String) : MdBlock
}

private val headingRegex = Regex("^(#{1,6})\\s+(.*)$")
private val bulletRegex = Regex("^[-*+]\\s+(.*)$")
private val orderedRegex = Regex("^(\\d+)[.)]\\s+(.*)$")

private fun parseMarkdown(markdown: String): List<MdBlock> {
    val blocks = mutableListOf<MdBlock>()
    val paragraph = StringBuilder()
    val code = StringBuilder()
    var inCode = false
    var codeLang = ""

    fun flushParagraph() {
        if (paragraph.isNotEmpty()) {
            blocks.add(MdBlock.Paragraph(paragraph.toString().trim()))
            paragraph.clear()
        }
    }

    markdown.replace("\r\n", "\n").split("\n").forEach { rawLine ->
        val line = rawLine.trimEnd()
        if (line.trimStart().startsWith("```")) {
            if (inCode) {
                blocks.add(MdBlock.Code(codeLang, code.toString().trimEnd()))
                code.clear()
                codeLang = ""
                inCode = false
            } else {
                flushParagraph()
                inCode = true
                codeLang = line.trim().removePrefix("```").trim()
            }
            return@forEach
        }
        if (inCode) {
            code.append(line).append('\n')
            return@forEach
        }
        val trimmed = line.trim()
        when {
            trimmed.isEmpty() -> flushParagraph()

            headingRegex.matches(trimmed) -> {
                flushParagraph()
                val match = headingRegex.find(trimmed)!!
                blocks.add(MdBlock.Heading(match.groupValues[1].length, match.groupValues[2]))
            }

            trimmed == "---" || trimmed == "***" -> flushParagraph()

            bulletRegex.matches(trimmed) -> {
                flushParagraph()
                blocks.add(MdBlock.Bullet(bulletRegex.find(trimmed)!!.groupValues[1]))
            }

            orderedRegex.matches(trimmed) -> {
                flushParagraph()
                val match = orderedRegex.find(trimmed)!!
                blocks.add(MdBlock.Ordered(match.groupValues[1].toInt(), match.groupValues[2]))
            }

            trimmed.startsWith(">") -> {
                flushParagraph()
                blocks.add(MdBlock.Quote(trimmed.removePrefix(">").trim()))
            }

            else -> {
                if (paragraph.isNotEmpty()) paragraph.append('\n')
                paragraph.append(line)
            }
        }
    }
    if (code.isNotEmpty()) blocks.add(MdBlock.Code(codeLang, code.toString().trimEnd()))
    flushParagraph()
    return blocks
}

