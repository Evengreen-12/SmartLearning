@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.zhixing.smartlearning.ui.student.study

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.zhixing.smartlearning.R
import com.zhixing.smartlearning.data.auth.AuthServiceLocator
import com.zhixing.smartlearning.data.repository.StudyRepository
import com.zhixing.smartlearning.data.model.ExamAttempt
import com.zhixing.smartlearning.data.model.ExamInfo
import com.zhixing.smartlearning.data.model.ExamQuestion
import com.zhixing.smartlearning.data.model.ExamQuestionType
import com.zhixing.smartlearning.data.model.ExamStatus
import com.zhixing.smartlearning.data.model.LiveSession
import com.zhixing.smartlearning.data.model.RiskEventInfo
import java.time.Instant
import com.zhixing.smartlearning.data.model.LiveStatus
import com.zhixing.smartlearning.data.model.ScoreRecord
import com.zhixing.smartlearning.data.model.WrongQuestion
import com.zhixing.smartlearning.ui.components.PageState
import com.zhixing.smartlearning.ui.components.PageStateContent
import com.zhixing.smartlearning.ui.student.home.SimpleTopBar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** 在线考试列表：待参加 / 继续考试可进入，正式考试已完成跳成绩中心。 */
@Composable
fun ExamListScreen(
    onBack: () -> Unit,
    onOpenExam: (ExamInfo) -> Unit,
    onOpenScores: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var pageState by remember { mutableStateOf<PageState<List<ExamInfo>>>(PageState.Loading) }

    suspend fun load() {
        pageState = PageState.Loading
        try {
            val exams = StudyRepository.getExams()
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
                    val inProgress = exam.status == ExamStatus.IN_PROGRESS
                    val completed = exam.status == ExamStatus.COMPLETED
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (completed) onOpenScores() else onOpenExam(exam)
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
                                        when (exam.status) {
                                            ExamStatus.IN_PROGRESS -> R.string.study_exam_status_in_progress
                                            ExamStatus.COMPLETED -> R.string.study_exam_status_completed
                                            else -> R.string.study_exam_status_available
                                        }
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = when (exam.status) {
                                        ExamStatus.IN_PROGRESS -> ExamInProgressOrange
                                        ExamStatus.COMPLETED -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.error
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
                                text = "${stringResource(R.string.study_exam_questions, exam.questionCount)} · ${
                                    stringResource(R.string.study_exam_duration, exam.durationMinutes)
                                }" + (exam.score?.let { " · ${it} 分" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (exam.examType == "formal" && exam.maxAttempts > 0) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = stringResource(
                                        R.string.study_exam_attempts_line,
                                        exam.attemptsUsed,
                                        exam.maxAttempts
                                    ),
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

/** 在线考试答题页：5 种题型 + 服务端倒计时 + 答题卡 + 标记 + 切屏风控记录 + 到点自动交卷。 */
@Composable
fun ExamTakingScreen(
    examId: String,
    onBack: () -> Unit,
    onFinished: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var pageState by remember { mutableStateOf<PageState<ExamAttempt>>(PageState.Loading) }
    var answers by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var currentIndex by rememberSaveable { mutableIntStateOf(0) }
    var submitting by remember { mutableStateOf(false) }
    // 标记待回看的题目（用 List 持久化，旋转屏幕后不丢失）
    var marked by rememberSaveable { mutableStateOf(listOf<String>()) }
    var showSheet by remember { mutableStateOf(false) }
    var showConfirm by remember { mutableStateOf(false) }
    var showWarning by remember { mutableStateOf(false) }
    var secondsLeft by remember { mutableStateOf<Int?>(null) }
    var warned by rememberSaveable { mutableStateOf(false) }
    val saveFailedText = stringResource(R.string.study_exam_save_failed)
    val timeUpText = stringResource(R.string.study_exam_time_up)

    // 试卷水印：学生姓名 + 学号，防截图外传
    val sessionUser = AuthServiceLocator.sessionManager.currentSession()?.user
    val watermarkText = sessionUser?.let { "${it.displayName} ${it.username}" }.orEmpty()

    suspend fun load() {
        pageState = PageState.Loading
        try {
            val attempt = StudyRepository.startExam(examId)
            // 服务端已保存答案为主，本地缓存兜底（断网时最后写入的答案）
            val local = loadLocalAnswers(context, attempt.attemptId)
            answers = attempt.questions.mapNotNull { question ->
                val value = listOf(question.savedAnswer, local[question.id])
                    .lastOrNull { !it.isNullOrBlank() }
                if (value.isNullOrBlank()) null else question.id to value
            }.toMap()
            currentIndex = 0
            pageState = if (attempt.questions.isEmpty()) {
                PageState.Empty
            } else {
                PageState.Success(attempt)
            }
        } catch (e: Exception) {
            pageState = PageState.Error(e.message)
        }
    }

    LaunchedEffect(examId) { load() }

    val attempt = (pageState as? PageState.Success)?.data
    val attemptId = attempt?.attemptId

    fun updateAnswer(questionId: String, value: String) {
        answers = answers + (questionId to value)
    }

    fun toggleMultiple(question: ExamQuestion, key: String) {
        val selectedKeys = answers[question.id].orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toMutableSet()
        if (!selectedKeys.add(key)) {
            selectedKeys.remove(key)
        }
        updateAnswer(question.id, selectedKeys.sorted().joinToString(","))
    }

    fun performSubmit(auto: Boolean = false, onFailed: () -> Unit = {}) {
        val currentAttempt = attempt ?: return
        if (submitting) return
        submitting = true
        scope.launch {
            try {
                // 先落库再交卷：后端按已保存答案判分，交卷成功后进入成绩报告页
                StudyRepository.saveAnswers(currentAttempt.attemptId, answers)
                StudyRepository.submitExam(currentAttempt.attemptId)
                clearLocalAnswers(context, currentAttempt.attemptId)
                onFinished(currentAttempt.attemptId)
            } catch (e: Exception) {
                // 到点自动交卷失败时保留作答（已落库），允许学生手动重试
                submitting = false
                if (auto) onFailed() else {
                    snackbarHostState.showSnackbar(e.message ?: saveFailedText)
                }
            }
        }
    }

    fun requestSubmit() {
        if (submitting) return
        showConfirm = true
    }

    // 答题后自动保存：本地缓存立即写入（断网兜底），服务端防抖后同步
    LaunchedEffect(answers, attemptId) {
        if (attemptId == null || answers.isEmpty()) return@LaunchedEffect
        saveLocalAnswers(context, attemptId, answers)
        delay(SAVE_DEBOUNCE_MS)
        runCatching { StudyRepository.saveAnswers(attemptId, answers) }
    }

    // 服务端倒计时：用 server_time 校准本机时钟偏差；临近结束弹窗预警一次，到点自动交卷
    LaunchedEffect(attempt) {
        val currentAttempt = attempt ?: return@LaunchedEffect
        val deadlineMs = currentAttempt.deadlineAt
            ?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
            ?: return@LaunchedEffect
        val serverMs = currentAttempt.serverTime
            ?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
        val clockOffset = serverMs?.let { it - System.currentTimeMillis() } ?: 0L
        while (true) {
            val remaining = ((deadlineMs - (System.currentTimeMillis() + clockOffset)) / 1000L)
                .toInt()
            secondsLeft = remaining.coerceAtLeast(0)
            if (remaining <= 0) {
                showConfirm = false
                showSheet = false
                showWarning = false
                performSubmit(auto = true, onFailed = {
                    scope.launch { snackbarHostState.showSnackbar(timeUpText) }
                })
                break
            }
            if (remaining <= EXAM_WARNING_SECONDS && !warned) {
                warned = true
                showWarning = true
            }
            delay(1_000L)
        }
    }

    // 基础风控：切后台 / 多窗口（分屏）仅记录上报，不做强拦截
    fun reportRisk(eventType: String, detail: String) {
        val id = attemptId ?: return
        scope.launch {
            StudyRepository.reportRiskEvents(
                id,
                listOf(RiskEventInfo(eventType, Instant.now().toString(), detail))
            )
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> reportRisk("BACKGROUND", "切后台")
                Lifecycle.Event.ON_RESUME -> {
                    val activity = context as? Activity
                    if (activity != null && activity.isInMultiWindowMode) {
                        reportRisk("MULTI_WINDOW", "多窗口 / 分屏模式")
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            SimpleTopBar(
                title = attempt?.examTitle?.takeIf { it.isNotBlank() }
                    ?: stringResource(R.string.study_exam_taking_title),
                onBack = onBack
            )
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            PageStateContent(
                state = pageState,
                modifier = Modifier.fillMaxSize(),
                onRetry = { scope.launch { load() } }
            ) { currentAttempt ->
                val safeIndex = currentIndex.coerceIn(0, currentAttempt.questions.lastIndex)
                val question = currentAttempt.questions[safeIndex]
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = stringResource(
                            R.string.study_exam_progress,
                            safeIndex + 1,
                            currentAttempt.questions.size
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { (safeIndex + 1).toFloat() / currentAttempt.questions.size },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.primaryContainer
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    // 倒计时 + 答题卡入口
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val left = secondsLeft
                        Text(
                            text = left?.let {
                                stringResource(R.string.study_exam_countdown, formatCountdown(it))
                            }.orEmpty(),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (left != null && left <= EXAM_WARNING_SECONDS) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        OutlinedButton(
                            onClick = { showSheet = true },
                            enabled = !submitting,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(text = stringResource(R.string.study_exam_sheet_show))
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${safeIndex + 1}. ${question.stem}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = questionTypeLabel(question.type),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                TextButton(
                                    onClick = {
                                        marked = if (question.id in marked) {
                                            marked - question.id
                                        } else {
                                            marked + question.id
                                        }
                                    },
                                    enabled = !submitting,
                                    contentPadding = PaddingValues(horizontal = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (question.id in marked) {
                                            Icons.Filled.Bookmark
                                        } else {
                                            Icons.Outlined.BookmarkBorder
                                        },
                                        contentDescription = null,
                                        tint = if (question.id in marked) {
                                            ExamMarkedOrange
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text(
                                        text = stringResource(
                                            if (question.id in marked) {
                                                R.string.study_exam_marked
                                            } else {
                                                R.string.study_exam_mark
                                            }
                                        ),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            QuestionAnswerArea(
                                question = question,
                                answer = answers[question.id].orEmpty(),
                                onUpdate = { updateAnswer(question.id, it) },
                                onToggleMultiple = { toggleMultiple(question, it) }
                            )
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
                        if (safeIndex < currentAttempt.questions.lastIndex) {
                            Button(
                                onClick = { currentIndex = safeIndex + 1 },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(text = stringResource(R.string.study_exam_next))
                            }
                        } else {
                            Button(
                                onClick = { requestSubmit() },
                                enabled = !submitting,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(text = stringResource(R.string.study_exam_submit))
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            // 防截图水印：学生姓名 + 学号（不拦截触摸）
            if (watermarkText.isNotBlank()) {
                WatermarkOverlay(
                    text = watermarkText,
                    modifier = Modifier.matchParentSize()
                )
            }
        }
    }

    // 答题卡：未答灰 / 已答蓝 / 标记橙，点击题号跳题
    if (showSheet) {
        val currentAttempt = attempt
        if (currentAttempt != null) {
            ModalBottomSheet(
                onDismissRequest = { showSheet = false },
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                AnswerSheetContent(
                    attempt = currentAttempt,
                    answers = answers,
                    marked = marked,
                    currentIndex = currentIndex.coerceIn(0, currentAttempt.questions.lastIndex),
                    submitting = submitting,
                    onJump = { index ->
                        currentIndex = index
                        showSheet = false
                    }
                )
            }
        }
    }

    // 交卷确认：提示未答数量，确认后不能再修改
    if (showConfirm) {
        val currentAttempt = attempt
        val unanswered = currentAttempt?.questions?.count { answers[it.id].isNullOrBlank() } ?: 0
        AlertDialog(
            onDismissRequest = { showConfirm = false },
            title = { Text(text = stringResource(R.string.study_exam_confirm_title)) },
            text = {
                Text(
                    text = if (unanswered > 0) {
                        stringResource(R.string.study_exam_confirm_message_unanswered, unanswered)
                    } else {
                        stringResource(R.string.study_exam_confirm_message_all)
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirm = false
                        performSubmit()
                    }
                ) {
                    Text(
                        text = stringResource(R.string.study_exam_confirm_yes),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirm = false }) {
                    Text(text = stringResource(R.string.study_exam_confirm_cancel))
                }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }

    // 临近结束预警：仅提示一次
    if (showWarning) {
        AlertDialog(
            onDismissRequest = { showWarning = false },
            title = { Text(text = stringResource(R.string.study_exam_warning_title)) },
            text = { Text(text = stringResource(R.string.study_exam_warning_message)) },
            confirmButton = {
                TextButton(onClick = { showWarning = false }) {
                    Text(text = stringResource(R.string.study_exam_warning_ok))
                }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }
}

/** 答题卡网格：未答灰 / 已答蓝 / 标记橙 / 当前题描边。 */
@Composable
private fun AnswerSheetContent(
    attempt: ExamAttempt,
    answers: Map<String, String>,
    marked: List<String>,
    currentIndex: Int,
    submitting: Boolean,
    onJump: (Int) -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text(
            text = stringResource(R.string.study_exam_sheet_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            SheetLegend(color = MaterialTheme.colorScheme.surfaceVariant) {
                Text(text = stringResource(R.string.study_exam_sheet_legend_unanswered))
            }
            SheetLegend(color = MaterialTheme.colorScheme.primary) {
                Text(text = stringResource(R.string.study_exam_sheet_legend_answered))
            }
            SheetLegend(color = ExamMarkedOrange) {
                Text(text = stringResource(R.string.study_exam_sheet_legend_marked))
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(6),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(attempt.questions.size) { index ->
                val question = attempt.questions[index]
                val answered = !answers[question.id].isNullOrBlank()
                val isMarked = question.id in marked
                val isCurrent = index == currentIndex
                val background = when {
                    isMarked -> ExamMarkedOrange
                    answered -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(background)
                        .border(
                            width = if (isCurrent) 2.dp else 0.dp,
                            color = if (isCurrent) {
                                MaterialTheme.colorScheme.onBackground
                            } else {
                                Color.Transparent
                            },
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable(enabled = !submitting) { onJump(index) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${index + 1}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (answered || isMarked) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun SheetLegend(color: Color, content: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        content()
    }
}

/** 试卷水印：斜向平铺的学生姓名 + 学号，透明度低不干扰作答。 */
@Composable
private fun WatermarkOverlay(text: String, modifier: Modifier = Modifier) {
    Box(modifier = modifier) {
        val positions = listOf(
            Alignment.TopStart to PaddingValues(start = 16.dp, top = 80.dp),
            Alignment.Center to PaddingValues(),
            Alignment.BottomEnd to PaddingValues(end = 16.dp, bottom = 80.dp)
        )
        positions.forEach { (alignment, padding) ->
            Text(
                text = text,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.06f),
                modifier = Modifier
                    .align(alignment)
                    .padding(padding)
                    .rotate(-24f)
            )
        }
    }
}

/** 倒计时文案：超过 1 小时显示 h:mm:ss，否则 mm:ss。 */
private fun formatCountdown(seconds: Int): String {
    val hours = seconds / 3600
    val minutes = (seconds % 3600) / 60
    val secs = seconds % 60
    return if (hours > 0) {
        String.format("%d:%02d:%02d", hours, minutes, secs)
    } else {
        String.format("%02d:%02d", minutes, secs)
    }
}

// ------------------------------------------------------------------
// 答题本地缓存：断网 / 闪退时最后写入的答案落在本地，重进考试自动恢复
// ------------------------------------------------------------------

private const val EXAM_CACHE_PREFS = "exam_answer_cache"
private const val EXAM_WARNING_SECONDS = 300

private fun examCachePrefs(context: Context) =
    context.getSharedPreferences(EXAM_CACHE_PREFS, Context.MODE_PRIVATE)

private fun loadLocalAnswers(context: Context, attemptId: String): Map<String, String> {
    val raw = examCachePrefs(context).getString(attemptId, null) ?: return emptyMap()
    return runCatching {
        val cached: Map<String, String> =
            Gson().fromJson(raw, object : TypeToken<Map<String, String>>() {}.type)
        cached
    }.getOrDefault(emptyMap())
}

private fun saveLocalAnswers(context: Context, attemptId: String, answers: Map<String, String>) {
    runCatching {
        examCachePrefs(context).edit()
            .putString(attemptId, Gson().toJson(answers))
            .apply()
    }
}

private fun clearLocalAnswers(context: Context, attemptId: String) {
    runCatching { examCachePrefs(context).edit().remove(attemptId).apply() }
}

@Composable
internal fun questionTypeLabel(type: ExamQuestionType): String = when (type) {
    ExamQuestionType.SINGLE -> stringResource(R.string.study_exam_type_single)
    ExamQuestionType.MULTIPLE -> stringResource(R.string.study_exam_type_multiple)
    ExamQuestionType.JUDGE -> stringResource(R.string.study_exam_type_judge)
    ExamQuestionType.BLANK -> stringResource(R.string.study_exam_type_blank)
    ExamQuestionType.SHORT -> stringResource(R.string.study_exam_type_short)
}

/** 按题型渲染作答区：单选/判断用单选按钮，多选用复选框，填空/简答用输入框。 */
@Composable
private fun QuestionAnswerArea(
    question: ExamQuestion,
    answer: String,
    onUpdate: (String) -> Unit,
    onToggleMultiple: (String) -> Unit
) {
    when (question.type) {
        ExamQuestionType.SINGLE, ExamQuestionType.JUDGE -> {
            question.options.forEachIndexed { index, option ->
                val key = question.optionKeys.getOrNull(index).orEmpty()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onUpdate(key) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = answer == key,
                        onClick = { onUpdate(key) }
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

        ExamQuestionType.MULTIPLE -> {
            val selectedKeys = answer.split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()
            question.options.forEachIndexed { index, option ->
                val key = question.optionKeys.getOrNull(index).orEmpty()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleMultiple(key) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = key in selectedKeys,
                        onCheckedChange = { onToggleMultiple(key) }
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

        ExamQuestionType.BLANK, ExamQuestionType.SHORT -> {
            OutlinedTextField(
                value = answer,
                onValueChange = onUpdate,
                modifier = Modifier.fillMaxWidth(),
                minLines = if (question.type == ExamQuestionType.SHORT) 4 else 1,
                placeholder = { Text(text = stringResource(R.string.study_exam_answer_placeholder)) },
                shape = RoundedCornerShape(12.dp)
            )
        }
    }
}

private const val SAVE_DEBOUNCE_MS = 800L

/** 考试进行中状态与标记题的暖橙色（列表 / 答题卡 / 标记按钮共用） */
private val ExamInProgressOrange = Color(0xFFF57C00)
private val ExamMarkedOrange = Color(0xFFF59E0B)

/** 成绩中心：概览 + 考试记录列表。 */
@Composable
fun ScoreCenterScreen(
    onBack: () -> Unit,
    onOpenResult: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var pageState by remember { mutableStateOf<PageState<List<ScoreRecord>>>(PageState.Loading) }

    suspend fun load() {
        pageState = PageState.Loading
        try {
            pageState = PageState.Success(StudyRepository.getScoreRecords())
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
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = record.score != null) {
                                    onOpenResult(record.id)
                                },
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
                                    text = record.score?.toString()
                                        ?: stringResource(R.string.study_scores_pending),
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
    val gradedScores = records.mapNotNull { it.score }
    val average = if (gradedScores.isEmpty()) 0 else gradedScores.average().roundToInt()
    val highest = gradedScores.maxOrNull() ?: 0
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
            // 同一题多次答错时后端会返回多条，按题号去重，避免 LazyColumn key 重复崩溃
            val list = StudyRepository.getWrongQuestions().distinctBy { it.id }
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
    val scope = rememberCoroutineScope()
    var aiAnalysis by remember { mutableStateOf<String?>(null) }
    var aiLoading by remember { mutableStateOf(false) }
    var aiError by remember { mutableStateOf<String?>(null) }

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

            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    if (aiLoading) return@OutlinedButton
                    aiLoading = true
                    aiError = null
                    scope.launch {
                        try {
                            aiAnalysis = StudyRepository.getWrongAnalysis(question.id)
                        } catch (e: Exception) {
                            aiError = e.message?.takeIf { it.isNotBlank() }
                                ?: "AI 分析失败，请稍后重试"
                        } finally {
                            aiLoading = false
                        }
                    }
                },
                enabled = !aiLoading,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(
                    text = stringResource(
                        if (aiAnalysis == null) R.string.wrong_ai_analyze
                        else R.string.wrong_ai_reanalyze
                    ),
                    style = MaterialTheme.typography.labelMedium
                )
            }
            if (aiLoading) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.wrong_ai_loading),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            aiError?.let { message ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            aiAnalysis?.takeIf { it.isNotBlank() }?.let { analysis ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.wrong_ai_analysis_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = analysis,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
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
            val sessions = StudyRepository.getLiveSessions()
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
