package com.zhixing.smartlearning.bootstrap;

import com.zhixing.smartlearning.config.AppConfig;
import com.zhixing.smartlearning.service.ExamService;
import com.zhixing.smartlearning.service.RecommendationService;
import com.zhixing.smartlearning.service.ServiceFactory;

import javax.servlet.ServletContextEvent;
import javax.servlet.ServletContextListener;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 应用启动入口：加载并校验配置，组装服务。
 *
 * <p>缺少配置时直接失败，避免以不安全的默认密码或签名密钥启动。</p>
 *
 * <p>同时启动考试截止自动强制提交的定时任务：扫描超过截止时间仍未提交的答卷，
 * 按已保存答案客观题自动判分（时间判定以后端为准，防止前端改本地时间绕过）。</p>
 */
public class AppBootstrap implements ServletContextListener {

    private static final Logger LOG = Logger.getLogger(AppBootstrap.class.getName());

    private ScheduledExecutorService examFinalizeScheduler;
    private ScheduledExecutorService recommendScheduler;

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        try {
            AppConfig config = AppConfig.get();
            ServiceFactory.initialize(config);
            startExamFinalizeScheduler();
            startRecommendationScheduler();
            LOG.info("知行课堂 SmartLearning 后端启动完成 [" + config.startupSummary() + "]");
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "知行课堂 SmartLearning 后端启动失败：" + e.getMessage());
            throw e;
        }
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        if (examFinalizeScheduler != null) {
            examFinalizeScheduler.shutdownNow();
            examFinalizeScheduler = null;
        }
        if (recommendScheduler != null) {
            recommendScheduler.shutdownNow();
            recommendScheduler = null;
        }
    }

    /**
     * 协同过滤推荐调度：每 30 秒消化一次增量脏用户（有新行为时即时重算），
     * 每 30 分钟做一次全量重算。接口始终读预计算结果，不阻塞请求。
     */
    private void startRecommendationScheduler() {
        recommendScheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "recommendation-scheduler");
            thread.setDaemon(true);
            return thread;
        });
        recommendScheduler.scheduleAtFixedRate(() -> {
            try {
                RecommendationService.scheduledRecompute(false);
            } catch (RuntimeException e) {
                LOG.log(Level.WARNING, "推荐增量重算异常：" + e.getMessage());
            }
        }, 30, 30, TimeUnit.SECONDS);

        recommendScheduler.scheduleAtFixedRate(() -> {
            try {
                RecommendationService.scheduledRecompute(true);
            } catch (RuntimeException e) {
                LOG.log(Level.WARNING, "推荐全量重算异常：" + e.getMessage());
            }
        }, 2, RecommendationService.FULL_RECOMPUTE_MINUTES, TimeUnit.MINUTES);
    }

    /** 每 30 秒扫描一次到点的答卷并强制提交（守卫线程，异常不中断调度）。 */
    private void startExamFinalizeScheduler() {
        examFinalizeScheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "exam-finalize-scheduler");
            thread.setDaemon(true);
            return thread;
        });
        examFinalizeScheduler.scheduleAtFixedRate(() -> {
            try {
                ExamService.finalizeExpiredAttempts();
            } catch (RuntimeException e) {
                LOG.log(Level.WARNING, "考试到点自动提交任务异常：" + e.getMessage());
            }
        }, 30, 30, TimeUnit.SECONDS);
    }
}
