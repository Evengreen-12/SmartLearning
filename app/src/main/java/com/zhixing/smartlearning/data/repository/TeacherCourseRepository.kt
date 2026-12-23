package com.zhixing.smartlearning.data.repository

import android.content.Context
import android.net.Uri
import com.zhixing.smartlearning.data.model.CourseLevel
import com.zhixing.smartlearning.data.model.TeacherChapter
import com.zhixing.smartlearning.data.model.TeacherCourse
import com.zhixing.smartlearning.data.model.TeacherCourseStatus
import com.zhixing.smartlearning.data.model.TeacherLesson
import com.zhixing.smartlearning.data.model.TeacherMaterial
import com.zhixing.smartlearning.data.remote.ChapterRequest
import com.zhixing.smartlearning.data.remote.MoveRequest
import com.zhixing.smartlearning.data.remote.StudentServiceLocator
import com.zhixing.smartlearning.data.remote.TeacherCourseDetailDto
import com.zhixing.smartlearning.data.remote.TeacherCourseDto
import com.zhixing.smartlearning.data.remote.TeacherCourseRequest
import com.zhixing.smartlearning.data.remote.TeacherLessonRequest
import com.zhixing.smartlearning.data.remote.TeacherMaterialDto
import com.zhixing.smartlearning.data.remote.apiCall
import com.zhixing.smartlearning.data.remote.toRemoteId
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import okio.source
import java.util.Locale

/** 教师端课程 / 章节 / 课时 / 资料数据源，全部走真实后端接口。 */
object TeacherCourseRepository {

    private val teacherApi get() = StudentServiceLocator.teacherApi
    private val studentApi get() = StudentServiceLocator.api

    private var categoryIds: Map<String, Long>? = null

    suspend fun getCourses(): List<TeacherCourse> =
        apiCall { teacherApi.courses() }.items.map { it.toTeacherCourse() }

    suspend fun getCourse(courseId: String): TeacherCourse =
        apiCall { teacherApi.courseDetail(courseId.toRemoteId()) }.toTeacherCourse()

    suspend fun createCourse(
        title: String,
        description: String,
        category: String,
        level: String,
        publishNow: Boolean,
        coverUrl: String? = null
    ): String {
        val id = apiCall {
            teacherApi.createCourse(
                TeacherCourseRequest(
                    title, description, categoryIdFor(category), CourseLevel.saveValue(level),
                    coverUrl?.takeIf { it.isNotBlank() }
                )
            )
        }.id
        if (publishNow) {
            apiCall { teacherApi.publishCourse(id) }
        }
        return id.toString()
    }

    suspend fun updateCourse(
        courseId: String,
        title: String,
        description: String,
        category: String,
        level: String
    ) {
        apiCall {
            teacherApi.updateCourse(
                courseId.toRemoteId(),
                TeacherCourseRequest(title, description, categoryIdFor(category), CourseLevel.saveValue(level))
            )
        }
    }

    suspend fun publishCourse(courseId: String) {
        apiCall { teacherApi.publishCourse(courseId.toRemoteId()) }
    }

    suspend fun unpublishCourse(courseId: String) {
        apiCall { teacherApi.unpublishCourse(courseId.toRemoteId()) }
    }

    /** 删除课程：仅当没有学生选课与学习记录时后端允许删除，否则提示改用下架。 */
    suspend fun deleteCourse(courseId: String) {
        apiCall { teacherApi.deleteCourse(courseId.toRemoteId()) }
    }

    /** 上传课程封面（真实图片文件 → 后端持久化目录，返回带版本号的公开地址）。 */
    suspend fun uploadCourseCover(
        context: Context,
        courseId: String,
        uri: Uri,
        name: String,
        sizeBytes: Long = -1L,
        mimeType: String? = null
    ) {
        val mime = (mimeType ?: context.contentResolver.getType(uri))
            ?.toMediaTypeOrNull() ?: "image/*".toMediaTypeOrNull()
        val body = com.zhixing.smartlearning.data.upload.ContentUriRequestBody(
            context = context,
            uri = uri,
            mediaType = mime,
            declaredLength = sizeBytes
        )
        val part = MultipartBody.Part.createFormData("file", name, body)
        apiCall { teacherApi.uploadCourseCover(courseId.toRemoteId(), part) }
    }

