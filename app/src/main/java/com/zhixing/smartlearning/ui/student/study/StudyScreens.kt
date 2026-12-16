package com.zhixing.smartlearning.ui.student.study

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhixing.smartlearning.R
import com.zhixing.smartlearning.data.mock.MockStudyRepository
import com.zhixing.smartlearning.data.model.ExamInfo
import com.zhixing.smartlearning.data.model.ExamQuestion
import com.zhixing.smartlearning.data.model.ExamStatus
import com.zhixing.smartlearning.data.model.LiveSession
import com.zhixing.smartlearning.data.model.LiveStatus
import com.zhixing.smartlearning.data.model.ScoreRecord
import com.zhixing.smartlearning.data.model.WrongQuestion
import com.zhixing.smartlearning.ui.components.PageState
import com.zhixing.smartlearning.ui.components.PageStateContent
import com.zhixing.smartlearning.ui.student.home.SimpleTopBar
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** 在线考试列表：待参加可进入答题，已完成可跳转成绩中心。 */
@Composable
fun ExamListScreen(
    onBack: () -> Unit,
    onStartExam: (String) -> Unit,
    onOpenScores: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var pageState by remember { mutableStateOf<PageState<List<ExamInfo>>>(PageState.Loading) }

    suspend fun load() {
        pageState = PageState.Loading
        try {
            val exams = MockStudyRepository.getExams()
            pageState = if (exams.isEmpty()) PageState.Empty else PageState.Success(exams)
        } catch (e: Exception) {
            pageState = PageState.Error(e.message)
        }
    }

    LaunchedEffect(Unit) { load() }

    Column(modifier = modifier.fillMaxSize()) {
        SimpleTopBar(title = stringResource(R.string.study_exams_title), onBack = onBack)
        PageStateContent(
            state = pageState,
            modifier = Modifier.fillMaxSize(),
            onRetry = { scope.launch { load() } }
        ) { exams ->
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(exams, key = { it.id }) { exam ->
                    val completed = exam.status == ExamStatus.COMPLETED
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (completed) onOpenScores() else onStartExam(exam.id)
                            },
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
                                    text = stringResource(
                                        if (completed) R.string.study_exam_status_completed
                                        else R.string.study_exam_status_available
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (completed) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.error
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
                                text = "${stringResource(R.string.study_exam_questions, exam.questionCount)} · ${
                                    stringResource(R.string.study_exam_duration, exam.durationMinutes)
                                }" + (exam.score?.let { " · ${it} 分" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 在线考试答题页：单选作答、上一题 / 下一题、提交后本地计分。 */
@Composable
fun ExamTakingScreen(
    examId: String,
    onBack: () -> Unit,
    onOpenScores: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var pageState by remember { mutableStateOf<PageState<List<ExamQuestion>>>(PageState.Loading) }
    var exam by remember { mutableStateOf<ExamInfo?>(null) }
    var answers by remember { mutableStateOf<List<Int>>(emptyList()) }
    var currentIndex by rememberSaveable { mutableIntStateOf(0) }
    var resultRecord by remember { mutableStateOf<ScoreRecord?>(null) }
    val unansweredText = stringResource(R.string.study_exam_unanswered)

    suspend fun load() {
        pageState = PageState.Loading
        try {
            val examInfo = MockStudyRepository.getExam(examId)
            val questions = MockStudyRepository.getExamQuestions(examId)
            exam = examInfo
            answers = List(questions.size) { -1 }
            currentIndex = 0
            pageState = if (questions.isEmpty()) PageState.Empty else PageState.Success(questions)
        } catch (e: Exception) {
            pageState = PageState.Error(e.message)
        }
    }

    LaunchedEffect(examId) { load() }

    fun selectOption(questionIndex: Int, optionIndex: Int) {
        answers = answers.toMutableList().also { it[questionIndex] = optionIndex }
    }

    fun submit() {
        if (answers.any { it < 0 }) {
            scope.launch { snackbarHostState.showSnackbar(unansweredText) }
            return
        }
        scope.launch {
            resultRecord = MockStudyRepository.submitExam(examId, answers)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = { SimpleTopBar(title = stringResource(R.string.study_exam_taking_title), onBack = onBack) }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            PageStateContent(
                state = pageState,
                modifier = Modifier.fillMaxSize(),
                onRetry = { scope.launch { load() } }
            ) { questions ->
                val safeIndex = currentIndex.coerceIn(0, questions.lastIndex)
                val question = questions[safeIndex]
                val selected = answers.getOrNull(safeIndex) ?: -1
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    exam?.let { info ->
                        Text(
                            text = info.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                    Text(
                        text = stringResource(R.string.study_exam_progress, safeIndex + 1, questions.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { (safeIndex + 1).toFloat() / questions.size },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.primaryContainer
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "${safeIndex + 1}. ${question.stem}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            question.options.forEachIndexed { optionIndex, option ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { selectOption(safeIndex, optionIndex) }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    RadioButton(
                                        selected = selected == optionIndex,
                                        onClick = { selectOption(safeIndex, optionIndex) }
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = option,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = { if (safeIndex > 0) currentIndex = safeIndex - 1 },
                            enabled = safeIndex > 0,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(text = stringResource(R.string.study_exam_prev))
                        }
                        if (safeIndex < questions.lastIndex) {
                            Button(
                                onClick = { currentIndex = safeIndex + 1 },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(text = stringResource(R.string.study_exam_next))
                            }
                        } else {
                            Button(
                                onClick = { submit() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(text = stringResource(R.string.study_exam_submit))
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }
        }
    }

    resultRecord?.let { record ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text(text = stringResource(R.string.study_exam_result_title)) },
            text = {
                Text(
                    text = stringResource(
                        R.string.study_exam_result_score,
                        record.score,
                        record.totalScore
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        resultRecord = null
                        onOpenScores()
                    }
                ) {
                    Text(text = stringResource(R.string.study_exam_view_scores))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        resultRecord = null
                        onBack()
                    }
                ) {
                    Text(text = stringResource(R.string.study_exam_back_list))
                }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }
}

/** 成绩中心：概览 + 考试记录列表。 */
@Composable
fun ScoreCenterScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var pageState by remember { mutableStateOf<PageState<List<ScoreRecord>>>(PageState.Loading) }

    suspend fun load() {
        pageState = PageState.Loading
        try {
            pageState = PageState.Success(MockStudyRepository.getScoreRecords())
        } catch (e: Exception) {
            pageState = PageState.Error(e.message)
        }
    }

    LaunchedEffect(Unit) { load() }

    Column(modifier = modifier.fillMaxSize()) {
        SimpleTopBar(title = stringResource(R.string.study_scores_title), onBack = onBack)
        PageStateContent(
            state = pageState,
            modifier = Modifier.fillMaxSize(),
            onRetry = { scope.launch { load() } }
        ) { records ->
            if (records.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.study_scores_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        ScoreOverviewCard(records = records)
                    }
                    items(records, key = { it.id }) { record ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = record.examTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = record.courseTitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = stringResource(
                                            R.string.study_scores_meta,
                                            record.durationMinutes,
                                            record.submittedAt
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${record.score}",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "/${record.totalScore}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreOverviewCard(records: List<ScoreRecord>) {
    val average = (records.map { it.score }.average()).roundToInt()
    val highest = records.maxOfOrNull { it.score } ?: 0
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp, horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            ScoreStat(value = records.size.toString(), label = stringResource(R.string.study_scores_count))
            ScoreStat(value = average.toString(), label = stringResource(R.string.study_scores_average))
            ScoreStat(value = highest.toString(), label = stringResource(R.string.study_scores_highest))
        }
    }
}

@Composable
private fun ScoreStat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** 错题中心：按课程筛选错题，展示答案与解析。 */
@Composable
fun WrongAnswersScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var pageState by remember { mutableStateOf<PageState<List<WrongQuestion>>>(PageState.Loading) }
    var selectedCourse by rememberSaveable { mutableStateOf<String?>(null) }

    suspend fun load() {
        pageState = PageState.Loading
        try {
            val list = MockStudyRepository.getWrongQuestions()
            pageState = if (list.isEmpty()) PageState.Empty else PageState.Success(list)
        } catch (e: Exception) {
            pageState = PageState.Error(e.message)
        }
    }

    LaunchedEffect(Unit) { load() }

    Column(modifier = modifier.fillMaxSize()) {
        SimpleTopBar(title = stringResource(R.string.study_wrong_title), onBack = onBack)
        PageStateContent(
            state = pageState,
            modifier = Modifier.fillMaxSize(),
            onRetry = { scope.launch { load() } }
        ) { questions ->
            val courseOptions = questions.map { it.courseTitle }.distinct()
            val filtered = questions.filter { selectedCourse == null || it.courseTitle == selectedCourse }
            Column(modifier = Modifier.fillMaxSize()) {
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedCourse == null,
                            onClick = { selectedCourse = null },
                            label = { Text(text = stringResource(R.string.study_all_courses)) },
                            colors = studyChipColors()
                        )
                    }
                    items(courseOptions) { courseTitle ->
                        FilterChip(
                            selected = selectedCourse == courseTitle,
                            onClick = { selectedCourse = courseTitle },
                            label = { Text(text = courseTitle) },
                            colors = studyChipColors()
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.study_wrong_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filtered, key = { it.id }) { question ->
                            WrongQuestionCard(question = question)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun studyChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
    selectedLabelColor = MaterialTheme.colorScheme.primary,
    containerColor = MaterialTheme.colorScheme.surface,
    labelColor = MaterialTheme.colorScheme.onSurfaceVariant
)

@Composable
private fun WrongQuestionCard(question: WrongQuestion) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = question.courseTitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = question.stem,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.study_wrong_knowledge, question.knowledgeTag),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.study_wrong_my_answer, question.myAnswer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.study_wrong_correct_answer, question.correctAnswer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.study_wrong_analysis, question.analysis),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** 直播课堂：直播列表与状态（播放功能后续接入）。 */
@Composable
fun LiveClassScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var pageState by remember { mutableStateOf<PageState<List<LiveSession>>>(PageState.Loading) }
    var showDialog by remember { mutableStateOf(false) }

    suspend fun load() {
        pageState = PageState.Loading
        try {
            val sessions = MockStudyRepository.getLiveSessions()
            pageState = if (sessions.isEmpty()) PageState.Empty else PageState.Success(sessions)
        } catch (e: Exception) {
            pageState = PageState.Error(e.message)
        }
    }

    LaunchedEffect(Unit) { load() }

    Column(modifier = modifier.fillMaxSize()) {
        SimpleTopBar(title = stringResource(R.string.study_live_title), onBack = onBack)
        PageStateContent(
            state = pageState,
            modifier = Modifier.fillMaxSize(),
            onRetry = { scope.launch { load() } }
        ) { sessions ->
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(sessions, key = { it.id }) { session ->
                    val statusText = when (session.status) {
                        LiveStatus.LIVE -> stringResource(R.string.study_live_status_live)
                        LiveStatus.UPCOMING -> stringResource(R.string.study_live_status_upcoming)
                        LiveStatus.ENDED -> stringResource(R.string.study_live_status_ended)
                    }
                    val statusColor = when (session.status) {
                        LiveStatus.LIVE -> MaterialTheme.colorScheme.error
                        LiveStatus.UPCOMING -> MaterialTheme.colorScheme.primary
                        LiveStatus.ENDED -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showDialog = true },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = session.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = statusColor
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = session.courseTitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.study_live_teacher, session.teacher) +
                                    " · " + stringResource(R.string.study_live_start_time, session.startTime),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(text = stringResource(R.string.study_live_dialog_title)) },
            text = { Text(text = stringResource(R.string.study_live_dialog_message)) },
            confirmButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text(text = stringResource(R.string.action_confirm))
                }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }
}
