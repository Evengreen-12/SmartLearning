package com.zhixing.smartlearning.dto.business;

import java.util.List;
import java.util.Map;

/**
 * 考试 / 成绩 / 错题模块 DTO。获取试题时绝不返回正确答案与解析。
 */
public final class ExamDtos {

    private ExamDtos() {
    }

    /**
     * 考试列表项。status 取值：
     * in_progress（有进行中的答卷，应显示「继续考试」）/
     * completed（正式考试已提交且成绩待发布或已发布）/
     * available（可进入；练习卷交卷后仍为 available，支持不限次重考）。
     */
    public record ExamDto(long id, String title, String courseTitle, int durationMinutes,
                          int questionCount, String status, Integer score, String examType,
                          int attemptsUsed, int maxAttempts) {
    }

    public record ExamListDto(List<ExamDto> items) {
    }

    public record ExamDetailDto(long id, String title, String courseTitle, String description,
                                int durationMinutes, int questionCount, int totalScore,
                                int passScore, int maxAttempts, int attemptsUsed, String examType,
                                String status, boolean resultReleased, String startAt, String endAt) {
    }

    public record OptionDto(String key, String content) {
    }

    public record QuestionDto(long id, String questionType, String stem, int score,
                              List<OptionDto> options) {
    }

    public record AttemptStartDto(long attemptId, long examId, String examTitle,
                                  int durationMinutes, String startedAt, String deadlineAt,
                                  String serverTime, List<QuestionDto> questions,
                                  Map<String, String> savedAnswers) {
    }

    public record SavedAnswerDto(long questionId, String answer) {
    }

    public record SaveAnswersRequest(List<SavedAnswerDto> answers) {
    }

    public record SaveAnswersResponse(int saved, String savedAt) {
    }

    /** 风控事件（切后台 / 多窗口 / 分屏等），仅记录，不做强拦截。 */
    public record RiskEventDto(String eventType, String occurredAt, String detail) {
    }

    public record RiskEventsRequest(List<RiskEventDto> events) {
    }

    public record RiskEventsResponse(int saved) {
    }

    public record SubmitResultDto(long attemptId, String status, int objectiveScore,
                                  Integer totalScore, boolean graded, String submittedAt) {
    }

    public record ResultQuestionDto(long questionId, String questionType, String stem, int score,
                                    String myAnswer, String correctAnswer, Boolean correct,
                                    String analysis, Integer myScore, boolean graded) {
    }

    public record AttemptResultDto(long attemptId, String examTitle, String courseTitle,
                                   int totalScore, int passScore, Integer score,
                                   int objectiveScore, Integer subjectiveScore, boolean graded,
                                   String submittedAt, boolean resultReleased,
                                   List<ResultQuestionDto> questions,
                                   List<RiskEventDto> riskEvents) {
    }

    public record ScoreRecordDto(long attemptId, String examTitle, String courseTitle,
                                 Integer score, int totalScore, String submittedAt,
                                 int durationMinutes) {
    }

    public record ScoreListDto(List<ScoreRecordDto> items) {
    }

    public record WrongQuestionDto(long questionId, String courseTitle, String knowledgeTag,
                                   String stem, String myAnswer, String correctAnswer,
                                   String analysis) {
    }

    public record WrongQuestionListDto(List<WrongQuestionDto> items) {
    }

    public record GradeItemRequest(Long answerId, Long questionId, Integer score) {
    }

    public record GradeRequest(List<GradeItemRequest> answers, Boolean releaseResult) {
    }
}
