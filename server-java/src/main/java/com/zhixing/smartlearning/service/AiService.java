package com.zhixing.smartlearning.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.zhixing.smartlearning.config.AppConfig;
import com.zhixing.smartlearning.dao.AiKnowledgeDao;
import com.zhixing.smartlearning.dao.CourseDao;
import com.zhixing.smartlearning.dao.PortalDao;
import com.zhixing.smartlearning.dao.VideoDao;
import com.zhixing.smartlearning.db.Tx;
import com.zhixing.smartlearning.dto.business.CourseDtos;
import com.zhixing.smartlearning.dto.business.ExamDtos;
import com.zhixing.smartlearning.dto.business.PortalDtos;
import com.zhixing.smartlearning.exception.ApiException;
import com.zhixing.smartlearning.util.Json;
import com.zhixing.smartlearning.util.TimeUtil;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 大模型 AI 助教：由服务器调用 OpenAI 兼容接口（DeepSeek），Android 客户端不持有 API Key。
 *
 * <p>上下文来自数据库中真实的课程、章节、课时与资料；不包含未公开的考试答案。
 * 未配置或调用失败时如实返回错误，绝不用固定字符串伪造回答。</p>
 */
public final class AiService {

    private static final Logger LOG = Logger.getLogger(AiService.class.getName());

    private AiService() {
    }

    public static PortalDtos.AiChatResponse chat(long userId, String role,
                                                 PortalDtos.AiChatRequest request) {
        if (request == null || request.message() == null || request.message().isBlank()) {
            throw ApiException.validation("请输入要咨询的问题");
        }
        if (request.message().length() > 2000) {
            throw ApiException.validation("问题不能超过 2000 字");
        }
        AppConfig config = AppConfig.get();
        if (!config.aiConfigured()) {
            throw ApiException.aiNotConfigured();
        }

        long conversationId;
        List<Map<String, String>> history = new ArrayList<>();
        String systemPrompt;

        if (request.conversationId() != null) {
            conversationId = request.conversationId();
            PortalDao.ConversationRow conversation = Tx.query(connection ->
                    PortalDao.findConversation(connection, conversationId, userId));
            if (conversation == null) {
                throw ApiException.notFound();
            }
            for (PortalDao.MessageRow row : Tx.query(connection ->
                    PortalDao.listMessages(connection, conversationId, 10))) {
                history.add(Map.of("role", row.role(), "content", row.content()));
            }
            systemPrompt = buildSystemPrompt(conversation.courseId(), conversation.lessonId(),
                    userId, role);
        } else {
            systemPrompt = buildSystemPrompt(request.courseId(), request.lessonId(), userId, role);
            final String title = request.message().length() > 30
                    ? request.message().substring(0, 30) : request.message();
            conversationId = Tx.inTransaction(connection -> PortalDao.createConversation(connection,
                    userId, request.courseId(), request.lessonId(), title));
        }

        Tx.inTransaction(connection -> {
            PortalDao.appendMessage(connection, conversationId, "user", request.message().trim());
            return null;
        });

        List<Map<String, String>> messages = new ArrayList<>();
        messages.add(Map.of("role", "system", "content", systemPrompt));
        messages.addAll(history);
        messages.add(Map.of("role", "user", "content", request.message().trim()));

        // 调用大模型，获取回答。
        String answer = callModel(config, messages);
        final long finalConversationId = conversationId;
        Tx.inTransaction(connection -> {
            PortalDao.appendMessage(connection, finalConversationId, "assistant", answer);
            return null;
        });
        // 保存 AI 回答并返回。
        return new PortalDtos.AiChatResponse(conversationId, answer, true);
    }

    public static PortalDtos.AiConversationDto conversation(long userId, long conversationId) {
        return Tx.query(connection -> {
            PortalDao.ConversationRow conversation = PortalDao.findConversation(connection,
                    conversationId, userId);
            if (conversation == null) {
                throw ApiException.notFound();
            }
            List<PortalDtos.AiMessageDto> messages = new ArrayList<>();
            for (PortalDao.MessageRow row : PortalDao.listMessages(connection, conversationId, 100)) {
                messages.add(new PortalDtos.AiMessageDto(row.role(), row.content(),
                        TimeUtil.toRelativeText(row.createdAt())));
            }
            return new PortalDtos.AiConversationDto(conversation.id(), conversation.courseId(),
                    conversation.lessonId(), conversation.title(), messages);
        });
    }

