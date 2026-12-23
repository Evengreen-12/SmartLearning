package com.zhixing.smartlearning.ui.teacher

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.zhixing.smartlearning.data.remote.AttemptResultDto
import com.zhixing.smartlearning.data.remote.ResultQuestionDto
import com.zhixing.smartlearning.data.repository.TeacherRepository
import kotlinx.coroutines.launch

/**
 * 教师批阅弹窗：展示学生答卷，客观题自动判分，主观题（填空/简答）由教师录入得分。
 * 保存后可选择同时向学生发布成绩。使用自绘 Dialog + imePadding，保证键盘弹出时按钮始终可见。
 */
@Composable
fun TeacherGradeDialog(
    attemptId: String,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<AttemptResultDto?>(null) }
    var scores by remember { mutableStateOf<Map<Long, String>>(emptyMap()) }
    var release by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(attemptId) {
        try {
            val dto = TeacherRepository.getAttemptForGrading(attemptId)
            result = dto
            scores = dto.questions.filter { it.isSubjective() }
                .associate { it.questionId to ((it.myScore ?: 0).toString()) }
            loading = false
        } catch (e: Exception) {
            error = e.message
            loading = false
        }
    }

    Dialog(
        onDismissRequest = { if (!saving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .imePadding(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "批阅答卷",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when {
                        loading -> Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center
                        ) { CircularProgressIndicator() }

                        error != null -> Text(
                            text = error!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )

                        result != null -> {
                            val data = result!!
                            val subjectiveCount = data.questions.count { it.isSubjective() }
                            Text(
                                text = "${data.examTitle ?: "考试"} · 客观题 ${data.objectiveScore} 分",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "总分 ${data.totalScore} 分 · 主观题 $subjectiveCount 道待评分" +
                                    (data.score?.let { " · 当前得分 $it 分" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            data.questions.forEachIndexed { index, question ->
                                QuestionGradeBlock(
                                    index = index,
                                    question = question,
                                    scoreText = scores[question.questionId].orEmpty(),
                                    onScoreChange = { value ->
                                        scores = scores + (question.questionId to value)
                                    }
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { release = !release }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(checked = release, onCheckedChange = { release = it })
                                Text(
                                    text = "保存后立即向学生发布成绩",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss, enabled = !saving) { Text(text = "取消") }
                    Spacer(modifier = Modifier.widthIn(min = 8.dp))
                    TextButton(
                        enabled = !saving && result != null,
                        onClick = {
                            val data = result ?: return@TextButton
                            val parsed = mutableListOf<Pair<String, Int>>()
                            for ((questionId, text) in scores) {
                                val value = text.toIntOrNull()
                                if (value == null || value < 0) {
                                    error = "主观题得分需为不小于 0 的整数"
                                    return@TextButton
                                }
                                val max = data.questions.firstOrNull { it.questionId == questionId }?.score ?: 0
                                if (value > max) {
                                    error = "得分不能超过该题满分 $max 分"
                                    return@TextButton
                                }
                                parsed.add(questionId.toString() to value)
                            }
                            saving = true
                            error = null
                            scope.launch {
                                try {
                                    TeacherRepository.gradeAttempt(attemptId, parsed, release)
                                    saving = false
                                    onSaved()
                                    onDismiss()
                                } catch (e: Exception) {
                                    error = e.message
                                    saving = false
                                }
                            }
                        }
                    ) {
                        Text(text = if (saving) "保存中…" else "保存批阅")
                    }
                }
            }
        }
    }
}

@Composable
private fun QuestionGradeBlock(
    index: Int,
    question: ResultQuestionDto,
    scoreText: String,
    onScoreChange: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(
            text = "${index + 1}. ${question.stem.orEmpty()}",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "我的答案：${question.myAnswer?.takeIf { it.isNotBlank() } ?: "未作答"}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (question.isSubjective()) {
            Text(
                text = "参考答案：${question.correctAnswer?.takeIf { it.isNotBlank() } ?: "无"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
            OutlinedTextField(
                value = scoreText,
                onValueChange = { value -> onScoreChange(value.filter { it.isDigit() }.take(3)) },
                label = { Text(text = "得分（满分 ${question.score} 分）") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = MaterialTheme.shapes.medium
            )
        } else {
            Text(
                text = "系统判分：${if (question.correct == true) "正确" else "错误"} · 得分 ${question.myScore ?: 0}/${question.score}",
                style = MaterialTheme.typography.bodySmall,
                color = if (question.correct == true) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.error
            )
        }
    }
}

private fun ResultQuestionDto.isSubjective(): Boolean =
    questionType == "short" || questionType == "blank"
