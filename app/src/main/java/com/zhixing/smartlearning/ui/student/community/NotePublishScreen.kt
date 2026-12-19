package com.zhixing.smartlearning.ui.student.community

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zhixing.smartlearning.R
import com.zhixing.smartlearning.data.model.Course
import com.zhixing.smartlearning.data.model.CourseSort
import com.zhixing.smartlearning.data.repository.CommerceRepository
import com.zhixing.smartlearning.data.repository.CourseRepository
import com.zhixing.smartlearning.ui.components.PageState
import com.zhixing.smartlearning.ui.components.PageStateContent
import com.zhixing.smartlearning.ui.student.home.SimpleTopBar
import kotlinx.coroutines.launch

/**
 * 「生成学习心得」→ 发布页的一次性草稿（与登录页预填同样的取后即清语义）。
 */
object NotePublishDraft {
    @Volatile
    private var content: String? = null

    @Volatile
    private var courseId: String? = null

    fun request(content: String, courseId: String? = null) {
        this.content = content
        this.courseId = courseId
    }

    fun consumeContent(): String? {
        val value = content
        content = null
        return value
    }

    fun consumeCourseId(): String? {
        val value = courseId
        courseId = null
        return value
    }
}

/**
 * 发布学习种草笔记：绑定课程（可选）、图片链接（可选）、学习心得。
 */
@Composable
fun NotePublishScreen(
    onBack: () -> Unit,
    onPublished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var pageState by remember { mutableStateOf<PageState<List<Course>>>(PageState.Loading) }
    var selectedCourseId by remember { mutableStateOf<String?>(null) }
    var content by remember { mutableStateOf("") }
    var imgUrl by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        NotePublishDraft.consumeContent()?.let { content = it }
        NotePublishDraft.consumeCourseId()?.let { selectedCourseId = it }
        pageState = try {
            val page = CourseRepository.fetchCourses(
                keyword = "",
                categoryId = CourseRepository.ALL_CATEGORY_ID,
                sort = CourseSort.LATEST,
                page = 1,
                pageSize = 50
            )
            PageState.Success(page.items)
        } catch (e: Exception) {
            PageState.Error(e.message)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        SimpleTopBar(title = stringResource(R.string.note_publish_title), onBack = onBack)
        PageStateContent(
            state = pageState,
            modifier = Modifier.fillMaxSize(),
            onRetry = { scope.launch { /* 重新进入即可重试 */ } }
        ) { courses ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(
                    text = stringResource(R.string.note_publish_course_label),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(courses, key = { it.id }) { course ->
                        FilterChip(
                            selected = selectedCourseId == course.id,
                            onClick = {
                                selectedCourseId =
                                    if (selectedCourseId == course.id) null else course.id
                            },
                            label = {
                                Text(
                                    text = course.title,
                                    maxLines = 1
                                )
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.note_publish_content_label),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(text = stringResource(R.string.note_publish_content_hint)) },
                    minLines = 5,
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.note_publish_image_label),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = imgUrl,
                    onValueChange = { imgUrl = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(text = stringResource(R.string.note_publish_image_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.weight(1f))

                Button(
                    onClick = {
                        if (submitting || content.isBlank()) return@Button
                        submitting = true
                        scope.launch {
                            runCatching {
                                CommerceRepository.publishNote(
                                    courseId = selectedCourseId,
                                    content = content.trim(),
                                    imgUrl = imgUrl.trim().takeIf { it.isNotEmpty() }
                                )
                            }.onSuccess {
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.note_publish_success),
                                    Toast.LENGTH_SHORT
                                ).show()
                                onPublished()
                            }.onFailure {
                                Toast.makeText(
                                    context,
                                    it.message ?: context.getString(R.string.review_failed),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                            submitting = false
                        }
                    },
                    enabled = !submitting && content.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(text = stringResource(R.string.note_publish_submit))
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}
