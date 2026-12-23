package com.zhixing.smartlearning.ui.student.courses

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.zhixing.smartlearning.R
import com.zhixing.smartlearning.data.model.Course
import com.zhixing.smartlearning.data.model.CourseSubscriptionStatus

/**
 * 课程网格卡片：封面、标题、授课教师、简介、订阅状态。
 * 点击时通过 course.id（稳定资源 ID）跳转详情。
 */
@Composable
fun CourseCard(
    course: Course,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onSubscribe: (() -> Unit)? = null,
    onBuy: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(20.dp)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick),
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column {
            CourseCover(course = course)

            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = course.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.size(6.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = course.teacher,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.size(6.dp))

                Text(
                    text = course.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                // 电商化按钮：订阅 / 购买
                CourseActionButton(
                    course = course,
                    onSubscribe = onSubscribe,
                    onBuy = onBuy
                )
            }
        }
    }
}

/** 订阅 / 购买按钮，按课程类型与购买/订阅状态展示。 */
@Composable
private fun CourseActionButton(
    course: Course,
    onSubscribe: (() -> Unit)?,
    onBuy: (() -> Unit)?
) {
    if (onSubscribe == null && onBuy == null) return
    if (course.buyStatus) return  // 已拥有权限，无需操作

    val paid = course.courseType == "paid"
    Spacer(modifier = Modifier.size(10.dp))

    if (paid && onBuy != null) {
        // 付费课程：立即购买
        androidx.compose.material3.Button(
            onClick = onBuy,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(
                text = stringResource(R.string.courses_btn_buy) + " · " +
                    stringResource(R.string.courses_price, course.price),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
    } else if (!paid && onSubscribe != null) {
        // 免费课程：订阅
        androidx.compose.material3.Button(
            onClick = onSubscribe,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text(
                text = stringResource(R.string.courses_btn_subscribe),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun CourseCover(course: Course) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.surfaceVariant
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        if (course.coverUrl.isNullOrBlank()) {
            // 无封面地址：品牌渐变 + 课程首字，不使用外部占位图
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF1D4E89), Color(0xFF2E7BC8))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = course.title.take(1),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        } else {
            SubcomposeAsyncImage(
                model = course.coverUrl,
                contentDescription = stringResource(R.string.courses_cover_desc),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                loading = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    )
                },
                error = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF1D4E89), Color(0xFF2E7BC8))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = course.title.take(1),
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            )
        }

        // 左上角：免费 / 付费标签
        CourseTypeBadge(
            courseType = course.courseType,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
        )

        // 右上角：已购买 / 已订阅状态
        CourseStatusBadge(
            course = course,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
        )
    }
}

/** 免费 / 付费标签。 */
@Composable
private fun CourseTypeBadge(courseType: String, modifier: Modifier = Modifier) {
    val paid = courseType == "paid"
    val background = if (paid) {
        androidx.compose.ui.graphics.Color(0xFFF59E0B)
    } else {
        MaterialTheme.colorScheme.primary
    }
    Text(
        text = stringResource(if (paid) R.string.courses_type_paid else R.string.courses_type_free),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onPrimary,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

@Composable
private fun CourseStatusBadge(
    course: Course,
    modifier: Modifier = Modifier
) {
    // 已购买（拥有权限）优先显示；付费已订阅未购买显示「已订阅」
    val text = when {
        course.buyStatus -> stringResource(R.string.courses_status_bought)
        course.subscribeStatus -> stringResource(R.string.courses_status_subscribed)
        else -> null
    } ?: return
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onPrimary,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.85f))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}
