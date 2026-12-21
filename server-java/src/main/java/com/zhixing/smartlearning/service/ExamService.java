package com.zhixing.smartlearning.service;

import com.zhixing.smartlearning.dao.CourseDao;
import com.zhixing.smartlearning.dao.ExamDao;
import com.zhixing.smartlearning.dao.UserBehaviorDao;
import com.zhixing.smartlearning.db.Tx;
import com.zhixing.smartlearning.dto.business.ExamDtos;
import com.zhixing.smartlearning.exception.ApiException;
import com.zhixing.smartlearning.util.TimeUtil;

import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * 在线考试、章节练习、自动评分、成绩与错题业务。
 *
 * <p>正式考试以服务器时间与服务器截止时间为准；获取试题时不返回正确答案与解析。</p>
 */
public final class ExamService {

    private ExamService() {
    }

    private static final Set<String> OBJECTIVE_TYPES =
            Set.of("single", "multiple", "judge", "blank");

    // ------------------------------------------------------------------
    // 列表与详情
    // ------------------------------------------------------------------
    public static List<ExamDtos.ExamDto> listExams(long studentId, Long courseId) {
        return Tx.query(connection -> {
            List<ExamDtos.ExamDto> result = new ArrayList<>();
            for (ExamDao.ExamListRow row : ExamDao.listExamsForStudent(connection, studentId,
                    courseId)) {
                ExamDao.ExamRow exam = row.exam();
                boolean formal = "formal".equals(exam.examType());
                String status;
                if (row.inProgress()) {
                    status = "in_progress";
                } else if (formal && row.lastScore() != null) {
                    status = "completed";
                } else {
                    status = "available";
                }
                result.add(new ExamDtos.ExamDto(exam.id(), exam.title(), exam.courseTitle(),
                        exam.durationMinutes(), exam.questionCount(), status, row.lastScore(),
                        exam.examType(), row.attemptsUsed(), exam.maxAttempts()));
            }
            return result;
        });
    }

    public static ExamDtos.ExamDetailDto getExamDetail(long examId, long studentId) {
        return Tx.query(connection -> {
            ExamDao.ExamRow exam = requireExam(connection, examId, studentId);
            int attemptsUsed = ExamDao.countAttempts(connection, examId, studentId);
            return new ExamDtos.ExamDetailDto(exam.id(), exam.title(), exam.courseTitle(),
                    exam.description(), exam.durationMinutes(), exam.questionCount(),
                    exam.totalScore(), exam.passScore(), exam.maxAttempts(), attemptsUsed,
                    exam.examType(), exam.status(), exam.resultReleased(),
                    TimeUtil.toIso(exam.startAt()), TimeUtil.toIso(exam.endAt()));
        });
    }

    // ------------------------------------------------------------------
    // 答卷创建 / 恢复
    // ------------------------------------------------------------------
    public static ExamDtos.AttemptStartDto startAttempt(long examId, long studentId) {
        return Tx.inTransaction(connection -> {
            ExamDao.ExamRow exam = requireExam(connection, examId, studentId);
            LocalDateTime now = TimeUtil.utcNow();

            ExamDao.AttemptRow active = ExamDao.findActiveAttempt(connection, examId, studentId);
            if (active != null) {
                if (active.deadlineAt().isAfter(now)) {
                    return toAttemptDto(connection, exam, active);
                }
                finalizeExpired(connection, exam, active);
                throw ApiException.attemptClosed();
            }

            int attemptsUsed = ExamDao.countAttempts(connection, examId, studentId);
            if (exam.maxAttempts() > 0 && attemptsUsed >= exam.maxAttempts()) {
                throw ApiException.attemptLimit();
            }
            if (exam.startAt() != null && now.isBefore(exam.startAt())) {
                throw ApiException.examNotAvailable();
            }
            if (exam.endAt() != null && now.isAfter(exam.endAt())) {
                throw ApiException.examNotAvailable();
            }

            LocalDateTime deadline = now.plusMinutes(Math.max(1, exam.durationMinutes()));
            if (exam.endAt() != null && exam.endAt().isBefore(deadline)) {
                deadline = exam.endAt();
            }
            long attemptId = ExamDao.createAttempt(connection, examId, studentId,
                    attemptsUsed + 1, deadline);
            ExamDao.AttemptRow attempt = ExamDao.findAttempt(connection, attemptId);
            return toAttemptDto(connection, exam, attempt);
        });
    }

