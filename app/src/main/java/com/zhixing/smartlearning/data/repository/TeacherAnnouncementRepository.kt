package com.zhixing.smartlearning.data.repository

import com.zhixing.smartlearning.data.model.TeacherAnnouncement
import com.zhixing.smartlearning.data.remote.StudentServiceLocator
import com.zhixing.smartlearning.data.remote.TeacherAnnouncementRequest
import com.zhixing.smartlearning.data.remote.apiCall
import com.zhixing.smartlearning.data.remote.toRemoteId

/** 教师端公告数据源：列表 / 发布 / 编辑 / 撤回，全部走真实后端。 */
object TeacherAnnouncementRepository {

    private val api get() = StudentServiceLocator.teacherApi

    suspend fun list(): List<TeacherAnnouncement> =
        apiCall { api.teacherAnnouncements() }.items.map { dto ->
            TeacherAnnouncement(
                id = dto.id.toString(),
                courseId = dto.courseId?.toString(),
                courseTitle = dto.courseTitle,
                title = dto.title.orEmpty(),
                content = dto.content.orEmpty(),
                publishedAt = dto.publishedAt.orEmpty()
            )
        }

    suspend fun create(courseId: String?, title: String, content: String) {
        apiCall {
            api.createAnnouncement(
                TeacherAnnouncementRequest(
                    courseId = courseId?.toRemoteId(),
                    title = title,
                    content = content
                )
            )
        }
    }

    suspend fun update(announcementId: String, courseId: String?, title: String, content: String) {
        apiCall {
            api.updateAnnouncement(
                announcementId.toRemoteId(),
                TeacherAnnouncementRequest(
                    courseId = courseId?.toRemoteId(),
                    title = title,
                    content = content
                )
            )
        }
    }

    suspend fun delete(announcementId: String) {
        apiCall { api.deleteAnnouncement(announcementId.toRemoteId()) }
    }
}
