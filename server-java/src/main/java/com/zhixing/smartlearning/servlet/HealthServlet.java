package com.zhixing.smartlearning.servlet;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * GET /api/v1/health ：与原后端完全一致的运行状态响应。
 */
public class HealthServlet extends BaseJsonServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("status", "ok");
        data.put("service", "SmartLearning API");

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("code", 0);
        body.put("message", "服务运行正常");
        body.put("data", data);
        writeJson(response, 200, body);
    }
}
