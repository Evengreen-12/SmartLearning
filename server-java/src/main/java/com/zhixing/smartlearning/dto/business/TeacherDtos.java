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
                                        List<QuestionOptionRequest> options) {
    }

    public record QuestionOptionRequest(String key, String content, Boolean correct) {
    }

    public record CreateExamRequest(Long courseId, String title, String description, String examType,
                                    Integer durationMinutes, Integer totalScore, Integer passScore,
                                    Integer maxAttempts, List<ExamQuestionRequest> questions) {
    }

    public record ExamQuestionRequest(Long questionId, Integer score, Integer sortOrder) {
    }

    public record CreateAnnouncementRequest(Long courseId, String title, String content) {
    }

    public record CreateLiveRequest(Long courseId, String title, String description,
                                    String streamUrl, String scheduledStart) {
    }

    public record UpdateCourseRequest(String title, String summary, Long categoryId,
                                      String difficulty) {
    }

    public record TeacherCourseDto(long id, String title, String description, String category,
                                   Long categoryId, String level, String status, int studentCount,
                                   String updatedAt) {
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
                                   List<TeacherMaterialDto> materials) {
    }

    public record TeacherChapterDto(long id, String title, List<TeacherLessonDto> lessons) {
    }

    public record TeacherCourseDetailDto(long id, String title, String description, String category,
                                         Long categoryId, String level, String status,
                                         int studentCount, String updatedAt,
                                         List<TeacherChapterDto> chapters) {
    }

    public record IdDto(long id) {
    }
}
