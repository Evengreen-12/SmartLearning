package com.zhixing.smartlearning.dto.business;

import java.util.List;

/** 课堂签到相关 DTO（snake_case 由全局 Jackson 策略负责）。 */
public final class CheckinDtos {

    private CheckinDtos() {
    }

    /** 教师创建签到场次：duration_minutes 为开放时长（默认 10 分钟）。 */
    public record CreateCheckinRequest(Long courseId, String title, Integer durationMinutes) {
    }

    public record TeacherCheckinDto(long id, long courseId, String courseTitle, String title,
                                    String startAt, String endAt, boolean active,
                                    int totalStudents, int checkedCount) {
    }

    public record TeacherCheckinListDto(List<TeacherCheckinDto> items) {
    }

    public record CheckinRecordDto(long studentId, String studentName, String username,
                                   String checkedAt) {
    }

    public record TeacherCheckinDetailDto(TeacherCheckinDto session,
                                          List<CheckinRecordDto> records) {
    }

    public record StudentCheckinDto(long id, long courseId, String courseTitle, String title,
                                    String startAt, String endAt, boolean active, boolean checked,
                                    String checkedAt) {
    }

    public record StudentCheckinListDto(List<StudentCheckinDto> items) {
    }
}
