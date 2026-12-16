package com.zhixing.smartlearning.ui.student.courses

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.zhixing.smartlearning.R
import com.zhixing.smartlearning.data.mock.MockCourseRepository
import com.zhixing.smartlearning.data.model.Course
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
    modifier: Modifier = Modifier
) {
    var searchInput by rememberSaveable { mutableStateOf("") }
    var debouncedKeyword by rememberSaveable { mutableStateOf("") }
    var categoryId by rememberSaveable { mutableStateOf(MockCourseRepository.ALL_CATEGORY_ID) }
    var sort by rememberSaveable { mutableStateOf(CourseSort.LATEST) }

    var listState by remember { mutableStateOf<PageState<List<Course>>>(PageState.Loading) }
    var page by remember { mutableIntStateOf(0) }
    var hasMore by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var isLoadingMore by remember { mutableStateOf(false) }

    // 请求序号：筛选条件变化 / 刷新时递增，避免旧请求结果覆盖新结果
    var generation by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    suspend fun loadFirstPage() {
        val gen = ++generation
        listState = PageState.Loading
        page = 0
        hasMore = true
        isLoadingMore = false
        try {
            // 数据请求位置：真实实现替换为 GET /courses（keyword/category_id/sort/page/page_size）
            val result = MockCourseRepository.fetchCourses(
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
                // 真实接口：401 -> PageState.Unauthorized，403 -> PageState.Forbidden
                listState = PageState.Error(e.message)
            }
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
                val result = MockCourseRepository.fetchCourses(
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
                val result = MockCourseRepository.fetchCourses(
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
            PageStateContent(
                state = listState,
                onRetry = { scope.launch { loadFirstPage() } }
            ) { courses ->
                CoursesGrid(
                    courses = courses,
                    isLoadingMore = isLoadingMore,
                    hasMore = hasMore,
                    onCourseClick = onCourseClick,
                    onLoadMore = { loadMore() }
                )
            }
        }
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
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(MockCourseRepository.categories, key = { it.id }) { category ->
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
    onLoadMore: () -> Unit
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
                onClick = { onCourseClick(course.id) }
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
