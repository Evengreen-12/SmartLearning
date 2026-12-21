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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhixing.smartlearning.data.repository.TeacherRepository
import com.zhixing.smartlearning.data.model.QuestionType
import com.zhixing.smartlearning.data.model.TeacherCourse
import com.zhixing.smartlearning.data.model.TeacherQuestion
import com.zhixing.smartlearning.ui.components.PageState
import com.zhixing.smartlearning.ui.components.PageStateContent
import com.zhixing.smartlearning.ui.components.ZhxConfirmDialog
import com.zhixing.smartlearning.ui.student.home.SimpleTopBar
import kotlinx.coroutines.launch

private data class QuestionBankData(
    val questions: List<TeacherQuestion>,
    val courses: List<TeacherCourse>
)

/** T05 题库管理：题型/知识点筛选、创建编辑单选/多选/判断题、停用与删除。 */
@Composable
fun TeacherQuestionBankScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var pageState by remember { mutableStateOf<PageState<QuestionBankData>>(PageState.Loading) }
    var courseFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var typeFilter by rememberSaveable { mutableStateOf<QuestionType?>(null) }
    var editorTarget by remember { mutableStateOf<TeacherQuestion?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<TeacherQuestion?>(null) }

    suspend fun load() {
        try {
            val questions = TeacherRepository.getQuestions()
            val courses = TeacherRepository.getCourses()
            pageState = PageState.Success(QuestionBankData(questions, courses))
        } catch (e: Exception) {
            pageState = PageState.Error(e.message)
        }
    }

    LaunchedEffect(Unit) { load() }

    Column(modifier = modifier.fillMaxSize()) {
        SimpleTopBar(title = "题库管理", onBack = onBack)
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
                        text = "共 ${data.questions.size} 道题目",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            editorTarget = null
                            showEditor = true
                        },
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(text = "新增题目")
                    }
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = courseFilter == null,
                            onClick = { courseFilter = null },
                            label = { Text(text = "全部课程") },
                            colors = teacherFilterChipColors()
                        )
                    }
                    items(data.courses) { course ->
                        FilterChip(
                            selected = courseFilter == course.id,
                            onClick = { courseFilter = course.id },
                            label = { Text(text = course.title) },
                            colors = teacherFilterChipColors()
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = typeFilter == null,
                            onClick = { typeFilter = null },
                            label = { Text(text = "全部题型") },
                            colors = teacherFilterChipColors()
                        )
                    }
                    items(QuestionType.entries) { type ->
                        FilterChip(
                            selected = typeFilter == type,
                            onClick = { typeFilter = type },
                            label = { Text(text = type.label) },
                            colors = teacherFilterChipColors()
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                val filtered = data.questions.filter { question ->
                    (courseFilter == null || question.courseId == courseFilter) &&
                        (typeFilter == null || question.type == typeFilter)
                }
                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "暂无符合条件的题目",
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
                            QuestionCard(
                                question = question,
                                onEdit = {
                                    editorTarget = question
                                    showEditor = true
                                },
                                onToggleEnabled = {
                                    scope.launch {
                                        TeacherRepository.toggleQuestionEnabled(question.id)
                                        load()
                                    }
                                },
                                onDelete = { deleteTarget = question }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        QuestionEditDialog(
            initial = editorTarget,
            courses = (pageState as? PageState.Success)?.data?.courses.orEmpty(),
            onDismiss = { showEditor = false },
            onSave = { question ->
                scope.launch {
                    TeacherRepository.saveQuestion(question)
                    showEditor = false
                    load()
                }
            }
        )
    }

    deleteTarget?.let { target ->
        ZhxConfirmDialog(
            title = "删除题目",
            message = "确定要删除该题目吗？删除后已关联考试中的该题目也将被移除。",
            confirmText = "确定",
            dismissText = "取消",
            onConfirm = {
                deleteTarget = null
                scope.launch {
                    TeacherRepository.deleteQuestion(target.id)
                    load()
                }
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun QuestionCard(
    question: TeacherQuestion,
    onEdit: () -> Unit,
    onToggleEnabled: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = question.courseTitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = question.type.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (question.enabled) "已启用" else "已停用",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (question.enabled) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.error
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = question.stem,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(6.dp))
            question.options.forEachIndexed { index, option ->
                val label = ('A' + index)
                Text(
                    text = "$label. $option",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "正确答案：${question.answerKey} · 知识点：${question.knowledgeTag}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
            if (question.explanation.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "解析：${question.explanation}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onToggleEnabled) {
                    Text(text = if (question.enabled) "停用" else "启用")
                }
                TextButton(onClick = onEdit) { Text(text = "编辑") }
                TextButton(onClick = onDelete) {
                    Text(text = "删除", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun QuestionEditDialog(
    initial: TeacherQuestion?,
    courses: List<TeacherCourse>,
    onDismiss: () -> Unit,
    onSave: (TeacherQuestion) -> Unit
) {
    var courseId by remember {
        mutableStateOf(initial?.courseId ?: courses.firstOrNull()?.id.orEmpty())
    }
    var type by remember { mutableStateOf(initial?.type ?: QuestionType.SINGLE) }
    var stem by remember { mutableStateOf(initial?.stem.orEmpty()) }
    var options by remember {
        mutableStateOf(
            initial?.options?.takeIf { it.size == 4 }
                ?: listOf("", "", "", "")
        )
    }
    var answerKey by remember { mutableStateOf(initial?.answerKey.orEmpty()) }
    var explanation by remember { mutableStateOf(initial?.explanation.orEmpty()) }
    var knowledgeTag by remember { mutableStateOf(initial?.knowledgeTag.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }

    val selectedCourse = courses.firstOrNull { it.id == courseId }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = if (initial == null) "新增题目" else "编辑题目") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 500.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "所属课程",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(courses) { course ->
                        FilterChip(
                            selected = courseId == course.id,
                            onClick = { courseId = course.id },
                            label = { Text(text = course.title) },
                            colors = teacherFilterChipColors()
                        )
                    }
                }
                Text(
                    text = "题型",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(QuestionType.entries) { item ->
                        FilterChip(
                            selected = type == item,
                            onClick = {
                                type = item
                                when (item) {
                                    QuestionType.JUDGE -> {
                                        options = listOf("正确", "错误", "", "")
                                        answerKey = "正确"
                                    }
                                    QuestionType.BLANK, QuestionType.SHORT -> {
                                        if (answerKey == "正确") answerKey = ""
                                    }
                                    else -> Unit
                                }
                            },
                            label = { Text(text = item.label) },
                            colors = teacherFilterChipColors()
                        )
                    }
                }
                OutlinedTextField(
                    value = stem,
                    onValueChange = {
                        stem = it
                        error = null
                    },
                    label = { Text(text = "题干") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    shape = MaterialTheme.shapes.medium
                )
                if (type == QuestionType.SINGLE || type == QuestionType.MULTIPLE) {
                    listOf(0, 1, 2, 3).forEach { index ->
                        OutlinedTextField(
                            value = options[index],
                            onValueChange = { value ->
                                options = options.toMutableList().also { it[index] = value }
                            },
                            label = { Text(text = "选项 ${'A' + index}") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium
                        )
                    }
                }
                OutlinedTextField(
                    value = answerKey,
                    onValueChange = {
                        answerKey = it
                        error = null
                    },
                    label = {
                        Text(
                            text = when (type) {
                                QuestionType.JUDGE -> "正确答案（正确/错误）"
                                QuestionType.SINGLE -> "正确答案（如 A）"
                                QuestionType.MULTIPLE -> "正确答案（如 A,B）"
                                QuestionType.BLANK -> "参考答案（可选，用于自动判分提示）"
                                QuestionType.SHORT -> "参考答案 / 评分要点"
                            }
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = if (type == QuestionType.SHORT) 3 else 1,
                    shape = MaterialTheme.shapes.medium
                )
                OutlinedTextField(
                    value = knowledgeTag,
                    onValueChange = {
                        knowledgeTag = it
                        error = null
                    },
                    label = { Text(text = "知识点标签") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium
                )
                OutlinedTextField(
                    value = explanation,
                    onValueChange = { explanation = it },
                    label = { Text(text = "答案解析") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    shape = MaterialTheme.shapes.medium
                )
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
            TextButton(
                onClick = {
                    val course = selectedCourse
                    val isChoice = type == QuestionType.SINGLE || type == QuestionType.MULTIPLE
                    val finalOptions = when (type) {
                        QuestionType.JUDGE -> listOf("正确", "错误")
                        QuestionType.SINGLE, QuestionType.MULTIPLE -> options.map { it.trim() }
                        else -> emptyList()
                    }
                    error = when {
                        course == null -> "请选择所属课程"
                        stem.trim().isEmpty() -> "请输入题干"
                        isChoice && finalOptions.any { it.isEmpty() } -> "请完整填写选项"
                        isChoice && answerKey.trim().isEmpty() -> "请输入正确答案"
                        type == QuestionType.JUDGE && answerKey.trim().isEmpty() -> "请选择正确答案"
                        knowledgeTag.trim().isEmpty() -> "请输入知识点标签"
                        else -> null
                    }
                    if (error == null && course != null) {
                        onSave(
                            TeacherQuestion(
                                id = initial?.id ?: "",
                                courseId = course.id,
                                courseTitle = course.title,
                                type = type,
                                stem = stem.trim(),
                                options = finalOptions,
                                answerKey = answerKey.trim(),
                                explanation = explanation.trim(),
                                knowledgeTag = knowledgeTag.trim(),
                                enabled = initial?.enabled ?: true
                            )
                        )
                    }
                }
            ) {
                Text(text = "保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(text = "取消") }
        },
        containerColor = MaterialTheme.colorScheme.surface
    )
}
