package com.zhixing.smartlearning.servlet;

import com.zhixing.smartlearning.db.Tx;
import com.zhixing.smartlearning.exception.ApiException;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * GET /api/v1/health/db ：检查数据库连接，不泄露任何连接配置。
 */
public class DatabaseHealthServlet extends BaseJsonServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        try {
            Tx.query(connection -> {
                try (var statement = connection.createStatement()) {
                    statement.execute("SELECT 1");
                }
                return null;
            });
        } catch (ApiException e) {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("code", 1000);
            body.put("message", "数据库连接异常");
            body.put("detail", null);
            writeJson(response, 503, body);
            return;
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("database", "ok");

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("code", 0);
        body.put("message", "数据库连接正常");
        body.put("data", data);
        writeJson(response, 200, body);
    }
}
