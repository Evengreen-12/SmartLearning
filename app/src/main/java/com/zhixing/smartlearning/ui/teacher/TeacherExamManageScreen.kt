package com.zhixing.smartlearning.ui.teacher

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhixing.smartlearning.data.repository.TeacherRepository
import com.zhixing.smartlearning.data.model.TeacherCourse
import com.zhixing.smartlearning.data.model.TeacherExam
import com.zhixing.smartlearning.data.model.TeacherExamStatus
import com.zhixing.smartlearning.data.model.TeacherQuestion
import com.zhixing.smartlearning.ui.components.PageState
import com.zhixing.smartlearning.ui.components.PageStateContent
import com.zhixing.smartlearning.ui.components.ZhxConfirmDialog
import com.zhixing.smartlearning.ui.student.home.SimpleTopBar
import kotlinx.coroutines.launch

private data class ExamManageData(
    val exams: List<TeacherExam>,
    val courses: List<TeacherCourse>,
    val questions: List<TeacherQuestion>
)

/** T06 考试管理：考试列表、创建考试（选题/时长/总分）、发布与成绩查看。 */
@Composable
fun TeacherExamManageScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var pageState by remember { mutableStateOf<PageState<ExamManageData>>(PageState.Loading) }
    var showCreate by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var attemptsExamId by remember { mutableStateOf<String?>(null) }
    var gradingAttemptId by remember { mutableStateOf<String?>(null) }
    var unpublishTarget by remember { mutableStateOf<TeacherExam?>(null) }

    suspend fun load() {
        try {
            val exams = TeacherRepository.getExams()
            val courses = TeacherRepository.getCourses()
            val questions = TeacherRepository.getQuestions()
            pageState = PageState.Success(ExamManageData(exams, courses, questions))
        } catch (e: Exception) {
            pageState = PageState.Error(e.message)
        }
    }

    LaunchedEffect(Unit) { load() }

    Column(modifier = modifier.fillMaxSize()) {
        SimpleTopBar(title = "考试管理", onBack = onBack)
        PageStateContent(
            state = pageState,
            modifier = Modifier.fillMaxSize(),
            onRetry = { scope.launch { load() } }
        ) { data ->
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "共 ${data.exams.size} 场考试",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            message = null
                            showCreate = true
                        },
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(text = "创建考试")
                    }
                }
                message?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                    )
                }
                if (data.exams.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "暂无考试，点击右上角创建考试",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(data.exams, key = { it.id }) { exam ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = exam.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = exam.status.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (exam.status == TeacherExamStatus.PUBLISHED) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = exam.courseTitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "${exam.durationMinutes} 分钟 · 满分 ${exam.totalScore} 分 · ${exam.questionIds.size} 道题 · ${exam.attempts.size} 人提交",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        TextButton(onClick = { attemptsExamId = exam.id }) {
                                            Text(text = "查看成绩")
                                        }
                                        when (exam.status) {
                                            TeacherExamStatus.DRAFT -> {
                                                TextButton(
                                                    onClick = {
                                                        scope.launch {
                                                            val ok = TeacherRepository.publishExam(exam.id)
                                                            message = if (ok) null else "发布前请至少选择一道题目"
                                                            load()
                                                        }
                                                    }
                                                ) {
                                                    Text(text = "发布")
                                                }
                                            }

                                            TeacherExamStatus.PUBLISHED -> {
                                                if (exam.attempts.isNotEmpty()) {
                                                    if (exam.resultReleased) {
                                                        Text(
                                                            text = "成绩已发布",
                                                            style = MaterialTheme.typography.labelLarge,
                                                            color = MaterialTheme.colorScheme.primary
                                                        )
                                                    } else {
                                                        TextButton(onClick = {
                                                            scope.launch {
                                                                try {
                                                                    TeacherRepository.releaseExamResult(exam.id)
                                                                    message = "成绩已发布，学生现在可以看到分数与解析"
                                                                } catch (e: Exception) {
                                                                    message = e.message
                                                                }
                                                                load()
                                                            }
                                                        }) {
                                                            Text(text = "发布成绩")
                                                        }
                                                    }
                                                }
                                                TextButton(onClick = { unpublishTarget = exam }) {
                                                    Text(text = "撤回", color = MaterialTheme.colorScheme.error)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        val data = (pageState as? PageState.Success)?.data
        if (data != null) {
            ExamCreateDialog(
                courses = data.courses,
                questions = data.questions,
                onDismiss = { showCreate = false },
                onSave = { title, courseId, duration, score, questionIds, publishNow ->
                    scope.launch {
                        TeacherRepository.createExam(title, courseId, duration, score, questionIds, publishNow)
                        showCreate = false
                        load()
                    }
                }
            )
        }
    }

    attemptsExamId?.let { examId ->
        val exam = (pageState as? PageState.Success)?.data?.exams?.firstOrNull { it.id == examId }
        if (exam != null) {
            AlertDialog(
                onDismissRequest = { attemptsExamId = null },
                title = { Text(text = "${exam.title} · 成绩") },
                text = {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 400.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (exam.attempts.isEmpty()) {
                            Text(
                                text = "暂无学生提交记录",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            exam.attempts.forEach { attempt ->
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = attempt.studentName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = if (attempt.graded) {
                                                "${attempt.score}/${attempt.totalScore}"
                                            } else {
                                                "待批阅 · 客观题 ${attempt.objectiveScore}"
                                            },
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (attempt.graded) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.error
                                            }
                                        )
                                    }
                                    Text(
                                        text = "${attempt.submittedAt} · 用时 ${attempt.durationMinutes} 分钟",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        TextButton(onClick = {
                                            gradingAttemptId = attempt.id
                                        }) {
                                            Text(text = "批阅")
                                        }
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { attemptsExamId = null }) { Text(text = "关闭") }
                },
                containerColor = MaterialTheme.colorScheme.surface
            )
        }
    }

    gradingAttemptId?.let { attemptId ->
        TeacherGradeDialog(
            attemptId = attemptId,
            onDismiss = { gradingAttemptId = null },
            onSaved = {
                gradingAttemptId = null
                scope.launch { load() }
            }
        )
    }

    unpublishTarget?.let { target ->
        ZhxConfirmDialog(
            title = "撤回考试",
            message = "确定要撤回《${target.title}》吗？撤回后学生端将不再展示该考试。",
            confirmText = "确定",
            dismissText = "取消",
            onConfirm = {
                unpublishTarget = null
                scope.launch {
                    TeacherRepository.unpublishExam(target.id)
                    load()
                }
            },
            onDismiss = { unpublishTarget = null }
        )
    }
}

@Composable
private fun ExamCreateDialog(
    courses: List<TeacherCourse>,
    questions: List<TeacherQuestion>,
    onDismiss: () -> Unit,
    onSave: (title: String, courseId: String, duration: Int, score: Int, questionIds: List<String>, publishNow: Boolean) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var courseId by remember { mutableStateOf(courses.firstOrNull()?.id.orEmpty()) }
    var durationText by remember { mutableStateOf("30") }
    var scoreText by remember { mutableStateOf("100") }
    var selectedQuestionIds by remember { mutableStateOf(setOf<String>()) }
    var error by remember { mutableStateOf<String?>(null) }

    val courseQuestions = questions.filter { it.courseId == courseId && it.enabled }

    fun validate(): Boolean {
        val duration = durationText.toIntOrNull()
        val score = scoreText.toIntOrNull()
        error = when {
            title.trim().isEmpty() -> "请输入考试名称"
            courseId.isBlank() -> "请选择课程"
            duration == null || duration <= 0 -> "请输入有效考试时长"
            score == null || score <= 0 -> "请输入有效总分"
            selectedQuestionIds.isEmpty() -> "请至少选择一道题目"
            else -> null
        }
        return error == null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "创建考试") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 500.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        error = null
                    },
                    label = { Text(text = "考试名称") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium
                )
                Text(
                    text = "所属课程",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(courses) { course ->
                        FilterChip(
                            selected = courseId == course.id,
                            onClick = {
                                courseId = course.id
                                selectedQuestionIds = emptySet()
                            },
                            label = { Text(text = course.title) },
                            colors = teacherFilterChipColors()
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = durationText,
                        onValueChange = { durationText = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text(text = "时长（分钟）") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium
                    )
                    OutlinedTextField(
                        value = scoreText,
                        onValueChange = { scoreText = it.filter { ch -> ch.isDigit() }.take(4) },
                        label = { Text(text = "总分") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        shape = MaterialTheme.shapes.medium
                    )
                }
                Text(
                    text = "选择题目（${selectedQuestionIds.size} 题）",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (courseQuestions.isEmpty()) {
                    Text(
                        text = "该课程暂无可选题目，请先在题库中新增",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    courseQuestions.forEach { question ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = question.id in selectedQuestionIds,
                                onCheckedChange = { checked ->
                                    selectedQuestionIds = if (checked) {
                                        selectedQuestionIds + question.id
                                    } else {
                                        selectedQuestionIds - question.id
                                    }
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = question.stem,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${question.type.label} · ${question.knowledgeTag}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                if (error != null) {
                    Text(
                        text = error!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Row {
                TextButton(
                    onClick = {
                        if (validate()) {
                            onSave(
                                title.trim(), courseId, durationText.toInt(), scoreText.toInt(),
                                selectedQuestionIds.toList(), false
                            )
                        }
                    }
                ) {
                    Text(text = "保存草稿")
                }
                TextButton(
                    onClick = {
                        if (validate()) {
                            onSave(
                                title.trim(), courseId, durationText.toInt(), scoreText.toInt(),
                                selectedQuestionIds.toList(), true
                            )
                        }
                    }
                ) {
                    Text(text = "发布")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(text = "取消") }
        },
        containerColor = MaterialTheme.colorScheme.surface
    )
}