    // ---------------- 章节 / 课时 ----------------

    suspend fun addChapter(courseId: String, title: String) {
        apiCall { teacherApi.createChapter(courseId.toRemoteId(), ChapterRequest(title)) }
    }

    suspend fun renameChapter(courseId: String, chapterId: String, title: String) {
        apiCall { teacherApi.updateChapter(chapterId.toRemoteId(), ChapterRequest(title)) }
    }

    suspend fun deleteChapter(courseId: String, chapterId: String) {
        apiCall { teacherApi.deleteChapter(chapterId.toRemoteId()) }
    }

    suspend fun moveChapter(courseId: String, chapterId: String, up: Boolean) {
        apiCall { teacherApi.moveChapter(chapterId.toRemoteId(), MoveRequest(if (up) "up" else "down")) }
    }

    suspend fun addLesson(courseId: String, chapterId: String, title: String, durationMinutes: Int) {
        apiCall {
            teacherApi.createLesson(
                chapterId.toRemoteId(),
                TeacherLessonRequest(title, durationMinutes * 60)
            )
        }
    }

    suspend fun updateLesson(
        courseId: String,
        chapterId: String,
        lessonId: String,
        title: String,
        durationMinutes: Int
    ) {
        apiCall {
            teacherApi.updateLesson(
                lessonId.toRemoteId(),
                TeacherLessonRequest(title, durationMinutes * 60)
            )
        }
    }

    suspend fun deleteLesson(courseId: String, chapterId: String, lessonId: String) {
        apiCall { teacherApi.deleteLesson(lessonId.toRemoteId()) }
    }

    suspend fun moveLesson(courseId: String, chapterId: String, lessonId: String, up: Boolean) {
        apiCall { teacherApi.moveLesson(lessonId.toRemoteId(), MoveRequest(if (up) "up" else "down")) }
    }

    // ---------------- 资料 ----------------

    /** 上传真实课件文件（multipart），文件内容从所选 content:// 流式读取并回调真实进度。 */
    suspend fun uploadMaterial(
        context: Context,
        courseId: String,
        chapterId: String,
        lessonId: String,
        uri: Uri,
        name: String,
        type: String,
        sizeBytes: Long = -1L,
        mimeType: String? = null,
        onProgress: (Float) -> Unit = {},
        isCancelled: () -> Boolean = { false }
    ) {
        val mime = (mimeType ?: context.contentResolver.getType(uri))?.toMediaTypeOrNull()
        val fileBody = com.zhixing.smartlearning.data.upload.ContentUriRequestBody(
            context = context,
            uri = uri,
            mediaType = mime,
            declaredLength = sizeBytes,
            onProgress = { sent, total ->
                if (total > 0) onProgress((sent.toFloat() / total).coerceIn(0f, 1f))
            },
            isCancelled = isCancelled
        )
        val part = MultipartBody.Part.createFormData("file", name, fileBody)
        val textType = "text/plain".toMediaTypeOrNull()
        apiCall {
            teacherApi.uploadResource(
                courseId = courseId.toRemoteId().toString().toRequestBody(textType),
                lessonId = lessonId.toRemoteId().toString().toRequestBody(textType),
                title = name.toRequestBody(textType),
                file = part
            )
        }
    }

    /**
     * 上传课时视频（真实文件）：先上传到后端，后端落盘并写入 videos 表，
     * 同时把 `/api/v1/videos/{id}/stream` 写回 `course_lessons.video_url`。
     */
    suspend fun uploadLessonVideo(
        context: Context,
        lessonId: String,
        uri: Uri,
        name: String,
        durationSeconds: Int? = null,
        sizeBytes: Long = -1L,
        mimeType: String? = null,
        onProgress: (Float) -> Unit = {},
        isCancelled: () -> Boolean = { false }
    ): com.zhixing.smartlearning.data.remote.TeacherVideoDto {
        val mime = (mimeType ?: context.contentResolver.getType(uri))
            ?.toMediaTypeOrNull() ?: "video/*".toMediaTypeOrNull()
        val fileBody = com.zhixing.smartlearning.data.upload.ContentUriRequestBody(
            context = context,
            uri = uri,
            mediaType = mime,
            declaredLength = sizeBytes,
            onProgress = { sent, total ->
                if (total > 0) onProgress((sent.toFloat() / total).coerceIn(0f, 1f))
            },
            isCancelled = isCancelled
        )
        val part = MultipartBody.Part.createFormData("file", name, fileBody)
        return apiCall {
            teacherApi.uploadLessonVideo(lessonId.toRemoteId(), durationSeconds, part)
        }
    }

