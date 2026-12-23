package com.zhixing.smartlearning.data.model

/** 教师端签到场次 */
data class TeacherCheckin(
    val id: String,
    val courseId: String,
    val courseTitle: String,
    val title: String,
    val startAt: String,
    val endAt: String,
    val active: Boolean,
    val totalStudents: Int,
    val checkedCount: Int
)

/** 教师端签到记录（某场次的已签到学生） */
data class TeacherCheckinRecord(
    val studentId: String,
    val studentName: String,
    val username: String,
    val checkedAt: String
)

/** 教师端签到详情：场次 + 记录 */
data class TeacherCheckinDetail(
    val session: TeacherCheckin,
    val records: List<TeacherCheckinRecord>
)

/** 学生端签到场次 */
data class StudentCheckin(
    val id: String,
    val courseTitle: String,
    val title: String,
    val startAt: String,
    val endAt: String,
    val active: Boolean,
    val checked: Boolean,
    val checkedAt: String
)
