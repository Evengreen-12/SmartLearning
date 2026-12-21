package com.zhixing.smartlearning.db;

import com.zhixing.smartlearning.exception.ApiException;
import com.zhixing.smartlearning.exception.DuplicateKeyException;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * JDBC 事务模板。
 *
 * <p>只把 SQL 异常转换为统一的 500 错误，绝不把 SQL 细节返回客户端。</p>
 */
public final class Tx {

    private static final Logger LOG = Logger.getLogger(Tx.class.getName());

    private Tx() {
    }

    @FunctionalInterface
    public interface Work<T> {
        T run(Connection connection) throws SQLException;
    }

    /** 只读查询：不显式开启事务。 */
    public static <T> T query(Work<T> work) {
        try (Connection connection = Database.getConnection()) {
            return work.run(connection);
        } catch (SQLException e) {
            throw translate(e);
        }
    }

    /** 写操作：开启事务，成功提交，异常回滚。 */
    public static <T> T inTransaction(Work<T> work) {
        Connection connection = null;
        try {
            connection = Database.getConnection();
            boolean originalAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                T result = work.run(connection);
                connection.commit();
                return result;
            } catch (ApiException e) {
                if (e.isCommitBeforeThrow()) {
                    connection.commit();
                } else {
                    connection.rollback();
                }
                throw e;
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            } finally {
                try {
                    connection.setAutoCommit(originalAutoCommit);
                } catch (SQLException ignored) {
                    // 连接即将关闭，恢复失败可忽略
                }
            }
        } catch (SQLException e) {
            throw translate(e);
        } finally {
            if (connection != null) {
                try {
                    connection.close();
                } catch (SQLException ignored) {
                    // 关闭异常不覆盖业务结果
                }
            }
        }
    }

    private static RuntimeException translate(SQLException e) {
        if (isDuplicateKey(e)) {
            return new DuplicateKeyException(e);
        }
        LOG.log(Level.WARNING, "数据库访问失败: {0} [{1}] {2}",
                new Object[]{e.getClass().getSimpleName(), e.getSQLState(), e.getMessage()});
        return ApiException.internal();
    }

    private static boolean isDuplicateKey(SQLException e) {
        String state = e.getSQLState();
        return state != null && state.startsWith("23");
    }
}
