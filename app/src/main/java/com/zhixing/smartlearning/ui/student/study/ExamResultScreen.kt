package com.zhixing.smartlearning.ui.student.study

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zhixing.smartlearning.R
import com.zhixing.smartlearning.data.model.ExamResult
import com.zhixing.smartlearning.data.model.ExamResultQuestion
import com.zhixing.smartlearning.data.repository.StudyRepository
import com.zhixing.smartlearning.ui.components.PageState
import com.zhixing.smartlearning.ui.components.PageStateContent
import com.zhixing.smartlearning.ui.student.home.SimpleTopBar
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 成绩详情报告：总分与及格情况、客观题正确率、逐题解析（正确答案 / 我的作答 / 得分 / 官方解析）。
 * 正式卷成绩未发布时展示「待发布」说明，不展示任何题目答案。
 */
@Composable
fun ExamResultScreen(
    attemptId: String,
    onBack: () -> Unit,
    onOpenScores: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var pageState by remember { mutableStateOf<PageState<ExamResult>>(PageState.Loading) }
    var notReleased by remember { mutableStateOf(false) }

    suspend fun load() {
        pageState = PageState.Loading
        notReleased = false
        try {
            pageState = PageState.Success(StudyRepository.getExamResult(attemptId))
        } catch (e: Exception) {
            val message = e.message.orEmpty()
            if (message.contains("发布") || message.contains("批阅")) {
                notReleased = true
                pageState = PageState.Empty
            } else {
                pageState = PageState.Error(e.message)
            }
        }
    }

    LaunchedEffect(attemptId) { load() }

    Column(modifier = modifier.fillMaxSize()) {
        SimpleTopBar(title = stringResource(R.string.study_result_title), onBack = onBack)
        if (notReleased) {
            NotReleasedContent(onOpenScores = onOpenScores)
        } else {
            PageStateContent(
                state = pageState,
                modifier = Modifier.fillMaxSize(),
                onRetry = { scope.launch { load() } }
            ) { result ->
                ExamResultContent(result = result, onOpenScores = onOpenScores)
            }
        }
    }
}

@Composable
private fun NotReleasedContent(onOpenScores: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(R.string.study_result_not_released),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(onClick = onOpenScores) {
            Text(text = stringResource(R.string.study_result_open_scores))
        }
    }
}

@Composable
private fun ExamResultContent(
    result: ExamResult,
    onOpenScores: () -> Unit
) {
    val objectiveQuestions = result.questions.filter { it.correct != null }
    val correctCount = objectiveQuestions.count { it.correct == true }
    val accuracy = if (objectiveQuestions.isEmpty()) {
        null
    } else {
        (correctCount * 100f / objectiveQuestions.size).roundToInt()
    }
    val passed = result.score?.let { it >= result.passScore }
    val hasWrongObjective = objectiveQuestions.any { it.correct == false }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = result.examTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = result.score?.toString() ?: stringResource(R.string.study_scores_pending),
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "/ ${result.totalScore}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }
                    if (result.score != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        val passedText = if (passed == true) {
                            stringResource(R.string.study_result_pass)
                        } else {
                            stringResource(R.string.study_result_fail)
                        }
                        Text(
                            text = passedText,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (passed == true) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(
                                    (if (passed == true) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error)
                                        .copy(alpha = 0.10f)
                                )
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        ScoreItem(
                            label = stringResource(R.string.study_result_objective),
                            value = result.objectiveScore.toString(),
                            modifier = Modifier.weight(1f)
                        )
                        ScoreItem(
                            label = stringResource(R.string.study_result_subjective),
                            value = result.subjectiveScore?.toString()
                                ?: stringResource(R.string.study_scores_pending),
                            modifier = Modifier.weight(1f)
                        )
                        ScoreItem(
                            label = accuracy?.let { stringResource(R.string.study_result_accuracy, it) }
                                ?: stringResource(R.string.study_result_accuracy, 0),
                            value = "${correctCount}/${objectiveQuestions.size}",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (!result.graded) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = stringResource(R.string.study_result_pending_grading),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        if (hasWrongObjective) {
            item {
                Text(
                    text = stringResource(R.string.study_result_wrong_book_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            Text(
                text = stringResource(R.string.study_result_question_analysis),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        items(result.questions.size) { index ->
            ResultQuestionCard(index = index, question = result.questions[index])
        }

        item {
            Button(
                onClick = onOpenScores,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(text = stringResource(R.string.study_result_open_scores))
            }
        }
    }
}

@Composable
private fun ScoreItem(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ResultQuestionCard(index: Int, question: ExamResultQuestion) {
    val correctColor = Color(0xFF2E7D32)
    val answerStateColor = when (question.correct) {
        true -> correctColor
        false -> MaterialTheme.colorScheme.error
        null -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val typeLabel = questionTypeLabel(
        com.zhixing.smartlearning.data.model.ExamQuestionType.fromWireValue(question.questionType)
    )
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${index + 1}. ${question.stem}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = typeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            AnswerRow(
                label = stringResource(R.string.study_result_my_answer),
                value = question.myAnswer?.takeIf { it.isNotBlank() }
                    ?: stringResource(R.string.study_result_none),
                valueColor = answerStateColor
            )
            question.correctAnswer?.takeIf { it.isNotBlank() }?.let { correctAnswer ->
                Spacer(modifier = Modifier.height(2.dp))
                AnswerRow(
                    label = stringResource(R.string.study_result_correct_answer),
                    value = correctAnswer,
                    valueColor = correctColor
                )
            }
            question.myScore?.let { score ->
                Spacer(modifier = Modifier.height(2.dp))
                AnswerRow(
                    label = stringResource(R.string.study_result_score_short),
                    value = "$score / ${question.score}",
                    valueColor = MaterialTheme.colorScheme.onBackground
                )
            }
            question.analysis?.takeIf { it.isNotBlank() }?.let { analysis ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${stringResource(R.string.study_result_analysis)}：$analysis",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AnswerRow(label: String, value: String, valueColor: Color) {
    Row {
        Text(
            text = "$label：",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = valueColor
        )
    }
}