    // ------------------------------------------------------------------
    // 章节总结 / 视频知识点（缓存优先，命中缓存不调大模型）
    // ------------------------------------------------------------------

    /** 章节整体 AI 总结：缓存优先，未命中才调用大模型并写回缓存。 */
    public static PortalDtos.AiChapterSummaryResponse chapterSummary(long userId, long chapterId) {
        CourseDao.ChapterRow chapter = Tx.query(connection ->
                CourseDao.findChapter(connection, chapterId));
        if (chapter == null) {
            throw ApiException.notFound();
        }
        // 学生只能访问自己已选课程的章节总结
        Tx.query(connection -> {
            CourseService.requireEnrolled(connection, chapter.courseId(), userId);
            return null;
        });
        AppConfig config = AppConfig.get();
        if (!config.aiConfigured()) {
            throw ApiException.aiNotConfigured();
        }
        String cacheKey = "chapter_summary:" + chapterId;
        String cached = Tx.query(connection -> AiKnowledgeDao.findCache(connection, cacheKey));
        if (cached != null) {
            return new PortalDtos.AiChapterSummaryResponse(chapterId, cached, true);
        }

        String content = callModel(config, buildChapterSummaryPrompt(chapter, userId));
        Tx.inTransaction(connection -> {
            AiKnowledgeDao.putCache(connection, cacheKey,
                    AiKnowledgeDao.KIND_CHAPTER_SUMMARY, content);
            return null;
        });
        return new PortalDtos.AiChapterSummaryResponse(chapterId, content, false);
    }

    /** 视频时间段 AI 知识点：按播放位置匹配字幕分片，分片缓存优先。 */
    public static PortalDtos.AiVideoKnowledgeResponse videoKnowledge(long userId, long videoId,
                                                                     int positionSeconds) {
        com.zhixing.smartlearning.dao.VideoDao.VideoRow video = Tx.query(connection ->
                com.zhixing.smartlearning.dao.VideoDao.findById(connection, videoId));
        if (video == null || !"ok".equals(video.status())) {
            throw ApiException.notFound();
        }
        Tx.query(connection -> {
            CourseService.requireEnrolled(connection, video.courseId(), userId);
            return null;
        });
        AppConfig config = AppConfig.get();
        if (!config.aiConfigured()) {
            throw ApiException.aiNotConfigured();
        }

        AiKnowledgeDao.Segment segment = Tx.query(connection ->
                AiKnowledgeDao.findSegmentByPosition(connection, videoId, positionSeconds));
        if (segment == null) {
            // 分片缺失（可能上传时未生成）：补生成一次
            Tx.inTransaction(connection -> {
                AiKnowledgeDao.generateSegments(connection, videoId,
                        video.durationSeconds() == null ? 0 : video.durationSeconds(), 60, 20);
                return null;
            });
            segment = Tx.query(connection ->
                    AiKnowledgeDao.findSegmentByPosition(connection, videoId, positionSeconds));
        }
        if (segment == null) {
            throw ApiException.notFound();
        }
        String cacheKey = "video_knowledge:" + videoId + ":" + segment.segmentIndex();
        String cached = Tx.query(connection -> AiKnowledgeDao.findCache(connection, cacheKey));
        if (cached != null) {
            return new PortalDtos.AiVideoKnowledgeResponse(videoId, positionSeconds,
                    segment.startSecond(), segment.endSecond(), cached, true);
        }

        String content = callModel(config, buildVideoKnowledgePrompt(video, segment,
                positionSeconds));
        Tx.inTransaction(connection -> {
            AiKnowledgeDao.putCache(connection, cacheKey,
                    AiKnowledgeDao.KIND_VIDEO_KNOWLEDGE, content);
            return null;
        });
        return new PortalDtos.AiVideoKnowledgeResponse(videoId, positionSeconds,
                segment.startSecond(), segment.endSecond(), content, false);
    }

