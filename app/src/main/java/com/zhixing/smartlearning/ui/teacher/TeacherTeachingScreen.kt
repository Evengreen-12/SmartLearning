package com.zhixing.smartlearning.ui.teacher

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assignment
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** 教师端「教学」Tab：题库、考试、学生学习情况、讨论、直播管理入口。 */
@Composable
fun TeacherTeachingScreen(
    onOpenQuestions: () -> Unit,
    onOpenExams: () -> Unit,
    onOpenStudents: () -> Unit,
    onOpenDiscussions: () -> Unit,
    onOpenLive: () -> Unit,
    onOpenAnnouncements: () -> Unit,
    onOpenCheckins: () -> Unit,
    modifier: Modifier = Modifier
) {
    val entries = listOf(
        TeachingEntry(Icons.Outlined.Assignment, "题库管理", "管理课程试题、答案与解析、知识点标签", onOpenQuestions),
        TeachingEntry(Icons.Outlined.EventNote, "考试管理", "创建考试、配置时长与分值、发布并查看成绩", onOpenExams),
        TeachingEntry(Icons.Outlined.Groups, "学生学习情况", "查看课程学生进度、最近学习与成绩摘要", onOpenStudents),
        TeachingEntry(Icons.Outlined.Forum, "讨论管理", "查看课程讨论、回复学生提问、管理内容", onOpenDiscussions),
        TeachingEntry(Icons.Outlined.LiveTv, "直播管理", "创建直播场次、控制直播状态、回复互动消息", onOpenLive),
        TeachingEntry(Icons.Outlined.Campaign, "公告管理", "发布课程或全站公告、编辑内容、撤回公告", onOpenAnnouncements),
        TeachingEntry(Icons.Outlined.CheckCircle, "课堂签到", "发起限时签到、查看已签到学生名单", onOpenCheckins)
    )
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "教学管理",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        entries.forEach { entry ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = entry.onClick),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = entry.icon,
                        contentDescription = entry.title,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = entry.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private data class TeachingEntry(
    val icon: ImageVector,
    val title: String,
    val description: String,
    val onClick: () -> Unit
)
