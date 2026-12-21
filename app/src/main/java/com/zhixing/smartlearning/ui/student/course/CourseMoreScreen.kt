package com.zhixing.smartlearning.ui.student.course

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zhixing.smartlearning.R
import com.zhixing.smartlearning.data.repository.CourseRepository
import com.zhixing.smartlearning.data.repository.DiscussionRepository
import com.zhixing.smartlearning.data.repository.HomeRepository
import com.zhixing.smartlearning.data.model.Discussion
import com.zhixing.smartlearning.data.model.DiscussionSort
import com.zhixing.smartlearning.data.model.StudyTodo
import com.zhixing.smartlearning.data.model.TodoType
import com.zhixing.smartlearning.ui.components.PageState
import com.zhixing.smartlearning.ui.components.PageStateContent
import com.zhixing.smartlearning.ui.student.home.SimpleTopBar
import com.zhixing.smartlearning.ui.student.home.TodoRow
import kotlinx.coroutines.launch

private data class CourseMoreData(
    val discussions: List<Discussion>,
    val assignments: List<StudyTodo>,
    val exams: List<StudyTodo>
)

/**
 * 课程「更多」页：集中展示该课程的讨论、作业、考试。
 * 讨论与考试均来自后端接口；作业分类后端暂未提供独立表/接口，Tab 内展示空状态而不是伪造数据。
 */
@Composable
fun CourseMoreScreen(
    courseId: String,
    onBack: () -> Unit,
    onOpenDiscussion: (courseId: String, discussionId: String) -> Unit,
    onOpenDiscussionList: (courseId: String) -> Unit,
    onOpenTask: (taskId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val courseName = remember(courseId) {
        CourseRepository.findCourse(courseId)?.title ?: "课程更多"
    }
    val scope = rememberCoroutineScope()
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var pageState by remember { mutableStateOf<PageState<CourseMoreData>>(PageState.Loading) }

    suspend fun load() {
        pageState = PageState.Loading
        try {
            val discussions = DiscussionRepository.getDiscussions(
                courseId = courseId,
                category = DiscussionRepository.ALL_CATEGORY,
                sort = DiscussionSort.LATEST
            )
            val tasks = HomeRepository.getCourseTasks(courseId)
            pageState = PageState.Success(
                CourseMoreData(
                    discussions = discussions,
                    assignments = tasks.filter { it.type == TodoType.ASSIGNMENT },
                    exams = tasks.filter { it.type == TodoType.EXAM }
                )
            )
        } catch (e: Exception) {
            pageState = PageState.Error(e.message)
        }
    }

    LaunchedEffect(courseId) { load() }

    Column(modifier = modifier.fillMaxSize()) {
        SimpleTopBar(title = courseName, onBack = onBack)
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary
        ) {
            val tabs = listOf(
                stringResource(R.string.course_more_tab_discussion),
                stringResource(R.string.home_todo_assignment),
                stringResource(R.string.home_todo_exam)
            )
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(text = title) }
                )
            }
        }

        PageStateContent(
            state = pageState,
            modifier = Modifier.fillMaxSize(),
            onRetry = { scope.launch { load() } }
        ) { data ->
            when (selectedTab) {
                0 -> DiscussionTab(
                    courseId = courseId,
                    discussions = data.discussions,
                    onOpenDiscussion = onOpenDiscussion,
                    onOpenDiscussionList = onOpenDiscussionList
                )

                1 -> TaskTab(
                    tasks = data.assignments,
                    emptyText = stringResource(R.string.course_more_empty_assignment),
                    onOpenTask = onOpenTask
                )

                else -> TaskTab(
                    tasks = data.exams,
                    emptyText = stringResource(R.string.course_more_empty_exam),
                    onOpenTask = onOpenTask
                )
            }
        }
    }
}

@Composable
private fun DiscussionTab(
    courseId: String,
    discussions: List<Discussion>,
    onOpenDiscussion: (courseId: String, discussionId: String) -> Unit,
    onOpenDiscussionList: (courseId: String) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.course_more_discussion_count, discussions.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { onOpenDiscussionList(courseId) }) {
                Text(text = stringResource(R.string.course_more_enter_discussion))
            }
        }
        if (discussions.isEmpty()) {
            EmptyTabMessage(text = stringResource(R.string.course_more_empty_discussion))
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(discussions, key = { it.id }) { discussion ->
                    DiscussionCard(
                        discussion = discussion,
                        onClick = { onOpenDiscussion(courseId, discussion.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskTab(
    tasks: List<StudyTodo>,
    emptyText: String,
    onOpenTask: (taskId: String) -> Unit
) {
    if (tasks.isEmpty()) {
        EmptyTabMessage(text = emptyText)
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(tasks, key = { it.id }) { task ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                TodoRow(todo = task, onClick = { onOpenTask(task.id) })
            }
        }
    }
}

@Composable
private fun EmptyTabMessage(text: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