    /**
     * 错题 AI 分析：针对学生做错的题目生成「错误原因 + 知识点讲解 + 学习建议」。
     * 仅允许分析自己错题本里的题目；结果按 学生+题目 缓存，避免重复调用大模型。
     */
    public static PortalDtos.AiWrongAnalysisResponse wrongQuestionAnalysis(long userId,
                                                                           long questionId) {
        ExamDtos.WrongQuestionDto target = null;
        for (ExamDtos.WrongQuestionDto item : ExamService.listWrongQuestions(userId)) {
            if (item.questionId() == questionId) {
                target = item;
                break;
            }
        }
        if (target == null) {
            throw ApiException.notFound();
        }
        AppConfig config = AppConfig.get();
        if (!config.aiConfigured()) {
            throw ApiException.aiNotConfigured();
        }
        String cacheKey = "wrong_analysis:" + userId + ":" + questionId;
        String cached = Tx.query(connection -> AiKnowledgeDao.findCache(connection, cacheKey));
        if (cached != null) {
            return new PortalDtos.AiWrongAnalysisResponse(questionId, cached, true);
        }

        StringBuilder prompt = new StringBuilder(
                "你是「知行课堂」课程助教，请针对学生做错的这道题进行讲解。\n"
                        + "要求：1) 分析可能的错误原因；2) 讲解相关知识点；"
                        + "3) 给出简短学习建议；使用简洁中文，不超过 250 字。\n\n")
                .append("课程：").append(target.courseTitle()).append('\n')
                .append("知识点：").append(target.knowledgeTag()).append('\n')
                .append("题目：").append(target.stem()).append('\n')
                .append("学生答案：").append(target.myAnswer()).append('\n')
                .append("正确答案：").append(target.correctAnswer()).append('\n');
        if (target.analysis() != null && !target.analysis().isBlank()) {
            prompt.append("参考解析：").append(target.analysis()).append('\n');
        }
        String content = callModel(config,
                List.of(Map.of("role", "user", "content", prompt.toString())));
        Tx.inTransaction(connection -> {
            AiKnowledgeDao.putCache(connection, cacheKey, "wrong_analysis", content);
            return null;
        });
        return new PortalDtos.AiWrongAnalysisResponse(questionId, content, false);
    }

    /** 章节总结提示词：章节课时标题 + 课程目标，返回分点总结。 */
    private static List<Map<String, String>> buildChapterSummaryPrompt(CourseDao.ChapterRow chapter,
                                                                       long userId) {
        StringBuilder sb = new StringBuilder(
                "你是「知行课堂」课程助教，请为下面这一章生成学习总结，供学生课后回顾。\n")
                .append("要求：1) 用简洁中文分点说明本章重点、易错点和学习建议；")
                .append("2) 只依据给出的课时标题与课程背景，不编造；3) 不超过 300 字。\n\n")
                .append("章节：").append(chapter.title()).append('\n');
        Tx.query(connection -> {
            CourseDao.CourseRow course = CourseDao.findCourse(connection, chapter.courseId());
            if (course != null) {
                sb.append("课程：").append(course.title()).append('\n');
            }
            sb.append("包含课时：\n");
            for (CourseDtos.ChapterDto ch : CourseDao.listChapters(connection,
                    chapter.courseId(), userId)) {
                if (ch.id() != chapter.id()) {
                    continue;
                }
                for (CourseDtos.LessonBriefDto brief : ch.lessons()) {
                    sb.append("- ").append(brief.title()).append('\n');
                }
            }
            return null;
        });
        return List.of(Map.of("role", "user", "content", sb.toString()));
    }

