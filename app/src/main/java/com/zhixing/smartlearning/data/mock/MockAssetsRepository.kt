package com.zhixing.smartlearning.data.mock

import com.zhixing.smartlearning.data.model.FavoriteItem
import com.zhixing.smartlearning.data.model.LearningRecord
import com.zhixing.smartlearning.data.model.NoteItem
import com.zhixing.smartlearning.data.model.PostItem
import kotlinx.coroutines.delay

/**
 * 个人学习资产数据源（收藏 / 笔记 / 我的帖子 / 学习记录，本地假数据）。
 * 真实接入后替换为对应后端接口。
 */
object MockAssetsRepository {

    private var noteSeq = 100

    private val favorites = mutableListOf(
        FavoriteItem(
            id = "fav-1",
            courseId = "course-1001",
            courseTitle = "Kotlin 从入门到实战",
            title = "1.2 环境准备",
            summary = "搭建 Kotlin 开发环境，完成第一个可运行项目。",
            updatedAt = "今天 10:20"
        ),
        FavoriteItem(
            id = "fav-2",
            courseId = "course-1003",
            courseTitle = "高等数学（上）",
            title = "极限与连续",
            summary = "理解函数极限的定义与常见求法。",
            updatedAt = "昨天 16:40"
        ),
        FavoriteItem(
            id = "fav-3",
            courseId = "course-1005",
            courseTitle = "大学英语四级冲刺",
            title = "高频词汇精讲",
            summary = "四级核心词汇分类记忆与真题例句。",
            updatedAt = "3 天前"
        ),
        FavoriteItem(
            id = "fav-4",
            courseId = "course-1009",
            courseTitle = "考研数学强化",
            title = "真题解析（已撤回）",
            summary = "该资料已由老师撤回。",
            updatedAt = "上周",
            withdrawn = true
        )
    )

    private val notes = mutableListOf(
        NoteItem(
            id = "note-1",
            courseId = "course-1001",
            courseTitle = "Kotlin 从入门到实战",
            lessonId = "course-1001-c1-l2",
            lessonTitle = "1.2 环境准备",
            content = "Kotlin 协程通过 suspend 关键字标记挂起函数，避免回调地狱。",
            updatedAt = "今天 09:30"
        ),
        NoteItem(
            id = "note-2",
            courseId = "course-1003",
            courseTitle = "高等数学（上）",
            lessonId = "course-1003-c2-l1",
            lessonTitle = "2.1 核心概念",
            content = "求极限时先判断类型，再选择等价无穷小或洛必达法则。",
            updatedAt = "昨天 21:15"
        ),
        NoteItem(
            id = "note-3",
            courseId = "course-1007",
            courseTitle = "UI 设计基础",
            lessonId = null,
            lessonTitle = null,
            content = "配色遵循 60-30-10 原则，主色、辅助色、强调色比例协调。",
            updatedAt = "3 天前"
        )
    )

    private val posts = mutableListOf(
        PostItem(
            id = "post-1",
            courseId = "course-1001",
            courseTitle = "Kotlin 从入门到实战",
            title = "第二章的内容有点难，大家有什么学习建议吗？",
            summary = "第二章的内容有点难，大家有什么学习建议吗？",
            content = "第二章的内容有点难，大家有什么学习建议吗？我目前是先看视频再做课后练习，但感觉协程部分还是不太理解，有同学有好的学习方法吗？",
            updatedAt = "2 小时前"
        ),
        PostItem(
            id = "post-2",
            courseId = "course-1003",
            courseTitle = "高等数学（上）",
            title = "整理了一份课前预习笔记",
            summary = "整理了一份课前预习笔记，欢迎一起交流～",
            content = "整理了一份课前预习笔记，欢迎一起交流～重点是极限计算与连续性判断的常见题型。",
            updatedAt = "昨天"
        ),
        PostItem(
            id = "post-3",
            courseId = "course-1005",
            courseTitle = "大学英语四级冲刺",
            title = "听力练习分享（已撤回）",
            summary = "帖子内容已被作者撤回。",
            content = "该帖子已撤回，无法查看具体内容。",
            updatedAt = "5 天前",
            withdrawn = true
        )
    )

    private val learningRecords = listOf(
        LearningRecord("rec-1", "Kotlin 从入门到实战", "1.2 环境准备", "今天 10:05"),
        LearningRecord("rec-2", "高等数学（上）", "2.3 常见问题", "今天 09:12"),
        LearningRecord("rec-3", "大学英语四级冲刺", "高频词汇精讲", "昨天 20:30"),
        LearningRecord("rec-4", "UI 设计基础", "版式与配色", "3 天前"),
        LearningRecord("rec-5", "考研数学强化", "真题解析", "上周")
    )

    suspend fun getFavorites(): List<FavoriteItem> {
        delay(300)
        return favorites.toList()
    }

    suspend fun cancelFavorite(favoriteId: String) {
        delay(200)
        favorites.removeAll { it.id == favoriteId }
    }

    suspend fun getNotes(): List<NoteItem> {
        delay(300)
        return notes.toList()
    }

    suspend fun saveNote(note: NoteItem): NoteItem {
        delay(300)
        val index = notes.indexOfFirst { it.id == note.id }
        return if (index >= 0) {
            val saved = note.copy(updatedAt = "刚刚")
            notes[index] = saved
            saved
        } else {
            val saved = note.copy(
                id = nextNoteId(),
                updatedAt = "刚刚"
            )
            notes.add(0, saved)
            saved
        }
    }

    suspend fun deleteNote(noteId: String) {
        delay(200)
        notes.removeAll { it.id == noteId }
    }

    suspend fun getPosts(): List<PostItem> {
        delay(300)
        return posts.toList()
    }

    suspend fun findPost(postId: String): PostItem? {
        delay(200)
        return posts.firstOrNull { it.id == postId }
    }

    suspend fun getLearningRecords(): List<LearningRecord> {
        delay(300)
        return learningRecords
    }

    private fun nextNoteId(): String = "note-${noteSeq++}"
}
