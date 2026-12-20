package com.zhixing.smartlearning.ui.student.courses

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Search
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.zhixing.smartlearning.R
import com.zhixing.smartlearning.data.repository.CourseRepository
import com.zhixing.smartlearning.data.repository.CommerceRepository
import com.zhixing.smartlearning.data.repository.toCourse
import com.zhixing.smartlearning.data.model.Course
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalContext
import coil.compose.SubcomposeAsyncImage
import com.zhixing.smartlearning.data.remote.StudyNoteDto
import com.zhixing.smartlearning.data.remote.RecommendFeedDto
import com.zhixing.smartlearning.data.model.CourseSort
import com.zhixing.smartlearning.ui.components.PageState
import com.zhixing.smartlearning.ui.components.PageStateContent
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 学生端「课程」页：浏览、搜索、筛选课程。
 *
 * 结构：搜索栏 -> 分类 Tab -> 排序 -> 课程网格（含分页）。
 * 交互：实时搜索（防抖）、分类筛选、最新 / 热门排序、下拉刷新、点击卡片进详情。
 * 状态：列表区域统一走 [PageStateContent]，覆盖六种页面状态。
 *
 * 搜索 / 筛选 / 排序条件用 rememberSaveable 保存，
 * 从详情页返回（该页仍在返回栈）时会恢复之前的条件。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoursesScreen(
    onCourseClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    onNoteClick: (String) -> Unit = {}
) {
    var searchInput by rememberSaveable { mutableStateOf("") }
    var debouncedKeyword by rememberSaveable { mutableStateOf("") }
    var categoryId by rememberSaveable { mutableStateOf(CourseRepository.ALL_CATEGORY_ID) }
    var sort by rememberSaveable { mutableStateOf(CourseSort.LATEST) }

    var listState by remember { mutableStateOf<PageState<List<Course>>>(PageState.Loading) }
    var page by remember { mutableIntStateOf(0) }
    var hasMore by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var isLoadingMore by remember { mutableStateOf(false) }

    // 请求序号：筛选条件变化 / 刷新时递增，避免旧请求结果覆盖新结果
    var generation by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // 电商化：订阅 / 购买 / 支付弹窗
    var payDialogCourse by remember { mutableStateOf<Course?>(null) }
    var pendingOrderNo by remember { mutableStateOf<String?>(null) }

    suspend fun loadFirstPage() {
        val gen = ++generation
        listState = PageState.Loading
        page = 0
        hasMore = true
        isLoadingMore = false
        try {
            val result = CourseRepository.fetchCourses(
                keyword = debouncedKeyword,
                categoryId = categoryId,
                sort = sort,
                page = 1
            )
            if (gen != generation) return
            page = 1
            hasMore = result.hasMore
            listState = if (result.items.isEmpty()) {
                PageState.Empty
            } else {
                PageState.Success(result.items)
            }
        } catch (e: Exception) {
            if (gen == generation) {
                listState = PageState.Error(e.message)
            }
        }
    }

    fun toast(msg: String) {
        android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
    }

    fun subscribeCourse(course: Course) {
        scope.launch {
            runCatching { CommerceRepository.subscribe(course.id) }
                .onSuccess { loadFirstPage(); toast("订阅成功") }
                .onFailure { toast(it.message ?: "订阅失败") }
        }
    }

    fun startBuy(course: Course) {
        scope.launch {
            runCatching { CommerceRepository.createOrder(course.id) }
                .onSuccess { order ->
                    pendingOrderNo = order.orderNo
                    payDialogCourse = course
                }
                .onFailure { toast(it.message ?: "下单失败") }
        }
    }

    fun confirmPay() {
        val orderNo = pendingOrderNo ?: return
        scope.launch {
            runCatching { CommerceRepository.payOrder(orderNo) }
                .onSuccess {
                    payDialogCourse = null
                    pendingOrderNo = null
                    loadFirstPage()
                    toast("支付成功，已获得课程观看权限")
                }
                .onFailure { toast(it.message ?: "支付失败") }
        }
    }

    // 实时搜索：输入变化后防抖 300ms，避免频繁请求
    LaunchedEffect(searchInput) {
        if (searchInput.isBlank()) {
            debouncedKeyword = ""
            return@LaunchedEffect
        }
        delay(SEARCH_DEBOUNCE_MS)
        debouncedKeyword = searchInput.trim()
    }

    // 关键词 / 分类 / 排序变化时重新加载第一页
    LaunchedEffect(debouncedKeyword, categoryId, sort) {
        loadFirstPage()
    }

    // 下拉刷新：保持当前筛选条件重新拉取第一页
    fun refresh() {
        if (isRefreshing) return
        scope.launch {
            val gen = ++generation
            isRefreshing = true
            try {
                val result = CourseRepository.fetchCourses(
                    keyword = debouncedKeyword,
                    categoryId = categoryId,
                    sort = sort,
                    page = 1
                )
                if (gen == generation) {
                    page = 1
                    hasMore = result.hasMore
                    listState = if (result.items.isEmpty()) {
                        PageState.Empty
                    } else {
                        PageState.Success(result.items)
                    }
                }
            } catch (e: Exception) {
                if (gen == generation) listState = PageState.Error(e.message)
            } finally {
                isRefreshing = false
            }
        }
    }

    // 加载下一页：按 id 去重，保证分页不重复
    fun loadMore() {
        if (isLoadingMore || !hasMore) return
        val current = (listState as? PageState.Success)?.data ?: return
        val gen = generation
        val nextPage = page + 1
        isLoadingMore = true
        scope.launch {
            try {
                val result = CourseRepository.fetchCourses(
                    keyword = debouncedKeyword,
                    categoryId = categoryId,
                    sort = sort,
                    page = nextPage
                )
                if (gen != generation) return@launch
                val existingIds = current.mapTo(HashSet()) { it.id }
                val appended = result.items.filterNot { it.id in existingIds }
                page = nextPage
                hasMore = result.hasMore
                listState = PageState.Success(current + appended)
            } catch (_: Exception) {
                // 分页失败保留已有列表，用户可下拉刷新重试
            } finally {
                isLoadingMore = false
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Spacer(modifier = Modifier.height(8.dp))

        SearchField(
            value = searchInput,
            onValueChange = { searchInput = it },
            modifier = Modifier.padding(horizontal = 20.dp)
        )

        Spacer(modifier = Modifier.height(12.dp))

        CategoryRow(selectedId = categoryId, onSelect = { categoryId = it })

        Spacer(modifier = Modifier.height(8.dp))

        SortRow(sort = sort, onSortChange = { sort = it })

        Spacer(modifier = Modifier.height(4.dp))

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { refresh() },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            if (sort == CourseSort.RECOMMEND) {
                RecommendFeedContent(
                    onCourseClick = onCourseClick,
                    onNoteClick = onNoteClick,
                    onSubscribe = { subscribeCourse(it) },
                    onBuy = { startBuy(it) }
                )
            } else {
                PageStateContent(
                    state = listState,
                    onRetry = { scope.launch { loadFirstPage() } }
                ) { courses ->
                    CoursesGrid(
                        courses = courses,
                        isLoadingMore = isLoadingMore,
                        hasMore = hasMore,
                        onCourseClick = onCourseClick,
                        onLoadMore = { loadMore() },
                        onSubscribe = { subscribeCourse(it) },
                        onBuy = { startBuy(it) }
                    )
                }
            }
        }
    }

    // 模拟支付弹窗：确认支付 / 取消
    payDialogCourse?.let { course ->
        AlertDialog(
            onDismissRequest = { payDialogCourse = null; pendingOrderNo = null },
            title = { Text(text = stringResource(R.string.courses_pay_title)) },
            text = {
                Column {
                    Text(
                        text = course.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.courses_pay_amount, course.price),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { confirmPay() }) {
                    Text(text = stringResource(R.string.courses_pay_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { payDialogCourse = null; pendingOrderNo = null }) {
                    Text(text = stringResource(R.string.courses_pay_cancel))
                }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }
}

@Composable
private fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text(text = stringResource(R.string.courses_search_placeholder)) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.courses_search_clear),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            cursorColor = MaterialTheme.colorScheme.primary
        )
    )
}

@Composable
private fun CategoryRow(
    selectedId: String,
    onSelect: (String) -> Unit
) {
    val categories by CourseRepository.categories.collectAsState()
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(categories, key = { it.id }) { category ->
            FilterChip(
                selected = selectedId == category.id,
                onClick = { onSelect(category.id) },
                label = { Text(text = category.name) },
                colors = courseChipColors()
            )
        }
    }
}