    /** 视频时间段知识点提示词：匹配的分片时间范围 + 视频背景。 */
    private static List<Map<String, String>> buildVideoKnowledgePrompt(
            com.zhixing.smartlearning.dao.VideoDao.VideoRow video,
            AiKnowledgeDao.Segment segment, int positionSeconds) {
        StringBuilder sb = new StringBuilder(
                "你是「知行课堂」课程助教，请讲解当前视频正在播放的这一段内容。\n"
                + "要求：1) 用简洁中文给出「当前讲解知识点」「重点易错提醒」「补充提问」三部分；"
                + "2) 只依据视频主题做通用讲解，不编造画面细节；3) 不超过 200 字。\n\n"
                + "视频：\n" + "- 播放位置：" + positionSeconds + " 秒\n"
                + "- 对应时间段：" + segment.startSecond() + "s ~ " + segment.endSecond() + "s\n");
        Tx.query(connection -> {
            CourseDao.LessonRow lesson = CourseDao.findLesson(connection, video.lessonId());
            if (lesson != null) {
                sb.append("- 所属课时：").append(lesson.title()).append('\n');
                if (lesson.description() != null && !lesson.description().isBlank()) {
                    sb.append("- 课时简介：").append(lesson.description()).append('\n');
                }
            }
            return null;
        });
        return List.of(Map.of("role", "user", "content", sb.toString()));
    }