    public static ExamDtos.AttemptStartDto resumeAttempt(long attemptId, long studentId) {
        return Tx.inTransaction(connection -> {
            ExamDao.AttemptRow attempt = requireOwnedAttempt(connection, attemptId, studentId);
            ExamDao.ExamRow exam = ExamDao.findExam(connection, attempt.examId());
            if (exam == null) {
                throw ApiException.examNotFound();
            }
            if (!"in_progress".equals(attempt.status())) {
                throw ApiException.attemptClosed();
            }
            if (!attempt.deadlineAt().isAfter(TimeUtil.utcNow())) {
                finalizeExpired(connection, exam, attempt);
                throw ApiException.attemptClosed();
            }
            return toAttemptDto(connection, exam, attempt);
        });
    }

    // ------------------------------------------------------------------
    // 保存答案
    // ------------------------------------------------------------------
    public static ExamDtos.SaveAnswersResponse saveAnswers(long attemptId, long studentId,
                                                           ExamDtos.SaveAnswersRequest request) {
        if (request == null || request.answers() == null) {
            throw ApiException.validation("缺少答案内容");
        }
        return Tx.inTransaction(connection -> {
            ExamDao.AttemptRow attempt = requireOwnedAttempt(connection, attemptId, studentId);
            if (!"in_progress".equals(attempt.status())) {
                throw ApiException.attemptClosed();
            }
            if (!attempt.deadlineAt().isAfter(TimeUtil.utcNow())) {
                ExamDao.ExamRow exam = ExamDao.findExam(connection, attempt.examId());
                finalizeExpired(connection, exam, attempt);
                throw ApiException.attemptClosed();
            }
            Map<Long, ExamDao.QuestionRow> questions = new HashMap<>();
            for (ExamDao.QuestionRow question : ExamDao.loadQuestions(connection, attempt.examId())) {
                questions.put(question.id(), question);
            }
            int saved = 0;
            for (ExamDtos.SavedAnswerDto answer : request.answers()) {
                if (answer == null) {
                    continue;
                }
                ExamDao.QuestionRow question = questions.get(answer.questionId());
                if (question == null) {
                    throw ApiException.invalidAnswer();
                }
                String normalized = normalizeAnswer(question, answer.answer());
                ExamDao.saveAnswer(connection, attemptId, question.id(), normalized);
                saved++;
            }
            return new ExamDtos.SaveAnswersResponse(saved, TimeUtil.toIso(TimeUtil.utcNow()));
        });
    }

    // ------------------------------------------------------------------
    // 交卷与评分
    // ------------------------------------------------------------------
    public static ExamDtos.SubmitResultDto submitAttempt(long attemptId, long studentId) {
        return Tx.inTransaction(connection -> {
            ExamDao.AttemptRow attempt = requireOwnedAttempt(connection, attemptId, studentId);
            if (!"in_progress".equals(attempt.status())) {
                throw ApiException.duplicateSubmit();
            }
            ExamDao.ExamRow exam = ExamDao.findExam(connection, attempt.examId());
            boolean expired = !attempt.deadlineAt().isAfter(TimeUtil.utcNow());
            int[] score = gradeObjective(connection, attempt);
            boolean graded = score[1] == 0;
            Integer total = graded ? score[0] : null;
            ExamDao.markAttemptSubmitted(connection, attemptId, expired, score[0], total, graded);
            ExamDao.AttemptRow updated = ExamDao.findAttempt(connection, attemptId);
            // 推荐埋点：考试提交（权重最高的学习行为之一）
            RecommendationService.recordBehavior(studentId, exam.courseId(),
                    UserBehaviorDao.TYPE_EXAM_SUBMIT);
            return new ExamDtos.SubmitResultDto(attemptId, updated.status(), score[0], total, graded,
                    TimeUtil.toIso(updated.submittedAt()));
        });
    }