@Composable
private fun SortRow(
    sort: CourseSort,
    onSortChange: (CourseSort) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.courses_sort_label),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.weight(1f))
        FilterChip(
            selected = sort == CourseSort.LATEST,
            onClick = { onSortChange(CourseSort.LATEST) },
            label = { Text(text = stringResource(R.string.courses_sort_latest)) },
            colors = courseChipColors()
        )
        Spacer(modifier = Modifier.width(8.dp))
        FilterChip(
            selected = sort == CourseSort.HOT,
            onClick = { onSortChange(CourseSort.HOT) },
            label = { Text(text = stringResource(R.string.courses_sort_hot)) },
            colors = courseChipColors()
        )
        Spacer(modifier = Modifier.width(8.dp))
        FilterChip(
            selected = sort == CourseSort.RECOMMEND,
            onClick = { onSortChange(CourseSort.RECOMMEND) },
            label = { Text(text = stringResource(R.string.courses_sort_recommend)) },
            colors = courseChipColors()
        )
    }
}

@Composable
private fun courseChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
    selectedLabelColor = MaterialTheme.colorScheme.primary,
    containerColor = MaterialTheme.colorScheme.surface,
    labelColor = MaterialTheme.colorScheme.onSurfaceVariant
)

@Composable
private fun CoursesGrid(
    courses: List<Course>,
    isLoadingMore: Boolean,
    hasMore: Boolean,
    onCourseClick: (String) -> Unit,
    onLoadMore: () -> Unit,
    onSubscribe: (Course) -> Unit,
    onBuy: (Course) -> Unit
) {
    val gridState = rememberLazyGridState()

    // 滚动到列表末尾（分页 footer 可见）时自动加载下一页
    val shouldLoadMore by remember {
        derivedStateOf {
            val info = gridState.layoutInfo
            val lastIndex = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            info.totalItemsCount > 0 && lastIndex >= info.totalItemsCount - 1
        }
    }
    LaunchedEffect(shouldLoadMore, isLoadingMore, hasMore) {
        if (shouldLoadMore && !isLoadingMore && hasMore) {
            onLoadMore()
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        state = gridState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(courses, key = { it.id }) { course ->
            CourseCard(
                course = course,
                onClick = { onCourseClick(course.id) },
                onSubscribe = { onSubscribe(course) },
                onBuy = { onBuy(course) }
            )
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            PaginationFooter(
                isLoadingMore = isLoadingMore,
                hasMore = hasMore,
                onLoadMore = onLoadMore
            )
        }
    }
}

@Composable
private fun PaginationFooter(
    isLoadingMore: Boolean,
    hasMore: Boolean,
    onLoadMore: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        when {
            isLoadingMore -> CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                strokeWidth = 2.dp
            )

            hasMore -> TextButton(onClick = onLoadMore) {
                Text(text = stringResource(R.string.courses_load_more))
            }

            else -> Text(
                text = stringResource(R.string.courses_no_more),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private const val SEARCH_DEBOUNCE_MS = 300L

// ------------------------------------------------------------------
// 为你推荐：小红书风格混合推荐流（课程卡 + 种草笔记卡）
// ------------------------------------------------------------------

@Composable
private fun RecommendFeedContent(
    onCourseClick: (String) -> Unit,
    onNoteClick: (String) -> Unit,
    onSubscribe: (Course) -> Unit,
    onBuy: (Course) -> Unit
) {
    val scope = rememberCoroutineScope()
    var pageState by remember { mutableStateOf<PageState<RecommendFeedDto>>(PageState.Loading) }

    suspend fun load() {
        pageState = PageState.Loading
        try {
            pageState = PageState.Success(CommerceRepository.getRecommendFeed())
        } catch (e: Exception) {
            pageState = PageState.Error(e.message)
        }
    }

    LaunchedEffect(Unit) { load() }

    PageStateContent(
        state = pageState,
        modifier = Modifier.fillMaxSize(),
        onRetry = { scope.launch { load() } }
    ) { feed ->
        if (feed.items.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.feed_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(feed.items.size) { index ->
                    val item = feed.items[index]
                    when (item.type) {
                        "note" -> item.note?.let { note ->
                            NoteCard(note = note, onClick = { onNoteClick(note.id.toString()) })
                        }
                        else -> item.course?.let { courseDto ->
                            val course = courseDto.toCourse()
                            CourseCard(
                                course = course,
                                onClick = { onCourseClick(course.id) },
                                onSubscribe = { onSubscribe(course) },
                                onBuy = { onBuy(course) }
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 种草笔记卡片：发布者昵称 + 内容 + 配图 + 点赞数。 */
@Composable
private fun NoteCard(note: StudyNoteDto, onClick: () -> Unit) {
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
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = note.studentName?.take(1).orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = note.studentName.orEmpty(),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.weight(1f))
                if (!note.courseTitle.isNullOrBlank()) {
                    Text(
                        text = note.courseTitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = note.content.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
            if (!note.imgUrl.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                SubcomposeAsyncImage(
                    model = note.imgUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.FavoriteBorder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "${note.likeCount}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