    // ------------------------------------------------------------------
    // 上下文与调用
   // ------------------------------------------------------------------
// 方法：生成发给大模型的「系统提示词」（system prompt）——即告诉大模型它是什么身份、要遵守什么规则、
// 以及当前这门课有哪些资料，保证回答"与当前课程相关"。
// 参数说明：
//   courseId ：课程 ID，可能为 null（表示没指定课程）
//   lessonId ：课时 ID，可能为 null（表示没指定具体课时）
//   userId   ：当前提问的用户 ID，用来校验该学生是否选了这门课
//   role     ：当前用户角色（"student" / "teacher"），老师不需要校验选课
private static String buildSystemPrompt(Long courseId, Long lessonId, long userId, String role) {
    // 创建一个可变的字符串拼装器，先把固定的"角色设定 + 回答规则"放进去
    StringBuilder prompt = new StringBuilder(
            "你是「知行课堂」的课程助教，面向学生解答课程相关问题。要求：\n"
                    + "1. 只依据下面提供的课程资料与通用学科知识回答，不编造课程内容；\n"   // 规则1：防止模型胡编
                    + "2. 若资料不足，明确说明并给出学习建议；\n"                         // 规则2：资料不够要说实话
                    + "3. 不提供任何未公开考试的答案或作弊帮助；\n"                        // 规则3：防止泄题/作弊
                    + "4. 使用简洁的中文，分点说明，必要时给出示例。\n\n");               // 规则4：控制回答格式
    // 如果前端没有传课程 ID，就没办法查课程资料，只给通用学习建议
    if (courseId == null) {
        prompt.append("当前没有指定课程，请给出通用学习建议。\n");  // 追加一句说明
        return prompt.toString();                                    // 直接返回，不再查数据库
    }
    // 需要查数据库（课程、章节、课时、资料），用 Tx.query 获取一个数据库连接并执行查询
    // 大括号里的代码就是一次数据库查询操作
    Tx.query(connection -> {
        // 1) 根据课程 ID 查询课程信息（课程标题、简介、教学目标）
        CourseDao.CourseRow course = CourseDao.findCourse(connection, courseId);
        // 课程不存在：在提示词里说明，然后结束查询（return null 只是结束 lambda，不是返回方法）
        if (course == null) {
            prompt.append("课程信息不存在。\n");
            return null;
        }
        // 2) 权限校验：如果提问的不是老师，就检查这个学生是否已选修这门课
        //    没选课会抛异常，防止学生查别的课程的资料
        if (!"teacher".equals(role)) {
            CourseService.requireEnrolled(connection, courseId, userId);
        }
        // 3) 拼接课程标题和课程简介到提示词里
        prompt.append("课程：").append(course.title()).append('\n')
                .append("简介：").append(course.summary()).append('\n');
        // 4) 如果课程有教学目标，就把目标拼进去（数据库里用 "|" 分隔，这里换成中文分号）
        if (course.objectives() != null && !course.objectives().isBlank()) {
            prompt.append("教学目标：").append(course.objectives().replace("|", "；"))
                    .append('\n');
        }
        // 5) 拼接章节目录的标题行
        prompt.append("章节目录：\n");
        //    遍历这门课的所有章节
        for (CourseDtos.ChapterDto chapter : CourseDao.listChapters(connection, courseId,
                userId)) {
            // 每个章节输出成 "- 章节名：" 的形式
            prompt.append("- ").append(chapter.title()).append("：");
            // 再把这一章下面的所有课时标题用分号拼在同一行
            for (CourseDtos.LessonBriefDto lesson : chapter.lessons()) {
                prompt.append(lesson.title()).append("；");
            }
            // 一个章节拼完换行
            prompt.append('\n');
        }
        // 6) 如果指定了课时 ID，就查这个课时的信息
        if (lessonId != null) {
            CourseDao.LessonRow lesson = CourseDao.findLesson(connection, lessonId);
            // 要确认课时存在，并且确实属于当前课程（防止传别的课的课时 ID）
            if (lesson != null && lesson.courseId() == courseId) {
                // 拼接当前课时标题
                prompt.append("当前课时：").append(lesson.title()).append('\n');
                // 如果有课时简介，也拼进去
                if (lesson.description() != null) {
                    prompt.append("课时简介：").append(lesson.description()).append('\n');
                }
            }
        }
        // 7) 拼接课程资料列表
        prompt.append("课程资料：\n");
        //    遍历这门课的课程资料，只把资料标题拼进去
        for (CourseDtos.ResourceDto resource : CourseDao.listResources(connection, courseId,
                userId)) {
            prompt.append("- ").append(resource.title()).append('\n');
        }
        // 查询和拼接结束，返回 null 表示没有返回值（lambda 必须返回值，所以用 null）
        return null;
    });
    // 把拼好的完整提示词字符串返回给调用方（chat 方法里作为 system 消息发给大模型）
    return prompt.toString();
}

// 调用大模型 API 发送请求，返回回答文本
    private static String callModel(AppConfig config, List<Map<String, String>> messages) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", config.aiModel());
        body.put("messages", messages);
        body.put("temperature", 0.4);
        body.put("stream", false);

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        HttpRequest httpRequest;
        try {
            httpRequest = HttpRequest.newBuilder(URI.create(endpoint(config.aiBaseUrl())))
                    .timeout(Duration.ofSeconds(Math.max(10, config.aiTimeoutSeconds())))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + config.aiApiKey())
                    .POST(HttpRequest.BodyPublishers.ofString(Json.write(body),
                            StandardCharsets.UTF_8))
                    .build();
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "AI_BASE_URL 配置无效");
            throw ApiException.aiUpstreamFailed();
        }

        try {
            HttpResponse<String> response = client.send(httpRequest,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() == 402) {
                // 上游余额不足：识别为独立业务状态，前端展示友好提示而非通用失败
                LOG.log(Level.WARNING, "AI 接口返回 402（余额不足）");
                throw ApiException.aiInsufficientBalance();
            }
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                LOG.log(Level.WARNING, "AI 接口返回状态码 {0}，响应：{1}",
                        new Object[]{response.statusCode(), response.body()});
                throw ApiException.aiUpstreamFailed();
            }
            JsonNode root = Json.MAPPER.readTree(response.body());
            JsonNode content = root.path("choices").path(0).path("message").path("content");
            if (content.isMissingNode() || content.asText().isBlank()) {
                throw ApiException.aiUpstreamFailed();
            }
            return content.asText();
        } catch (ApiException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw ApiException.aiUpstreamFailed();
        } catch (Exception e) {
            LOG.log(Level.WARNING, "AI 接口调用失败: {0}", e.getClass().getName());
            throw ApiException.aiUpstreamFailed();
        }
    }

    private static String endpoint(String baseUrl) {
        String base = baseUrl.trim().replaceAll("/+$", "");
        if (base.endsWith("/chat/completions")) {
            return base;
        }
        if (base.endsWith("/v1")) {
            return base + "/chat/completions";
        }
        return base + "/v1/chat/completions";
    }
}
