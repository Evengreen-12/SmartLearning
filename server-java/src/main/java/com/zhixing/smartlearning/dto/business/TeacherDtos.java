package com.zhixing.smartlearning.dto.business;

import java.util.List;

/**
 * 教师端最小业务接口 DTO（只覆盖学生端运行所依赖的教师能力）。
 */
public final class TeacherDtos {

    private TeacherDtos() {
    }

    public record CreateCourseRequest(String title, String summary, String coverUrl,
                                      Long categoryId, String objectives, String targetAudience,
                                      String difficulty) {
    }

    public record CreateChapterRequest(String title, Integer sortOrder) {
    }

    public record CreateLessonRequest(Long chapterId, String title, String videoUrl,
                                      Integer durationSeconds, String description,
                                      Integer sortOrder) {
    }

    public record CreateResourceRequest(Long courseId, Long lessonId, String title, String fileUrl,
                                        String fileType, Long sizeBytes, Boolean required) {
    }

    public record CreateQuestionRequest(Long courseId, String questionType, String stem,
                                        String analysis, String knowledgeTag, Integer score,
                                        String answerKey, List<QuestionOptionRequest> options) {
    }

    public record QuestionOptionRequest(String key, String content, Boolean correct) {
    }

    public record CreateExamRequest(Long courseId, String title, String description, String examType,
                                    Integer durationMinutes, Integer totalScore, Integer passScore,
                                    Integer maxAttempts, String startAt, String endAt,
                                    List<ExamQuestionRequest> questions) {
    }

    public record ExamQuestionRequest(Long questionId, Integer score, Integer sortOrder) {
    }

    public record CreateAnnouncementRequest(Long courseId, String title, String content) {
    }

    public record TeacherAnnouncementDto(long id, Long courseId, String courseTitle, String title,
                                              String content, String publishedAt) {
    }

    public record TeacherAnnouncementListDto(List<TeacherAnnouncementDto> items) {
    }

    public record CreateLiveRequest(Long courseId, String title, String description,
                                    String streamUrl, String scheduledStart) {
    }

    public record UpdateCourseRequest(String title, String summary, Long categoryId,
                                      String difficulty) {
    }

    public record TeacherCourseDto(long id, String title, String description, String category,
                                   Long categoryId, String level, String status, int studentCount,
                                   String updatedAt, String coverImg) {
    }

    public record TeacherCourseListDto(List<TeacherCourseDto> items) {
    }

    public record UpdateChapterRequest(String title) {
    }

    public record UpdateLessonRequest(String title, Integer durationSeconds, String description) {
    }

    public record MoveRequest(String direction) {
    }

    public record TeacherMaterialDto(long id, String title, String fileType, long sizeBytes,
                                     String fileUrl) {
    }

    public record TeacherLessonDto(long id, String title, int durationMinutes, String description,
                                   String videoUrl,
                                   List<TeacherMaterialDto> materials) {
    }

    public record TeacherChapterDto(long id, String title, List<TeacherLessonDto> lessons) {
    }

    public record TeacherCourseDetailDto(long id, String title, String description, String category,
                                         Long categoryId, String level, String status,
                                         int studentCount, String updatedAt, String coverImg,
                                         List<TeacherChapterDto> chapters) {
    }

    public record IdDto(long id) {
    }

    // ================= 教师端查询/管理接口（真实数据） =================

    public record DashboardDto(String teacherName, int courseCount, int publishedCount,
                               int studentCount, int examCount, int liveCount,
                               int pendingDiscussionCount, int pendingGrading,
                               int activeExamCount, int upcomingLiveCount,
                               int weeklyLearningCount, List<TeacherCourseDto> recentCourses,
                               List<TeacherDiscussionDto> pendingDiscussions,
                               List<DashboardScheduleDto> schedules) {
    }

    /** 工作台待办条目：进行中的考试、待开播的直播。 */
    public record DashboardScheduleDto(String kind, long id, String title, String courseTitle,
                                       String timeText, String status) {
    }

    public record QuestionOptionDto(String key, String content, boolean correct) {
    }

    public record TeacherQuestionDto(long id, long courseId, String courseTitle, String questionType,
                                     String stem, List<QuestionOptionDto> options, String answerKey,
                                     String explanation, String knowledgeTag, int score,
                                     boolean enabled) {
    }

    public record TeacherQuestionListDto(List<TeacherQuestionDto> items) {
    }

    public record TeacherExamAttemptDto(long id, long examId, long studentId, String studentName,
                                        String status, Integer score, Integer objectiveScore,
                                        Integer subjectiveScore, boolean graded,
                                        String submittedAt, int durationMinutes) {
    }

    public record TeacherExamDto(long id, String title, long courseId, String courseTitle,
                                 String examType, int durationMinutes, int totalScore,
                                 int passScore, int maxAttempts, String status,
                                 boolean resultReleased, String startAt, String endAt,
                                 int questionCount, List<String> questionIds,
                                 List<TeacherExamAttemptDto> attempts) {
    }

    public record TeacherExamListDto(List<TeacherExamDto> items) {
    }

    public record TeacherStudentDto(long id, String name, String username, long courseId,
                                    String courseTitle, int progressPercent, String lastStudyText,
                                    int averageScore, int examCount, int completedLessons,
                                    int totalLessons) {
    }

    public record TeacherStudentListDto(List<TeacherStudentDto> items) {
    }

    public record TeacherDiscussionReplyDto(long id, String author, String content,
                                            String createdAt, boolean teacher) {
    }

    public record TeacherDiscussionDto(long id, long courseId, String courseTitle, String author,
                                       String category, String createdAt, String content,
                                       String status, List<TeacherDiscussionReplyDto> replies) {
    }

    public record TeacherDiscussionListDto(List<TeacherDiscussionDto> items) {
    }
}
