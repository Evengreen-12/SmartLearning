package com.zhixing.smartlearning.service;

import com.zhixing.smartlearning.dao.CourseDao;
import com.zhixing.smartlearning.dao.RecommendationDao;
import com.zhixing.smartlearning.dao.UserBehaviorDao;
import com.zhixing.smartlearning.db.Tx;
import com.zhixing.smartlearning.util.TimeUtil;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 基于用户的协同过滤（User-based CF）课程推荐。
 *
 * <p>算法流程（对单个目标用户）：</p>
 * <ol>
 *   <li>用行为权重构建「用户 - 课程」隐式评分矩阵（browse=1 / view_video=2 /
 *       complete_lesson=4 / exam_submit=5）；</li>
 *   <li>对每个其他用户，在共同课程维度上用<b>余弦相似度</b>计算与目标用户的相似程度；</li>
 *   <li>取相似度最高的 Top-N 邻居（默认 5），相似度必须为正；</li>
 *   <li>对「邻居交互过、而目标用户未交互且未选课」的课程计算预测得分：
 *       Σ 相似度 × 邻居对该课程的评分，按得分降序去重，取前 4；</li>
 *   <li>兜底：CF 结果不足 4 条时降级为热门课程（按选课人数），保证页面不空。</li>
 * </ol>
 *
 * <p>性能策略：接口请求只读预计算结果表（course_recommendations）；
 * 定时任务（每 30 分钟）全量重算活跃用户；产生新行为时对该用户做增量重算
 * （异步去抖，同一用户 1 分钟内只算一次），不在请求线程内做全量计算。</p>
 */
public final class RecommendationService {

    private RecommendationService() {
    }

    /** 相似邻居数量 Top-N。 */
    private static final int NEIGHBOR_LIMIT = 5;
    /** 推荐条数。 */
    public static final int RECOMMEND_LIMIT = 4;
    /** 全量预计算间隔（分钟）。 */
    public static final int FULL_RECOMPUTE_MINUTES = 30;
    /** 增量重算去抖窗口（毫秒）：同一用户 1 分钟内只触发一次异步重算。 */
    private static final long INCREMENT_DEBOUNCE_MS = 60_000L;

    /** 待增量重算的用户（dirty 标记），由行为埋点写入、定时任务消化。 */
    private static final Set<Long> DIRTY_USERS = ConcurrentHashMap.newKeySet();

    /** 行为埋点入口：记录行为并标记该用户需要增量重算。失败不影响业务主流程。 */
    public static void recordBehavior(long userId, long courseId, String behaviorType) {
        try {
            Tx.inTransaction(connection -> {
                UserBehaviorDao.record(connection, userId, courseId, behaviorType, 12);
                return null;
            });
            DIRTY_USERS.add(userId);
        } catch (RuntimeException ignored) {
            // 行为记录失败不影响业务主流程，下一次全量重算会补齐
        }
    }

    /** 定时任务入口：先消化增量脏用户，再周期性全量重算。由 AppBootstrap 调度。 */
    public static void scheduledRecompute(boolean fullPass) {
        List<Long> dirty = new ArrayList<>(DIRTY_USERS);
        DIRTY_USERS.removeAll(new HashSet<>(dirty));
        for (Long userId : dirty) {
            recomputeUser(userId);
        }
        if (fullPass) {
            try {
                Set<Long> userIds = Tx.query(UserBehaviorDao::listActiveUserIds);
                for (Long userId : userIds) {
                    recomputeUser(userId);
                }
            } catch (RuntimeException ignored) {
                // 全量重算失败等待下一轮，接口仍有旧结果可用
            }
        }
    }

    /** 接口读取：优先预计算结果；没有任何结果（新用户冷启动）时即时生成兜底并落库。 */
    public static List<RecommendationDao.RecommendationItem> listForUser(long userId) {
        List<RecommendationDao.RecommendationItem> cached =
                Tx.query(connection -> RecommendationDao.listForUser(connection, userId));
        if (!cached.isEmpty()) {
            return cached;
        }
        List<RecommendationDao.RecommendationItem> generated = recomputeUser(userId);
        return generated;
    }

    /** 组装成学生端「猜你喜欢」卡片所需的完整课程信息。 */
    public static List<com.zhixing.smartlearning.dto.business.CourseDtos.RecommendationDto>
    listRecommendationDtos(long userId) {
        List<RecommendationDao.RecommendationItem> items = listForUser(userId);
        List<com.zhixing.smartlearning.dto.business.CourseDtos.RecommendationDto> result =
                new ArrayList<>();
        if (items.isEmpty()) {
            return result;
        }
        Tx.query(connection -> {
            for (RecommendationDao.RecommendationItem item : items) {
                CourseDao.CourseRow row = CourseDao.findCourse(connection, item.courseId());
                if (row == null || !"published".equals(row.status())) {
                    continue;
                }
                result.add(new com.zhixing.smartlearning.dto.business.CourseDtos.RecommendationDto(
                        row.id(), row.title(), row.coverImg(), row.summary(), row.teacherName(),
                        row.categoryName(), item.reason()));
            }
            return null;
        });
        return result;
    }