    /** 删除课时资料（服务端会同时删除磁盘文件与数据库记录）。 */
    suspend fun deleteMaterial(resourceId: String) {
        apiCall { teacherApi.deleteResource(resourceId.toRemoteId()) }
    }

    /** 查询课时已绑定的托管视频（用于教师端预览与替换前确认）。 */
    suspend fun lessonVideos(lessonId: String): List<com.zhixing.smartlearning.data.remote.TeacherVideoDto> =
        apiCall { teacherApi.lessonVideos(lessonId.toRemoteId()) }.items

    private fun formatSize(sizeBytes: Long): String = when {
        sizeBytes >= 1024L * 1024 * 1024 ->
            String.format(Locale.US, "%.1f GB", sizeBytes / 1024.0 / 1024.0 / 1024.0)
        sizeBytes >= 1024L * 1024 ->
            String.format(Locale.US, "%.1f MB", sizeBytes / 1024.0 / 1024.0)
        sizeBytes >= 1024L -> String.format(Locale.US, "%.0f KB", sizeBytes / 1024.0)
        else -> "$sizeBytes B"
    }

    /** 课程分类名 → 分类 ID（分类来自后端 /course-categories，首次使用时加载并缓存）。 */
    private suspend fun categoryIdFor(name: String): Long? = loadedCategories()[name]

    /** 课程分类列表（真实后端分类，供编辑弹窗下拉使用）。 */
    suspend fun categoryNames(): List<String> = loadedCategories().keys.toList()

    private suspend fun loadedCategories(): Map<String, Long> =
        categoryIds ?: apiCall { studentApi.courseCategories() }
            .items.associate { it.name to it.id }
            .also { categoryIds = it }

    private fun TeacherCourseDto.toTeacherCourse(): TeacherCourse = TeacherCourse(
        id = id.toString(),
        title = title.orEmpty(),
        description = description.orEmpty(),
        category = category?.takeIf { it.isNotBlank() } ?: "未分类",
        level = CourseLevel.labelOf(level),
        status = toStatus(status),
        studentCount = studentCount,
        updatedAt = updatedAt.orEmpty(),
        coverImg = coverImg
    )

    private fun TeacherCourseDetailDto.toTeacherCourse(): TeacherCourse = TeacherCourse(
        id = id.toString(),
        title = title.orEmpty(),
        description = description.orEmpty(),
        category = category?.takeIf { it.isNotBlank() } ?: "未分类",
        level = CourseLevel.labelOf(level),
        status = toStatus(status),
        studentCount = studentCount,
        updatedAt = updatedAt.orEmpty(),
        coverImg = coverImg,
        chapters = chapters.map { chapter ->
            TeacherChapter(
                id = chapter.id.toString(),
                title = chapter.title.orEmpty(),
                lessons = chapter.lessons.map { lesson ->
                    TeacherLesson(
                        id = lesson.id.toString(),
                        title = lesson.title.orEmpty(),
                        durationMinutes = lesson.durationMinutes,
                        hasVideo = !lesson.videoUrl.isNullOrBlank(),
                        materials = lesson.materials.map { it.toTeacherMaterial() }.toMutableList()
                    )
                }.toMutableList()
            )
        }.toMutableList()
    )

    private fun TeacherMaterialDto.toTeacherMaterial(): TeacherMaterial = TeacherMaterial(
        id = id.toString(),
        name = title.orEmpty(),
        type = fileType?.takeIf { it.isNotBlank() } ?: "FILE",
        sizeText = formatSize(sizeBytes),
        url = fileUrl.orEmpty()
    )

    private fun toStatus(status: String?): TeacherCourseStatus = when (status) {
        "published" -> TeacherCourseStatus.PUBLISHED
        "archived" -> TeacherCourseStatus.UNPUBLISHED
        else -> TeacherCourseStatus.DRAFT
    }
}