    /** 超时自动结算：保存已记录答案，客观题照常评分，主观题等待教师批阅。 */
    private static void finalizeExpired(Connection connection, ExamDao.ExamRow exam,
                                        ExamDao.AttemptRow attempt) throws java.sql.SQLException {
        ExamDao.markAttemptExpiredIfNeeded(connection, attempt);
        int[] score = gradeObjective(connection, attempt);
        boolean graded = score[1] == 0;
        ExamDao.updateAttemptScores(connection, attempt.id(), score[0], graded ? 0 : null,
                graded ? score[0] : null, graded);
    }

    /** @return [客观题得分, 待批阅主观题数量] */
    private static int[] gradeObjective(Connection connection, ExamDao.AttemptRow attempt)
            throws java.sql.SQLException {
        List<ExamDao.QuestionRow> questions = ExamDao.loadQuestions(connection, attempt.examId());
        Map<Long, String> answers = ExamDao.loadSavedAnswers(connection, attempt.id());
        int objectiveScore = 0;
        int pending = 0;
        for (ExamDao.QuestionRow question : questions) {
            String answer = answers.get(question.id());
            if ("short".equals(question.type())) {
                if (answer == null || answer.isBlank()) {
                    continue;
                }
                ExamDao.AnswerRow row = findAnswer(connection, attempt.id(), question.id());
                if (row == null || !row.graded()) {
                    pending++;
                }
                continue;
            }
            boolean correct = answer != null && isCorrect(question, answer);
            ExamDao.AnswerRow row = findAnswer(connection, attempt.id(), question.id());
            int awarded = correct ? question.score() : 0;
            if (row != null) {
                ExamDao.updateAnswerGrade(connection, row.id(), correct, awarded);
            } else if (answer != null) {
                ExamDao.saveAnswer(connection, attempt.id(), question.id(), answer);
                ExamDao.AnswerRow created = findAnswer(connection, attempt.id(), question.id());
                if (created != null) {
                    ExamDao.updateAnswerGrade(connection, created.id(), correct, awarded);
                }
            }
            objectiveScore += awarded;
        }
        return new int[]{objectiveScore, pending};
    }

    private static ExamDao.AnswerRow findAnswer(Connection connection, long attemptId,
                                                long questionId) throws java.sql.SQLException {
        for (ExamDao.AnswerRow row : ExamDao.loadAnswers(connection, attemptId)) {
            if (row.questionId() == questionId) {
                return row;
            }
        }
        return null;
    }

    private static boolean isCorrect(ExamDao.QuestionRow question, String answer) {
        String normalized = answer == null ? "" : answer.trim();
        List<ExamDao.OptionRow> options = question.options();
        switch (question.type()) {
            case "single":
            case "judge": {
                String correctKey = null;
                for (ExamDao.OptionRow option : options) {
                    if (option.correct() && !"ANSWER".equals(option.key())
                            && !"REFERENCE".equals(option.key())) {
                        correctKey = option.key();
                    }
                }
                return correctKey != null && correctKey.equalsIgnoreCase(normalized);
            }
            case "multiple": {
                Set<String> correct = new TreeSet<>();
                for (ExamDao.OptionRow option : options) {
                    if (option.correct() && !"ANSWER".equals(option.key())
                            && !"REFERENCE".equals(option.key())) {
                        correct.add(option.key().toUpperCase(Locale.ROOT));
                    }
                }
                Set<String> mine = new TreeSet<>();
                for (String part : normalized.split(",")) {
                    if (!part.isBlank()) {
                        mine.add(part.trim().toUpperCase(Locale.ROOT));
                    }
                }
                return !mine.isEmpty() && mine.equals(correct);
            }
            case "blank": {
                for (ExamDao.OptionRow option : options) {
                    if ("ANSWER".equals(option.key())) {
                        return option.content().trim().equalsIgnoreCase(normalized);
                    }
                }
                return false;
            }
            default:
                return false;
        }
    }

