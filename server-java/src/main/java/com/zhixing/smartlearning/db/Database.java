package com.zhixing.smartlearning.db;

import com.zhixing.smartlearning.config.AppConfig;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/**
 * 数据库连接工厂。
 *
 * <p>使用 JDBC 标准接口：每次请求从 DriverManager 获取连接，
 * 通过 try-with-resources 及时关闭，事务由 {@link Tx} 统一提交或回滚。</p>
 */
public final class Database {

    private Database() {
    }

    static {
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException ignored) {
            // 测试环境使用 H2 时不加载 MySQL 驱动
        }
    }

    public static Connection getConnection() throws SQLException {
        AppConfig config = AppConfig.get();
        return DriverManager.getConnection(config.dbUrl(), config.dbUser(), config.dbPassword());
    }
}
