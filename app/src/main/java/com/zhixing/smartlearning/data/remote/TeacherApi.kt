package com.zhixing.smartlearning.data.remote

import com.google.gson.annotations.SerializedName
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path

/** 教师端业务接口，对应 server-java 的 `/api/v1/teacher/...` 路由。 */
interface TeacherApi {

    @GET("api/v1/teacher/courses")
    suspend fun courses(): TeacherCourseListDto

    @GET("api/v1/teacher/courses/{id}")
    suspend fun courseDetail(@Path("id") courseId: Long): TeacherCourseDetailDto

    @POST("api/v1/teacher/courses")
    suspend fun createCourse(@Body body: TeacherCourseRequest): IdDto

    @PUT("api/v1/teacher/courses/{id}")
    suspend fun updateCourse(@Path("id") courseId: Long, @Body body: TeacherCourseRequest): MessageDto

    @POST("api/v1/teacher/courses/{id}/publish")
    suspend fun publishCourse(@Path("id") courseId: Long): MessageDto

    @POST("api/v1/teacher/courses/{id}/unpublish")
    suspend fun unpublishCourse(@Path("id") courseId: Long): MessageDto

    // ---- 章节 / 课时 ----
    @POST("api/v1/teacher/courses/{id}/chapters")
    suspend fun createChapter(@Path("id") courseId: Long, @Body body: ChapterRequest): IdDto

    @PUT("api/v1/teacher/chapters/{id}")
    suspend fun updateChapter(@Path("id") chapterId: Long, @Body body: ChapterRequest): MessageDto

    @DELETE("api/v1/teacher/chapters/{id}")
    suspend fun deleteChapter(@Path("id") chapterId: Long): MessageDto

    @POST("api/v1/teacher/chapters/{id}/move")
    suspend fun moveChapter(@Path("id") chapterId: Long, @Body body: MoveRequest): MessageDto

    @POST("api/v1/teacher/chapters/{id}/lessons")
    suspend fun createLesson(@Path("id") chapterId: Long, @Body body: TeacherLessonRequest): IdDto

    @PUT("api/v1/teacher/lessons/{id}")
    suspend fun updateLesson(@Path("id") lessonId: Long, @Body body: TeacherLessonRequest): MessageDto

    @DELETE("api/v1/teacher/lessons/{id}")
    suspend fun deleteLesson(@Path("id") lessonId: Long): MessageDto

    @POST("api/v1/teacher/lessons/{id}/move")
    suspend fun moveLesson(@Path("id") lessonId: Long, @Body body: MoveRequest): MessageDto

    // ---- 资料 ----
    @POST("api/v1/teacher/resources")
    suspend fun createResource(@Body body: TeacherResourceRequest): IdDto

    @Multipart
    @POST("api/v1/teacher/resources/upload")
    suspend fun uploadResource(
        @Part("course_id") courseId: RequestBody,
        @Part("lesson_id") lessonId: RequestBody,
        @Part("title") title: RequestBody,
        @Part file: MultipartBody.Part
    ): IdDto
}

data class TeacherCourseDto(
    @SerializedName("id") val id: Long,
    @SerializedName("title") val title: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("category") val category: String? = null,
    @SerializedName("category_id") val categoryId: Long? = null,
    @SerializedName("level") val level: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("student_count") val studentCount: Int = 0,
    @SerializedName("updated_at") val updatedAt: String? = null
)

data class TeacherCourseListDto(
    @SerializedName("items") val items: List<TeacherCourseDto> = emptyList()
)

data class TeacherCourseRequest(
    @SerializedName("title") val title: String,
    @SerializedName("summary") val summary: String,
    @SerializedName("category_id") val categoryId: Long? = null,
    @SerializedName("difficulty") val difficulty: String? = null
)

data class TeacherCourseDetailDto(
    @SerializedName("id") val id: Long,
    @SerializedName("title") val title: String? = null,
    @SerializedName("description") val description: String? = null,
    @SerializedName("category") val category: String? = null,
    @SerializedName("category_id") val categoryId: Long? = null,
    @SerializedName("level") val level: String? = null,
    @SerializedName("status") val status: String? = null,
    @SerializedName("student_count") val studentCount: Int = 0,
    @SerializedName("updated_at") val updatedAt: String? = null,
    @SerializedName("chapters") val chapters: List<TeacherChapterDto> = emptyList()
)

data class TeacherChapterDto(
    @SerializedName("id") val id: Long,
    @SerializedName("title") val title: String? = null,
    @SerializedName("lessons") val lessons: List<TeacherLessonDto> = emptyList()
)

data class TeacherLessonDto(
    @SerializedName("id") val id: Long,
    @SerializedName("title") val title: String? = null,
    @SerializedName("duration_minutes") val durationMinutes: Int = 0,
    @SerializedName("description") val description: String? = null,
    @SerializedName("materials") val materials: List<TeacherMaterialDto> = emptyList()
)

data class TeacherMaterialDto(
    @SerializedName("id") val id: Long,
    @SerializedName("title") val title: String? = null,
    @SerializedName("file_type") val fileType: String? = null,
    @SerializedName("size_bytes") val sizeBytes: Long = 0,
    @SerializedName("file_url") val fileUrl: String? = null
)

data class ChapterRequest(
    @SerializedName("title") val title: String
)

data class TeacherLessonRequest(
    @SerializedName("title") val title: String,
    @SerializedName("duration_seconds") val durationSeconds: Int,
    @SerializedName("description") val description: String? = null
)

data class MoveRequest(
    @SerializedName("direction") val direction: String
)

data class TeacherResourceRequest(
    @SerializedName("course_id") val courseId: Long,
    @SerializedName("lesson_id") val lessonId: Long? = null,
    @SerializedName("title") val title: String,
    @SerializedName("file_url") val fileUrl: String,
    @SerializedName("file_type") val fileType: String,
    @SerializedName("size_bytes") val sizeBytes: Long = 0,
    @SerializedName("required") val required: Boolean = false
)

data class IdDto(
    @SerializedName("id") val id: Long
)
