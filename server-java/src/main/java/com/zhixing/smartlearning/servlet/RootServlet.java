package com.zhixing.smartlearning.servlet;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * GET / ：服务欢迎信息。
 */
public class RootServlet extends BaseJsonServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("message", "欢迎使用知行课堂 SmartLearning API");
        body.put("version", "1.0.0");
        writeJson(response, 200, body);
    }
}
