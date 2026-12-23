package com.zhixing.smartlearning.service;

import com.zhixing.smartlearning.dao.CheckinDao;
import com.zhixing.smartlearning.dao.CourseDao;
import com.zhixing.smartlearning.db.Tx;
import com.zhixing.smartlearning.dto.business.CheckinDtos;
import com.zhixing.smartlearning.dto.business.CourseDtos;
import com.zhixing.smartlearning.exception.ApiException;
import com.zhixing.smartlearning.util.TimeUtil;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 课堂签到业务：教师发起 / 查看 / 删除，学生签到 / 查看历史。 */
public final class CheckinService {

    private CheckinService() {
    }

    /** 教师发起签到：默认开放 10 分钟，最长 120 分钟。 */
    public static long create(long teacherId, CheckinDtos.CreateCheckinRequest request) {
        if (request == null || request.courseId() == null) {
            throw ApiException.validation("请选择课程");
        }
        if (request.title() == null || request.title().isBlank()) {
            throw ApiException.validation("签到标题不能为空");
        }
        int minutes = request.durationMinutes() == null ? 10 : request.durationMinutes();
        if (minutes < 1 || minutes > 120) {
            throw ApiException.validation("签到开放时长需在 1 到 120 分钟之间");
        }
        LocalDateTime start = TimeUtil.utcNow();
        LocalDateTime end = start.plusMinutes(minutes);
        return Tx.inTransaction(connection -> {
            CourseDao.requireCourseOwner(connection, request.courseId(), teacherId);
            return CheckinDao.createSession(connection, request.courseId(), teacherId,
                    request.title().trim(), start, end);
        });
    }

    public static CheckinDtos.TeacherCheckinListDto listForTeacher(long teacherId, Long courseId) {
        return Tx.inTransaction(connection -> {
            List<CheckinDtos.TeacherCheckinDto> items = new ArrayList<>();
            for (CheckinDao.SessionRow row : CheckinDao.listByTeacher(connection, teacherId,
                    courseId)) {
                items.add(toTeacherDto(row));
            }
            return new CheckinDtos.TeacherCheckinListDto(items);
        });
    }

    public static CheckinDtos.TeacherCheckinDetailDto detail(long teacherId, long sessionId) {
        return Tx.inTransaction(connection -> {
            CheckinDao.SessionRow row = CheckinDao.findSession(connection, sessionId);
            if (row == null) {
                throw ApiException.notFound();
            }
            if (row.teacherId() != teacherId) {
                throw ApiException.forbidden("只能查看自己发起的签到");
            }
            List<CheckinDtos.CheckinRecordDto> records = new ArrayList<>();
            for (CheckinDao.RecordRow record : CheckinDao.listRecords(connection, sessionId)) {
                records.add(new CheckinDtos.CheckinRecordDto(record.studentId(),
                        record.studentName(), record.username(),
                        TimeUtil.toScheduleText(record.checkedAt())));
            }
            return new CheckinDtos.TeacherCheckinDetailDto(toTeacherDto(row), records);
        });
    }

    public static CourseDtos.MessageDto delete(long teacherId, long sessionId) {
        return Tx.inTransaction(connection -> {
            CheckinDao.SessionRow row = CheckinDao.findSession(connection, sessionId);
            if (row == null) {
                throw ApiException.notFound();
            }
            if (row.teacherId() != teacherId) {
                throw ApiException.forbidden("只能删除自己发起的签到");
            }
            CheckinDao.deleteSession(connection, sessionId);
            return new CourseDtos.MessageDto("签到已删除");
        });
    }

    public static CheckinDtos.StudentCheckinListDto listForStudent(long studentId) {
        return Tx.inTransaction(connection -> {
            LocalDateTime now = TimeUtil.utcNow();
            List<CheckinDtos.StudentCheckinDto> items = new ArrayList<>();
            for (CheckinDao.SessionRow row : CheckinDao.listForStudent(connection, studentId)) {
                LocalDateTime checkedAt = CheckinDao.findCheckinTime(connection, row.id(),
                        studentId);
                items.add(new CheckinDtos.StudentCheckinDto(row.id(), row.courseId(),
                        row.courseTitle(), row.title(), TimeUtil.toScheduleText(row.startAt()),
                        TimeUtil.toScheduleText(row.endAt()), row.active(now), checkedAt != null,
                        checkedAt == null ? null : TimeUtil.toScheduleText(checkedAt)));
            }
            return new CheckinDtos.StudentCheckinListDto(items);
        });
    }

    public static CourseDtos.MessageDto checkin(long studentId, long sessionId) {
        return Tx.inTransaction(connection -> {
            CheckinDao.SessionRow row = CheckinDao.findSession(connection, sessionId);
            if (row == null) {
                throw ApiException.notFound();
            }
            if (!CheckinDao.isEnrolled(connection, row.courseId(), studentId)) {
                throw ApiException.notEnrolled();
            }
            LocalDateTime now = TimeUtil.utcNow();
            if (!row.active(now)) {
                throw ApiException.validation("签到已结束或尚未开始");
            }
            boolean inserted = CheckinDao.checkin(connection, sessionId, studentId, now);
            return new CourseDtos.MessageDto(inserted ? "签到成功" : "你已经签过到了");
        });
    }

    private static CheckinDtos.TeacherCheckinDto toTeacherDto(CheckinDao.SessionRow row) {
        return new CheckinDtos.TeacherCheckinDto(row.id(), row.courseId(), row.courseTitle(),
                row.title(), TimeUtil.toScheduleText(row.startAt()),
                TimeUtil.toScheduleText(row.endAt()), row.active(TimeUtil.utcNow()),
                row.totalStudents(), row.checkedCount());
    }
}
