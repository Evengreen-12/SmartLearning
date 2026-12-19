package com.zhixing.smartlearning.ui.student.profile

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhixing.smartlearning.R
import com.zhixing.smartlearning.data.repository.AssetsRepository
import com.zhixing.smartlearning.data.repository.CourseContentRepository
import com.zhixing.smartlearning.data.repository.CourseRepository
import com.zhixing.smartlearning.data.model.Course
import com.zhixing.smartlearning.data.model.CourseSort
import com.zhixing.smartlearning.data.model.FavoriteItem
import com.zhixing.smartlearning.data.model.Lesson
import com.zhixing.smartlearning.data.model.NoteItem
import com.zhixing.smartlearning.data.model.PostItem
import com.zhixing.smartlearning.ui.components.PageState
import com.zhixing.smartlearning.ui.components.PageStateContent
import com.zhixing.smartlearning.ui.student.home.SimpleTopBar
import kotlinx.coroutines.launch

private data class AssetsData(
    val favorites: List<FavoriteItem>,
    val notes: List<NoteItem>,
    val posts: List<PostItem>,
    val courses: List<Course>
)

/**
 * 个人学习资产页：收藏 / 笔记 / 我的帖子 三个 Tab，支持跨课程筛选、
 * 取消收藏、笔记新增/编辑/删除/关联课时、帖子查看详情、已撤回资源提示。
 */
@Composable
fun LearningAssetsScreen(
    initialTab: Int,
    onBack: () -> Unit,
    onOpenCourse: (String) -> Unit,
    onOpenPost: (String) -> Unit,
    modifier: Modifier = Modifier,
    onPublishNote: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by rememberSaveable { mutableIntStateOf(initialTab.coerceIn(0, 2)) }
    var selectedCourseTitle by rememberSaveable { mutableStateOf<String?>(null) }
    var pageState by remember { mutableStateOf<PageState<AssetsData>>(PageState.Loading) }

    var showNoteDialog by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<NoteItem?>(null) }

    val withdrawnTip = stringResource(R.string.assets_withdrawn_tip)
    val favoriteRemovedText = stringResource(R.string.assets_favorite_removed)
    val noteSavedText = stringResource(R.string.assets_note_saved)
    val noteDeletedText = stringResource(R.string.assets_note_deleted)

    suspend fun load() {
        pageState = PageState.Loading
        try {
            val favorites = AssetsRepository.getFavorites()
            val notes = AssetsRepository.getNotes()
            val posts = AssetsRepository.getPosts()
            val courses = CourseRepository.fetchCourses(
                keyword = "",
                categoryId = CourseRepository.ALL_CATEGORY_ID,
                sort = CourseSort.HOT,
                page = 1,
                pageSize = 100
            ).items
            pageState = PageState.Success(
                AssetsData(favorites = favorites, notes = notes, posts = posts, courses = courses)
            )
        } catch (e: Exception) {
            pageState = PageState.Error(e.message)
        }
    }

    LaunchedEffect(Unit) { load() }
    LaunchedEffect(selectedTab) { selectedCourseTitle = null }

    fun updateData(transform: (AssetsData) -> AssetsData) {
        val current = (pageState as? PageState.Success)?.data ?: return
        pageState = PageState.Success(transform(current))
    }

    fun showMessage(text: String) {
        scope.launch { snackbarHostState.showSnackbar(text) }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column {
                SimpleTopBar(title = stringResource(R.string.assets_title), onBack = onBack)
                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    val tabs = listOf(
                        stringResource(R.string.assets_tab_favorites),
                        stringResource(R.string.assets_tab_notes),
                        stringResource(R.string.assets_tab_posts)
                    )
                    tabs.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            text = { Text(text = title) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            PageStateContent(
                state = pageState,
                modifier = Modifier.fillMaxSize(),
                onRetry = { scope.launch { load() } }
            ) { data ->
                when (selectedTab) {
                    0 -> FavoritesTab(
                        favorites = data.favorites,
                        selectedCourseTitle = selectedCourseTitle,
                        onSelectCourse = { selectedCourseTitle = it },
                        onCancelFavorite = { favorite ->
                            scope.launch {
                                AssetsRepository.cancelFavorite(favorite.id)
                                updateData { current ->
                                    current.copy(favorites = current.favorites.filterNot { it.id == favorite.id })
                                }
                                snackbarHostState.showSnackbar(favoriteRemovedText)
                            }
                        },
                        onOpenCourse = { courseId ->
                            onOpenCourse(courseId)
                        },
                        onWithdrawnClick = { showMessage(withdrawnTip) }
                    )

                    1 -> NotesTab(
                        notes = data.notes,
                        selectedCourseTitle = selectedCourseTitle,
                        onSelectCourse = { selectedCourseTitle = it },
                        onPublishNote = onPublishNote,
                        onAddNote = {
                            editingNote = null
                            showNoteDialog = true
                        },
                        onEditNote = { note ->
                            editingNote = note
                            showNoteDialog = true
                        },
                        onDeleteNote = { note ->
                            scope.launch {
                                AssetsRepository.deleteNote(note.id)
                                updateData { current ->
                                    current.copy(notes = current.notes.filterNot { it.id == note.id })
                                }
                                snackbarHostState.showSnackbar(noteDeletedText)
                            }
                        }
                    )

                    else -> PostsTab(
                        posts = data.posts,
                        selectedCourseTitle = selectedCourseTitle,
                        onSelectCourse = { selectedCourseTitle = it },
                        onOpenPost = { post ->
                            if (post.withdrawn) {
                                showMessage(withdrawnTip)
                            } else {
                                onOpenPost(post.id)
                            }
                        },
                        onWithdrawnClick = { showMessage(withdrawnTip) }
                    )
                }
            }
        }
    }

    if (showNoteDialog) {
        val courses = (pageState as? PageState.Success)?.data?.courses.orEmpty()
        NoteEditorDialog(
            courses = courses,
            initialNote = editingNote,
            defaultCourseId = selectedCourseTitle?.let { title ->
                courses.firstOrNull { it.title == title }?.id
            },
            onDismiss = { showNoteDialog = false },
            onConfirm = { course, lesson, content ->
                val draft = NoteItem(
                    id = editingNote?.id ?: "",
                    courseId = course.id,
                    courseTitle = course.title,
                    lessonId = lesson?.id,
                    lessonTitle = lesson?.title,
                    content = content,
                    updatedAt = "刚刚"
                )
                scope.launch {
                    val saved = AssetsRepository.saveNote(draft)
                    updateData { current ->
                        val exists = current.notes.any { it.id == saved.id }
                        val notes = if (exists) {
                            current.notes.map { if (it.id == saved.id) saved else it }
                        } else {
                            listOf(saved) + current.notes
                        }
                        current.copy(notes = notes)
                    }
                    showNoteDialog = false
                    snackbarHostState.showSnackbar(noteSavedText)
                }
            }
        )
    }
}

