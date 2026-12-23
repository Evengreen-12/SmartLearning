package com.zhixing.smartlearning.data.repository

import com.zhixing.smartlearning.data.model.TeacherCheckin
import com.zhixing.smartlearning.data.model.TeacherCheckinDetail
import com.zhixing.smartlearning.data.model.TeacherCheckinRecord
import com.zhixing.smartlearning.data.model.StudentCheckin
import com.zhixing.smartlearning.data.remote.CheckinCreateRequest
import com.zhixing.smartlearning.data.remote.StudentServiceLocator
import com.zhixing.smartlearning.data.remote.apiCall
import com.zhixing.smartlearning.data.remote.toRemoteId

/** 课堂签到数据源：教师发起/查看/删除，学生签到/历史，全部走真实后端。 */
object CheckinRepository {

    private val teacherApi get() = StudentServiceLocator.teacherApi
    private val studentApi get() = StudentServiceLocator.api

    // ---------------- 教师 ----------------

    suspend fun teacherCheckins(courseId: String?): List<TeacherCheckin> =
        apiCall { teacherApi.checkins(courseId?.toRemoteId()) }.items.map { dto ->
            TeacherCheckin(
                id = dto.id.toString(),
                courseId = dto.courseId.toString(),
                courseTitle = dto.courseTitle.orEmpty(),
                title = dto.title.orEmpty(),
                startAt = dto.startAt.orEmpty(),
                endAt = dto.endAt.orEmpty(),
                active = dto.active,
                totalStudents = dto.totalStudents,
                checkedCount = dto.checkedCount
            )
        }

    suspend fun createCheckin(courseId: String, title: String, durationMinutes: Int) {
        apiCall {
            teacherApi.createCheckin(
                CheckinCreateRequest(courseId.toRemoteId(), title, durationMinutes)
            )
        }
    }

    suspend fun teacherDetail(sessionId: String): TeacherCheckinDetail {
        val dto = apiCall { teacherApi.checkinDetail(sessionId.toRemoteId()) }
        return TeacherCheckinDetail(
            session = TeacherCheckin(
                id = dto.session.id.toString(),
                courseId = dto.session.courseId.toString(),
                courseTitle = dto.session.courseTitle.orEmpty(),
                title = dto.session.title.orEmpty(),
                startAt = dto.session.startAt.orEmpty(),
                endAt = dto.session.endAt.orEmpty(),
                active = dto.session.active,
                totalStudents = dto.session.totalStudents,
                checkedCount = dto.session.checkedCount
            ),
            records = dto.records.map {
                TeacherCheckinRecord(
                    studentId = it.studentId.toString(),
                    studentName = it.studentName.orEmpty(),
                    username = it.username.orEmpty(),
                    checkedAt = it.checkedAt.orEmpty()
                )
            }
        )
    }

    suspend fun deleteCheckin(sessionId: String) {
        apiCall { teacherApi.deleteCheckin(sessionId.toRemoteId()) }
    }

    // ---------------- 学生 ----------------

    suspend fun studentCheckins(): List<StudentCheckin> =
        apiCall { studentApi.checkins() }.items.map { dto ->
            StudentCheckin(
                id = dto.id.toString(),
                courseTitle = dto.courseTitle.orEmpty(),
                title = dto.title.orEmpty(),
                startAt = dto.startAt.orEmpty(),
                endAt = dto.endAt.orEmpty(),
                active = dto.active,
                checked = dto.checked,
                checkedAt = dto.checkedAt.orEmpty()
            )
        }

    /** 学生签到，返回服务端提示文案（成功 / 已签到）。 */
    suspend fun checkin(sessionId: String): String =
        apiCall { studentApi.checkin(sessionId.toRemoteId()) }.message.orEmpty()
}
