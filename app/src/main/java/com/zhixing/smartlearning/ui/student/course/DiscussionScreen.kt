package com.zhixing.smartlearning.ui.student.course

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhixing.smartlearning.R
import com.zhixing.smartlearning.data.mock.MockCourseRepository
import com.zhixing.smartlearning.data.mock.MockDiscussionRepository
import com.zhixing.smartlearning.data.model.Discussion
import com.zhixing.smartlearning.data.model.DiscussionSort
import com.zhixing.smartlearning.ui.components.PageState
import com.zhixing.smartlearning.ui.components.PageStateContent
import kotlinx.coroutines.launch

/**
 * 课程讨论列表页：分类 / 排序、发帖、帖子列表、进入帖子详情。
 *
 * 数据请求位置：
 * - GET /courses/{id}/discussions -> [MockDiscussionRepository.getDiscussions]
 * - POST /discussions             -> [MockDiscussionRepository.createDiscussion]
 * 发帖 / 编辑 / 删除的权限由后端校验。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscussionScreen(
    courseId: String,
    onBack: () -> Unit,
    onOpenDiscussion: (courseId: String, discussionId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val courseName = remember(courseId) {
        MockCourseRepository.findCourse(courseId)?.title ?: "课程讨论"
    }
    val scope = rememberCoroutineScope()

    var category by rememberSaveable { mutableStateOf(MockDiscussionRepository.ALL_CATEGORY) }
    var sort by rememberSaveable { mutableStateOf(DiscussionSort.LATEST) }
    var pageState by remember { mutableStateOf<PageState<List<Discussion>>>(PageState.Loading) }
    var isRefreshing by remember { mutableStateOf(false) }
    var showComposer by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }

    suspend fun load() {
        pageState = PageState.Loading
        try {
            val list = MockDiscussionRepository.getDiscussions(courseId, category, sort)
            pageState = if (list.isEmpty()) PageState.Empty else PageState.Success(list)
        } catch (e: Exception) {
            pageState = PageState.Error(e.message)
        }
    }

    LaunchedEffect(courseId, category, sort) { load() }

    fun refresh() {
        if (isRefreshing) return
        scope.launch {
            isRefreshing = true
            try {
                val list = MockDiscussionRepository.getDiscussions(courseId, category, sort)
                pageState = if (list.isEmpty()) PageState.Empty else PageState.Success(list)
            } catch (e: Exception) {
                pageState = PageState.Error(e.message)
            } finally {
                isRefreshing = false
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        DiscussionTopBar(title = courseName, onBack = onBack)

        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(MockDiscussionRepository.categories) { name ->
                FilterChip(
                    selected = category == name,
                    onClick = { category = name },
                    label = { Text(text = name) },
                    colors = discussionChipColors()
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = sort == DiscussionSort.LATEST,
                onClick = { sort = DiscussionSort.LATEST },
                label = { Text(text = stringResource(R.string.courses_sort_latest)) },
                colors = discussionChipColors()
            )
            Spacer(modifier = Modifier.width(8.dp))
            FilterChip(
                selected = sort == DiscussionSort.HOT,
                onClick = { sort = DiscussionSort.HOT },
                label = { Text(text = stringResource(R.string.courses_sort_hot)) },
                colors = discussionChipColors()
            )
            Spacer(modifier = Modifier.weight(1f))
            Button(
                onClick = { showComposer = true },
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(text = stringResource(R.string.discussion_new_post))
            }
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { refresh() },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            PageStateContent(
                state = pageState,
                onRetry = { scope.launch { load() } }
            ) { discussions ->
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

    if (showComposer) {
        NewPostDialog(
            submitting = submitting,
            onDismiss = { if (!submitting) showComposer = false },
            onSubmit = { content ->
                if (!submitting) {
                    submitting = true
                    scope.launch {
                        try {
                            // POST /discussions
                            MockDiscussionRepository.createDiscussion(courseId, content, category)
                            showComposer = false
                            load()
                        } finally {
                            submitting = false
                        }
                    }
                }
            }
        )
    }
}

@Composable
private fun DiscussionTopBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
                tint = MaterialTheme.colorScheme.onBackground
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun DiscussionCard(discussion: Discussion, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AuthorAvatar(name = discussion.author.name)
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = discussion.author.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = discussion.createdAt,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = discussion.category,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = discussion.content,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.ChatBubbleOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.discussion_reply_count, discussion.replyCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
internal fun AuthorAvatar(name: String) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = name.take(1),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun NewPostDialog(
    submitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var text by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.discussion_new_post)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text(text = stringResource(R.string.discussion_post_hint)) },
                minLines = 4,
                shape = MaterialTheme.shapes.medium
            )
        },
        confirmButton = {
            TextButton(
                onClick = { if (text.isNotBlank()) onSubmit(text.trim()) },
                enabled = text.isNotBlank() && !submitting
            ) {
                Text(text = stringResource(R.string.discussion_publish))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !submitting) {
                Text(text = stringResource(R.string.action_cancel))
            }
        },
        containerColor = MaterialTheme.colorScheme.surface
    )
}

@Composable
private fun discussionChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
    selectedLabelColor = MaterialTheme.colorScheme.primary,
    containerColor = MaterialTheme.colorScheme.surface,
    labelColor = MaterialTheme.colorScheme.onSurfaceVariant
)