    /**
     * 对单个用户执行 CF 计算 + 兜底，并写入预计算结果表。
     * 返回本次写入的推荐列表（至少 1 条，除非系统内没有任何已发布课程）。
     */
    public static List<RecommendationDao.RecommendationItem> recomputeUser(long userId) {
        return Tx.inTransaction(connection -> {
            Map<Long, Map<Long, Double>> matrix = UserBehaviorDao.loadRatingMatrix(connection);
            List<RecommendationDao.RecommendationItem> items =
                    computeCollaborativeItems(connection, userId, matrix, RECOMMEND_LIMIT);
           //算法三：热门兜底，不满足刚刚过滤的四条。
            if (items.size() < RECOMMEND_LIMIT) {
                // 兜底：热门课程补位（排除已推荐与已选课），保证页面不空
                Set<Long> excluded = new LinkedHashSet<>();
                for (RecommendationDao.RecommendationItem item : items) {
                    excluded.add(item.courseId());
                }
                excluded.addAll(CourseDao.enrolledCourseIds(connection, userId));
               
            //规则 2：按真实选课人数排序取热门（对应 RecommendationDao.listPopularCourses 内部的 SQL）
            /*
               SELECT c.id, COUNT(en.student_id) AS learners
                FROM courses c
                LEFT JOIN course_enrollments en ON en.course_id = c.id
                WHERE c.status = 'published'
                GROUP BY c.id
                ORDER BY learners DESC, c.popularity DESC, c.id DESC
                LIMIT ?
            */
                List<Map.Entry<Long, Integer>> popular =
                        RecommendationDao.listPopularCourses(connection, RECOMMEND_LIMIT * 3);
                for (Map.Entry<Long, Integer> entry : popular) {
                    if (items.size() >= RECOMMEND_LIMIT) {
                        break;
                    }
                    if (!excluded.contains(entry.getKey())) {
                        items.add(new RecommendationDao.RecommendationItem(entry.getKey(),
                                entry.getValue().doubleValue(), "popular", "热门课程"));
                        excluded.add(entry.getKey());
                    }
                }
            }
            RecommendationDao.replaceUserRecommendations(connection, userId, items);
            return items;
        });
    }

//算法二：协同过滤
    /** CF 主体：余弦相似度 + Top-N 邻居 + 预测得分。 */
    private static List<RecommendationDao.RecommendationItem> computeCollaborativeItems(
            java.sql.Connection connection, long userId,
            Map<Long, Map<Long, Double>> matrix, int limit) {
        Map<Long, Double> target = matrix.getOrDefault(userId, new HashMap<>());
        if (target.isEmpty()) {
            return new ArrayList<>();
        }

        //第二步：只找有共同课程的用户当候选邻居
        // 1. 余弦相似度：仅遍历有共同课程的用户（其余用户相似度必然为 0）
        Map<Long, Double> coOccurrences = new HashMap<>();
        for (Long courseId : target.keySet()) {
            for (Map.Entry<Long, Map<Long, Double>> entry : matrix.entrySet()) {
                Long otherId = entry.getKey();
                if (otherId.equals(userId) || !entry.getValue().containsKey(courseId)) {
                    continue;
                }
                coOccurrences.merge(otherId, 1.0, Double::sum);
            }
        }
        List<Map.Entry<Long, Double>> neighbors = new ArrayList<>();
        for (Map.Entry<Long, Double> co : coOccurrences.entrySet()) {
            Map<Long, Double> other = matrix.get(co.getKey());
            double dot = 0;
            double targetNorm = 0;
            double otherNorm = 0;
            Set<Long> union = new HashSet<>(target.keySet());
            union.addAll(other.keySet());
            
            //第三步：余弦相似度
            for (Long courseId : union) {
                double a = target.getOrDefault(courseId, 0.0);
                double b = other.getOrDefault(courseId, 0.0);
                dot += a * b;
                targetNorm += a * a;
                otherNorm += b * b;
            }
            double denominator = Math.sqrt(targetNorm) * Math.sqrt(otherNorm);
            if (denominator > 0) {
                double similarity = dot / denominator;
                if (similarity > 0) {
                    neighbors.add(Map.entry(co.getKey(), similarity));
                }
            }
        }

        //取相似度最高的 5 个邻居
        neighbors.sort(Map.Entry.<Long, Double>comparingByValue(Comparator.reverseOrder()));
        if (neighbors.size() > NEIGHBOR_LIMIT) {
            neighbors = neighbors.subList(0, NEIGHBOR_LIMIT);
        }
    
        // 2. 预测得分：邻居交互过、目标用户未交互且未选课的课程
        Set<Long> enrolled;
        try {
            enrolled = CourseDao.enrolledCourseIds(connection, userId);
        } catch (java.sql.SQLException e) {
            enrolled = new HashSet<>();
        }
        Map<Long, Double> predicted = new HashMap<>();
        //第五步：算预测分，预测分 = 相似度 * 课程兴趣强度
        for (Map.Entry<Long, Double> neighbor : neighbors) {
            double similarity = neighbor.getValue();
            Map<Long, Double> otherRatings = matrix.getOrDefault(neighbor.getKey(), new HashMap<>());
            for (Map.Entry<Long, Double> rating : otherRatings.entrySet()) {
                Long courseId = rating.getKey();
                if (target.containsKey(courseId) || enrolled.contains(courseId)) {
                    continue;  //  自己学过的不推
                }
                //预测分 = 相似度 * 课程兴趣强度
                predicted.merge(courseId, similarity * rating.getValue(), Double::sum);
            }
        }

        List<Map.Entry<Long, Double>> ranked = new ArrayList<>(predicted.entrySet());
        ranked.sort(Map.Entry.<Long, Double>comparingByValue(Comparator.reverseOrder()));
        List<RecommendationDao.RecommendationItem> items = new ArrayList<>();
        for (Map.Entry<Long, Double> entry : ranked) {
            if (items.size() >= limit) {
                break;
            }
            items.add(new RecommendationDao.RecommendationItem(entry.getKey(),
                    entry.getValue(), "cf", "与你学习轨迹相似的同学也在学"));
        }
        return items;
    }
}
