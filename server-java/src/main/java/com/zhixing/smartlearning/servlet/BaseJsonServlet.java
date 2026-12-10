package com.zhixing.smartlearning.servlet;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.zhixing.smartlearning.exception.ValidationException;
import com.zhixing.smartlearning.util.Json;

import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.BufferedReader;
import java.io.IOException;

/**
 * Servlet 基类：统一读取 JSON 请求体、写出 JSON 响应。
 */
public abstract class BaseJsonServlet extends HttpServlet {

    protected static <T> T parseBody(HttpServletRequest request, Class<T> type) {
        String body = readBody(request);
        if (body == null || body.isBlank()) {
            throw ValidationException.malformedJson();
        }
        try {
            return Json.read(body, type);
        } catch (JsonProcessingException e) {
            throw ValidationException.malformedJson();
        }
    }

    protected static String readBody(HttpServletRequest request) {
        StringBuilder builder = new StringBuilder();
        try (BufferedReader reader = request.getReader()) {
            char[] buffer = new char[1024];
            int read;
            while ((read = reader.read(buffer)) != -1) {
                builder.append(buffer, 0, read);
            }
        } catch (IOException e) {
            throw ValidationException.malformedJson();
        }
        return builder.toString();
    }

    protected static void writeJson(HttpServletResponse response, int status, Object body)
            throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(Json.write(body));
    }
}