    private static String normalizeAnswer(ExamDao.QuestionRow question, String raw) {
        String answer = raw == null ? "" : raw.trim();
        if (!OBJECTIVE_TYPES.contains(question.type())) {
            if (answer.length() > 2000) {
                throw ApiException.invalidAnswer();
            }
            return answer;
        }
        Set<String> validKeys = new LinkedHashSet<>();
        for (ExamDao.OptionRow option : question.options()) {
            if (!"ANSWER".equals(option.key()) && !"REFERENCE".equals(option.key())) {
                validKeys.add(option.key().toUpperCase(Locale.ROOT));
            }
        }
        if ("blank".equals(question.type())) {
            if (answer.length() > 200) {
                throw ApiException.invalidAnswer();
            }
            return answer;
        }
        if ("multiple".equals(question.type())) {
            Set<String> keys = new TreeSet<>();
            for (String part : answer.split(",")) {
                String key = part.trim().toUpperCase(Locale.ROOT);
                if (key.isEmpty()) {
                    continue;
                }
                if (!validKeys.contains(key)) {
                    throw ApiException.invalidAnswer();
                }
                keys.add(key);
            }
            return String.join(",", keys);
        }
        if (answer.isEmpty()) {
            return "";
        }
        String key = answer.toUpperCase(Locale.ROOT);
        if ("true".equalsIgnoreCase(answer) || "正确".equals(answer)) {
            key = judgeKey(question, true);
        } else if ("false".equalsIgnoreCase(answer) || "错误".equals(answer)) {
            key = judgeKey(question, false);
        }
        if (!validKeys.contains(key)) {
            throw ApiException.invalidAnswer();
        }
        return key;
    }

    /**
     * 判断题「正确答案」键映射：statementTrue 表示命题成立（正确）。
     * 必须按选项文本匹配（正确/错误、对/错、true/false），
     * 不能按 option.correct 反查——判分时正确答案本身就带着 correct=true，
     * 用 correct 反查会把「错误」映射到错误选项，导致判断题永远判错。
     */
    private static String judgeKey(ExamDao.QuestionRow question, boolean statementTrue) {
        String wanted = statementTrue ? "正确" : "错误";
        String[] trueTexts = {"正确", "对", "true", "T", "√"};
        String[] falseTexts = {"错误", "错", "false", "F", "×"};
        String[] candidates = statementTrue ? trueTexts : falseTexts;
        for (ExamDao.OptionRow option : question.options()) {
            String content = option.content() == null ? "" : option.content().trim();
            for (String candidate : candidates) {
                if (content.equalsIgnoreCase(candidate)) {
                    return option.key().toUpperCase(Locale.ROOT);
                }
            }
        }
        // 兜底：按选项顺序取第一条（判断题只有两个选项）
        for (ExamDao.OptionRow option : question.options()) {
            String key = option.key().toUpperCase(Locale.ROOT);
            if (!"ANSWER".equals(key) && !"REFERENCE".equals(key)) {
                return key;
            }
        }
        return statementTrue ? "A" : "B";
    }