@Composable
private fun CourseFilterRow(
    courses: List<String>,
    selectedCourseTitle: String?,
    onSelectCourse: (String?) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            FilterChip(
                selected = selectedCourseTitle == null,
                onClick = { onSelectCourse(null) },
                label = { Text(text = stringResource(R.string.assets_filter_all_courses)) },
                colors = assetsChipColors()
            )
        }
        items(courses) { courseTitle ->
            FilterChip(
                selected = selectedCourseTitle == courseTitle,
                onClick = { onSelectCourse(courseTitle) },
                label = { Text(text = courseTitle) },
                colors = assetsChipColors()
            )
        }
    }
}

@Composable
private fun assetsChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
    selectedLabelColor = MaterialTheme.colorScheme.primary,
    containerColor = MaterialTheme.colorScheme.surface,
    labelColor = MaterialTheme.colorScheme.onSurfaceVariant
)

@Composable
private fun FavoritesTab(
    favorites: List<FavoriteItem>,
    selectedCourseTitle: String?,
    onSelectCourse: (String?) -> Unit,
    onCancelFavorite: (FavoriteItem) -> Unit,
    onOpenCourse: (String) -> Unit,
    onWithdrawnClick: () -> Unit
) {
    val courseOptions = favorites.map { it.courseTitle }.distinct()
    val filtered = favorites.filter { selectedCourseTitle == null || it.courseTitle == selectedCourseTitle }

    Column(modifier = Modifier.fillMaxSize()) {
        Spacer(modifier = Modifier.height(8.dp))
        CourseFilterRow(
            courses = courseOptions,
            selectedCourseTitle = selectedCourseTitle,
            onSelectCourse = onSelectCourse
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (filtered.isEmpty()) {
            AssetsEmptyState(text = stringResource(R.string.assets_empty_favorites))
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { favorite ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (favorite.withdrawn) onWithdrawnClick() else onOpenCourse(favorite.courseId)
                            },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = favorite.courseTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (favorite.withdrawn) {
                                    WithdrawnBadge()
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = favorite.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = favorite.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = stringResource(R.string.assets_updated_at, favorite.updatedAt),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { onCancelFavorite(favorite) }) {
                                    Text(text = stringResource(R.string.assets_favorites_cancel))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotesTab(
    notes: List<NoteItem>,
    selectedCourseTitle: String?,
    onSelectCourse: (String?) -> Unit,
    onPublishNote: () -> Unit,
    onAddNote: () -> Unit,
    onEditNote: (NoteItem) -> Unit,
    onDeleteNote: (NoteItem) -> Unit
) {
    val courseOptions = notes.map { it.courseTitle }.distinct()
    val filtered = notes.filter { selectedCourseTitle == null || it.courseTitle == selectedCourseTitle }

    Column(modifier = Modifier.fillMaxSize()) {
        Spacer(modifier = Modifier.height(8.dp))
        CourseFilterRow(
            courses = courseOptions,
            selectedCourseTitle = selectedCourseTitle,
            onSelectCourse = onSelectCourse
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
        ) {
            OutlinedButton(
                onClick = onPublishNote,
                shape = RoundedCornerShape(50)
            ) {
                Text(text = stringResource(R.string.note_publish_entry))
            }
            Button(
                onClick = onAddNote,
                shape = RoundedCornerShape(50)
            ) {
                Text(text = stringResource(R.string.assets_notes_add))
            }
        }
        if (filtered.isEmpty()) {
            AssetsEmptyState(text = stringResource(R.string.assets_empty_notes))
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { note ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = note.courseTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (note.withdrawn) WithdrawnBadge()
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = note.content,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!note.lessonTitle.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.assets_associate_lesson, note.lessonTitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = stringResource(R.string.assets_updated_at, note.updatedAt),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { onEditNote(note) }) {
                                    Text(text = stringResource(R.string.assets_notes_edit))
                                }
                                TextButton(onClick = { onDeleteNote(note) }) {
                                    Text(text = stringResource(R.string.assets_notes_delete))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PostsTab(
    posts: List<PostItem>,
    selectedCourseTitle: String?,
    onSelectCourse: (String?) -> Unit,
    onOpenPost: (PostItem) -> Unit,
    onWithdrawnClick: () -> Unit
) {
    val courseOptions = posts.map { it.courseTitle }.distinct()
    val filtered = posts.filter { selectedCourseTitle == null || it.courseTitle == selectedCourseTitle }

    Column(modifier = Modifier.fillMaxSize()) {
        Spacer(modifier = Modifier.height(8.dp))
        CourseFilterRow(
            courses = courseOptions,
            selectedCourseTitle = selectedCourseTitle,
            onSelectCourse = onSelectCourse
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (filtered.isEmpty()) {
            AssetsEmptyState(text = stringResource(R.string.assets_empty_posts))
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { post ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (post.withdrawn) onWithdrawnClick() else onOpenPost(post)
                            },
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = post.courseTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (post.withdrawn) WithdrawnBadge()
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = post.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = post.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.assets_updated_at, post.updatedAt),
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

@Composable
private fun WithdrawnBadge() {
    Text(
        text = stringResource(R.string.assets_withdrawn),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier
            .padding(start = 8.dp)
    )
}

@Composable
private fun AssetsEmptyState(text: String) {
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

@Composable
private fun NoteEditorDialog(
    courses: List<Course>,
    initialNote: NoteItem?,
    defaultCourseId: String?,
    onDismiss: () -> Unit,
    onConfirm: (course: Course, lesson: Lesson?, content: String) -> Unit
) {
    var selectedCourseId by remember {
        mutableStateOf(initialNote?.courseId ?: defaultCourseId ?: courses.firstOrNull()?.id.orEmpty())
    }
    var selectedLessonId by remember { mutableStateOf(initialNote?.lessonId) }
    var content by remember { mutableStateOf(initialNote?.content.orEmpty()) }
    var contentError by remember { mutableStateOf<String?>(null) }
    var lessons by remember { mutableStateOf<List<Lesson>>(emptyList()) }

    LaunchedEffect(selectedCourseId) {
        lessons = if (selectedCourseId.isBlank()) {
            emptyList()
        } else {
            runCatching {
                CourseContentRepository.getChapters(selectedCourseId).flatMap { it.lessons }
            }.getOrDefault(emptyList())
        }
    }

    val contentRequired = stringResource(R.string.assets_note_content_required)
    val selectedCourse = courses.firstOrNull { it.id == selectedCourseId }
    val selectedLesson = lessons.firstOrNull { it.id == selectedLessonId }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(
                    if (initialNote == null) R.string.assets_note_dialog_title_add
                    else R.string.assets_note_dialog_title_edit
                )
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.assets_note_label_course),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(courses, key = { it.id }) { course ->
                        FilterChip(
                            selected = selectedCourseId == course.id,
                            onClick = {
                                selectedCourseId = course.id
                                selectedLessonId = null
                            },
                            label = { Text(text = course.title) },
                            colors = assetsChipColors()
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.assets_note_label_lesson),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedLessonId == null,
                            onClick = { selectedLessonId = null },
                            label = { Text(text = stringResource(R.string.assets_note_label_none)) },
                            colors = assetsChipColors()
                        )
                    }
                    items(lessons, key = { it.id }) { lesson ->
                        FilterChip(
                            selected = selectedLessonId == lesson.id,
                            onClick = { selectedLessonId = lesson.id },
                            label = { Text(text = lesson.title) },
                            colors = assetsChipColors()
                        )
                    }
                }

                OutlinedTextField(
                    value = content,
                    onValueChange = {
                        content = it
                        contentError = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(text = stringResource(R.string.assets_note_label_content)) },
                    isError = contentError != null,
                    supportingText = contentError?.let { { Text(text = it) } },
                    minLines = 4,
                    shape = MaterialTheme.shapes.medium
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val text = content.trim()
                    if (text.isEmpty()) {
                        contentError = contentRequired
                        return@TextButton
                    }
                    val course = selectedCourse ?: return@TextButton
                    onConfirm(course, selectedLesson, text)
                }
            ) {
                Text(text = stringResource(R.string.assets_note_action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.assets_note_action_cancel))
            }
        },
        containerColor = MaterialTheme.colorScheme.surface
    )
}
