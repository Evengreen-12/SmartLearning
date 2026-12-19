package com.zhixing.smartlearning.dto.business;

import java.util.List;

/**
 * 课程模块 DTO。字段名 camelCase，经全局 SNAKE_CASE 策略输出为 snake_case。
 */
public final class CourseDtos {

    private CourseDtos() {
    }

    public record CategoryDto(long id, String name) {
    }

    public record CategoryListDto(List<CategoryDto> items) {
    }

    public record CourseDto(long id, String title, String coverUrl, String description,
                            String teacher, String category, String status,
                            String courseType, java.math.BigDecimal price,
                            boolean buyStatus, boolean subscribeStatus) {
    }

    public record CoursePageDto(List<CourseDto> items, boolean hasMore, int page, int total) {
    }

    public record CourseDetailDto(long id, String title, String coverUrl, String description,
                                  String teacher, String category, List<String> objectives,
                                  String difficulty, String targetAudience, boolean subscribed,
                                  String courseType, java.math.BigDecimal price,
                                  boolean buyStatus) {
    }

    public record LessonBriefDto(long id, String title, int durationSeconds, boolean completed) {
    }

    public record ChapterDto(long id, String title, List<LessonBriefDto> lessons) {
    }

    public record ChapterListDto(List<ChapterDto> items) {
    }

    public record EnrollmentDto(String status) {
    }

    public record ResourceDto(long id, String title, String fileUrl, String fileType,
                              boolean required, boolean completed, boolean withdrawn) {
    }

    public record ResourceListDto(List<ResourceDto> items) {
    }

    public record MyCourseDto(long id, String title, String coverUrl, String description,
                              String teacher, String category, String status,
                              double progress, String lastStudyText) {
    }

    public record MyCourseListDto(List<MyCourseDto> items) {
    }

    public record RecommendationDto(long id, String title, String coverUrl, String description,
                                    String teacher, String category, String reason) {
    }

    public record RecommendationListDto(List<RecommendationDto> items) {
    }

    /** 托管视频信息；playUrl 为相对流地址，客户端拼接 Base URL 后交给 ExoPlayer。 */
    public record VideoDto(long id, long lessonId, long courseId, String originalName,
                           long fileSize, Integer durationSeconds, String status,
                           String playUrl, String createdAt) {
    }

    public record VideoImportRequest(String sourceUrl, Integer durationSeconds) {
    }

    public record VideoListDto(List<VideoDto> items) {
    }

    public record MaterialDto(long id, String name, String url, String fileType,
                              boolean required, boolean completed) {
    }

    public record LessonDetailDto(long id, long courseId, String courseTitle, String chapterTitle,
                                  String title, String videoUrl, int durationSeconds,
                                  String description, List<MaterialDto> materials,
                                  int positionSeconds, int watchedSeconds, boolean completed,
                                  Long prevLessonId, Long nextLessonId,
                                  Long videoId, long chapterId) {
    }

    public record ProgressDto(int positionSeconds, int watchedSeconds, int durationSeconds,
                              boolean completed) {
    }

    public record SegmentDto(int startSecond, int endSecond) {
    }

    public record ProgressReportRequest(Integer positionSeconds, Integer watchedSeconds,
                                        Integer durationSeconds, List<SegmentDto> segments) {
    }

    public record MessageDto(String message) {
    }
}