    // ------------------------------------------------------------------
    // 结果 / 成绩 / 错题
    // ------------------------------------------------------------------
    public static ExamDtos.AttemptResultDto getResult(long attemptId, long studentId) {
        return Tx.query(connection -> {
            ExamDao.AttemptRow attempt = requireOwnedAttempt(connection, attemptId, studentId);
            ExamDao.ExamRow exam = ExamDao.findExam(connection, attempt.examId());
            boolean released = "practice".equals(exam.examType()) || exam.resultReleased();
            if ("formal".equals(exam.examType()) && !exam.resultReleased()) {
                throw ApiException.resultNotReleased();
            }
            Map<Long, ExamDao.AnswerRow> answers = new LinkedHashMap<>();
            for (ExamDao.AnswerRow row : ExamDao.loadAnswers(connection, attemptId)) {
                answers.put(row.questionId(), row);
            }
            List<ExamDtos.ResultQuestionDto> questions = new ArrayList<>();
            for (ExamDao.QuestionRow question : ExamDao.loadQuestions(connection, exam.id())) {
                ExamDao.AnswerRow row = answers.get(question.id());
                String correctAnswer = released ? ExamDao.correctAnswerText(connection,
                        question.id()) : null;
                questions.add(new ExamDtos.ResultQuestionDto(question.id(), question.type(),
                        question.stem(), question.score(), row == null ? null : row.answerText(),
                        correctAnswer, row == null ? null : row.correct(),
                        released ? question.analysis() : null,
                        row == null ? null : row.score(),
                        row != null && row.graded()));
            }
            Integer total = attempt.totalScore();
            return new ExamDtos.AttemptResultDto(attemptId, exam.title(), exam.courseTitle(),
                    exam.totalScore(), exam.passScore(),
                    total == null ? attempt.objectiveScore() : total,
                    attempt.objectiveScore(), attempt.subjectiveScore(), attempt.graded(),
                    TimeUtil.toIso(attempt.submittedAt()), released, questions, null);
        });
    }

    // ------------------------------------------------------------------
    // 风控记录：切后台 / 多窗口 / 分屏，仅留存供教师查看，不做强拦截
    // ------------------------------------------------------------------

    public static ExamDtos.RiskEventsResponse recordRiskEvents(long attemptId, long studentId,
                                                               ExamDtos.RiskEventsRequest request) {
        if (request == null || request.events() == null || request.events().isEmpty()) {
            return new ExamDtos.RiskEventsResponse(0);
        }
        return Tx.inTransaction(connection -> {
            ExamDao.AttemptRow attempt = requireOwnedAttempt(connection, attemptId, studentId);
            int saved = 0;
            for (ExamDtos.RiskEventDto event : request.events()) {
                if (event == null || event.eventType() == null || event.eventType().isBlank()) {
                    continue;
                }
                LocalDateTime occurredAt;
                try {
                    occurredAt = event.occurredAt() == null || event.occurredAt().isBlank()
                            ? TimeUtil.utcNow()
                            : LocalDateTime.parse(event.occurredAt());
                } catch (RuntimeException parseError) {
                    occurredAt = TimeUtil.utcNow();
                }
                String detail = event.detail();
                ExamDao.insertRiskEvent(connection, attemptId, attempt.examId(), studentId,
                        event.eventType().trim(), occurredAt,
                        detail == null ? null : detail.trim());
                saved++;
            }
            return new ExamDtos.RiskEventsResponse(saved);
        });
    }

    /**
     * 服务端到点自动强制提交：扫描超过截止时间仍未提交的答卷并按已保存答案判分。
     * 由 AppBootstrap 的定时任务周期性调用；学生端任何接口触达时也会兜底检查。
     */
    public static void finalizeExpiredAttempts() {
        try {
            List<Long> ids = Tx.query(ExamDao::findExpiredActiveAttemptIds);
            for (Long attemptId : ids) {
                try {
                    Tx.inTransaction(connection -> {
                        ExamDao.AttemptRow attempt = ExamDao.findAttempt(connection, attemptId);
                        if (attempt == null || !"in_progress".equals(attempt.status())) {
                            return null;
                        }
                        ExamDao.ExamRow exam = ExamDao.findExam(connection, attempt.examId());
                        if (exam == null) {
                            return null;
                        }
                        finalizeExpired(connection, exam, attempt);
                        return null;
                    });
                } catch (RuntimeException perAttemptError) {
                    // 单份答卷失败不影响其余答卷的自动提交
                }
            }
        } catch (RuntimeException scanError) {
            // 定时任务失败仅记录，等待下一轮扫描
        }
    }

    public static List<ExamDtos.ScoreRecordDto> listScores(long studentId) {
        return Tx.query(connection -> {
            List<ExamDtos.ScoreRecordDto> result = new ArrayList<>();
            for (ExamDao.ScoreRow row : ExamDao.listScoreRecords(connection, studentId)) {
                result.add(new ExamDtos.ScoreRecordDto(row.attemptId(), row.examTitle(),
                        row.courseTitle(), row.score(), row.totalScore(),
                        TimeUtil.toRelativeText(row.submittedAt()), row.durationMinutes()));
            }
            return result;
        });
    }

