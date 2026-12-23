package com.zhixing.smartlearning.servlet;

import com.zhixing.smartlearning.config.AppConfig;

import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;

/**
 * 课程封面读取：GET /api/v1/covers/{courseId}
 *
 * <p>封面属于公开的教学展示资源（不含用户隐私），由 AuthFilter 放行；
 * 文件保存在 Tomcat 部署目录之外的持久化目录，重新部署 WAR 不会丢失。</p>
 */
public class CoverImageServlet extends HttpServlet {

    private static final Map<String, String> CONTENT_TYPES = Map.of(
            "jpg", "image/jpeg",
            "jpeg", "image/jpeg",
            "png", "image/png",
            "webp", "image/webp");

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        long courseId;
        try {
            String pathInfo = request.getPathInfo();
            String[] segments = pathInfo == null ? new String[0] : pathInfo.split("/");
            courseId = Long.parseLong(segments[1]);
        } catch (RuntimeException e) {
            writeError(response, HttpServletResponse.SC_NOT_FOUND, "封面不存在");
            return;
        }

        Path dir = AppConfig.get().coverStorageDir();
        for (String ext : CONTENT_TYPES.keySet()) {
            Path file = dir.resolve("course_" + courseId + "." + ext);
            if (Files.isRegularFile(file)) {
                String type = CONTENT_TYPES.get(ext.toLowerCase(Locale.ROOT));
                response.setStatus(HttpServletResponse.SC_OK);
                response.setContentType(type);
                response.setContentLengthLong(Files.size(file));
                // 地址带版本参数，允许短期缓存，换封面后 URL 变化即失效
                response.setHeader("Cache-Control", "public, max-age=300");
                try (OutputStream out = response.getOutputStream()) {
                    Files.copy(file, out);
                    out.flush();
                }
                return;
            }
        }
        writeError(response, HttpServletResponse.SC_NOT_FOUND, "封面不存在");
    }

    private static void writeError(HttpServletResponse response, int status, String message)
            throws IOException {
        response.setStatus(status);
        response.setContentType("application/json; charset=UTF-8");
        response.getWriter().write("{\"code\":" + status + ",\"message\":\"" + message + "\"}");
    }
}
