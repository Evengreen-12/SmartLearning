package com.zhixing.smartlearning.bootstrap;

import com.zhixing.smartlearning.config.AppConfig;
import com.zhixing.smartlearning.service.ServiceFactory;

import javax.servlet.ServletContextEvent;
import javax.servlet.ServletContextListener;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 应用启动入口：加载并校验配置，组装服务。
 *
 * <p>缺少配置时直接失败，避免以不安全的默认密码或签名密钥启动。</p>
 */
public class AppBootstrap implements ServletContextListener {

    private static final Logger LOG = Logger.getLogger(AppBootstrap.class.getName());

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        try {
            AppConfig config = AppConfig.get();
            ServiceFactory.initialize(config);
            LOG.info("知行课堂 SmartLearning 后端启动完成 [" + config.startupSummary() + "]");
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "知行课堂 SmartLearning 后端启动失败：" + e.getMessage());
            throw e;
        }
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        // 当前使用 DriverManager 管理连接，无全局资源需要释放
    }
}