    public static List<ExamDtos.WrongQuestionDto> listWrongQuestions(long studentId) {
        return Tx.query(connection -> {
            List<ExamDtos.WrongQuestionDto> result = new ArrayList<>();
            for (ExamDao.WrongRow row : ExamDao.listWrongQuestions(connection, studentId)) {
                result.add(new ExamDtos.WrongQuestionDto(row.questionId(), row.courseTitle(),
                        row.knowledgeTag(), row.stem(), row.myAnswer(), row.correctAnswer(),
                        row.analysis()));
            }
            return result;
        });
    }

    // ------------------------------------------------------------------
    // 工具
    // ------------------------------------------------------------------
    private static ExamDao.ExamRow requireExam(Connection connection, long examId, long studentId)
            throws java.sql.SQLException {
        ExamDao.ExamRow exam = ExamDao.findExam(connection, examId);
        if (exam == null || !"published".equals(exam.status())) {
            throw ApiException.examNotFound();
        }
        if (!CourseDao.isEnrolled(connection, exam.courseId(), studentId)) {
            throw ApiException.notEnrolled();
        }
        return exam;
    }

    private static ExamDao.AttemptRow requireOwnedAttempt(Connection connection, long attemptId,
                                                          long studentId)
            throws java.sql.SQLException {
        ExamDao.AttemptRow attempt = ExamDao.findAttempt(connection, attemptId);
        if (attempt == null) {
            throw ApiException.attemptNotFound();
        }
        if (attempt.studentId() != studentId) {
            throw ApiException.forbidden();
        }
        return attempt;
    }

    private static ExamDtos.AttemptStartDto toAttemptDto(Connection connection, ExamDao.ExamRow exam,
                                                         ExamDao.AttemptRow attempt)
            throws java.sql.SQLException {
        List<ExamDtos.QuestionDto> questions = new ArrayList<>();
        for (ExamDao.QuestionRow question : ExamDao.loadQuestions(connection, exam.id())) {
            List<ExamDtos.OptionDto> options = new ArrayList<>();
            for (ExamDao.OptionRow option : question.options()) {
                if ("ANSWER".equals(option.key()) || "REFERENCE".equals(option.key())) {
                    continue;
                }
                options.add(new ExamDtos.OptionDto(option.key(), option.content()));
            }
            questions.add(new ExamDtos.QuestionDto(question.id(), question.type(),
                    question.stem(), question.score(), options));
        }
        Map<String, String> saved = new LinkedHashMap<>();
        ExamDao.loadSavedAnswers(connection, attempt.id())
                .forEach((questionId, answer) -> saved.put(String.valueOf(questionId), answer));
        return new ExamDtos.AttemptStartDto(attempt.id(), exam.id(), exam.title(),
                exam.durationMinutes(), TimeUtil.toIso(attempt.startedAt()),
                TimeUtil.toIso(attempt.deadlineAt()), TimeUtil.toIso(TimeUtil.utcNow()),
                questions, saved);
    }

    // ------------------------------------------------------------------
    // 教师批阅
    // ------------------------------------------------------------------
    public static void gradeAttempt(Connection connection, long attemptId,
                                    List<ExamDtos.GradeItemRequest> items) throws java.sql.SQLException {
        if (items != null) {
            for (ExamDtos.GradeItemRequest item : items) {
                if (item == null || item.answerId() == null || item.score() == null) {
                    continue;
                }
                ExamDao.gradeSubjectiveAnswer(connection, item.answerId(), item.score());
            }
        }
        Map<String, Object> summary = ExamDao.attemptScoreSummary(connection, attemptId);
        int objective = (int) summary.get("objective");
        int subjective = (int) summary.get("subjective");
        int pending = (int) summary.get("pending");
        boolean graded = pending == 0;
        ExamDao.updateAttemptScores(connection, attemptId, objective, subjective,
                graded ? objective + subjective : null, graded);
    }
}
