package com.zhixing.smartlearning.servlet;

import com.zhixing.smartlearning.config.AppConfig;
import com.zhixing.smartlearning.dao.CourseDao;
import com.zhixing.smartlearning.db.Tx;
import com.zhixing.smartlearning.model.CurrentAuth;
import com.zhixing.smartlearning.util.Json;

import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;

/**
 * 课程资料下载：GET /api/v1/resources/{id}/download
 *
 * <p>鉴权由 AuthFilter（/api/v1/*）完成；此处校验课程归属教师或已选课学生，
 * 仅当记录为真实上传文件（file_url 指向本下载接口）时从存储目录读取并返回。</p>
 */
public class ResourceDownloadServlet extends HttpServlet {

    private static final Map<String, String> CONTENT_TYPES = Map.of(
            "PDF", "application/pdf",
            "DOC", "application/msword",
            "DOCX", "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "PPT", "application/vnd.ms-powerpoint",
            "PPTX", "application/vnd.openxmlformats-officedocument.presentationml.presentation",
            "MP4", "video/mp4",
            "ZIP", "application/zip",
            "TXT", "text/plain; charset=UTF-8",
            "PNG", "image/png",
            "JPG", "image/jpeg");

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        long resourceId;
        try {
            String pathInfo = request.getPathInfo();
            String[] segments = pathInfo == null ? new String[0] : pathInfo.split("/");
            resourceId = Long.parseLong(segments[1]);
        } catch (RuntimeException e) {
            writeJsonError(response, HttpServletResponse.SC_NOT_FOUND, 404, "资料不存在");
            return;
        }

        CurrentAuth auth = (CurrentAuth) request.getAttribute(CurrentAuth.ATTRIBUTE);
        if (auth == null) {
            writeJsonError(response, HttpServletResponse.SC_UNAUTHORIZED, 40102, "无效或过期的令牌");
            return;
        }

        CourseDao.ResourceFileRow resource;
        boolean permitted;
        try {
            resource = Tx.query(connection -> CourseDao.findResourceFile(connection, resourceId));
            if (resource == null || resource.withdrawn()) {
                writeJsonError(response, HttpServletResponse.SC_NOT_FOUND, 404, "资料不存在");
                return;
            }
            permitted = Tx.query(connection -> CourseDao.isCourseOwner(connection,
                    resource.courseId(), auth.user().id())
                    || CourseDao.isEnrolled(connection, resource.courseId(), auth.user().id()));
        } catch (RuntimeException e) {
            writeJsonError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, 1000, "服务器内部错误");
            return;
        }
        if (!permitted) {
            writeJsonError(response, HttpServletResponse.SC_FORBIDDEN, 40301, "请先选修该课程");
            return;
        }

        String downloadPath = "/api/v1/resources/" + resourceId + "/download";
        String fileType = resource.fileType() == null ? "" : resource.fileType().trim().toUpperCase(Locale.ROOT);
        if (!downloadPath.equals(resource.fileUrl()) || !fileType.matches("[A-Z0-9]{1,8}")) {
            writeJsonError(response, HttpServletResponse.SC_NOT_FOUND, 404, "资料文件不存在");
            return;
        }
        Path file = AppConfig.get().resourceStorageDir()
                .resolve(resourceId + "." + fileType.toLowerCase(Locale.ROOT));
        if (!Files.isRegularFile(file)) {
            writeJsonError(response, HttpServletResponse.SC_NOT_FOUND, 404, "资料文件不存在");
            return;
        }

        String fileName = resource.title() == null || resource.title().isBlank()
                ? "resource-" + resourceId + "." + fileType.toLowerCase(Locale.ROOT)
                : resource.title().trim();
        if (!fileName.toLowerCase(Locale.ROOT).endsWith("." + fileType.toLowerCase(Locale.ROOT))) {
            fileName = fileName + "." + fileType.toLowerCase(Locale.ROOT);
        }
        String encodedName = URLEncoder.encode(fileName, StandardCharsets.UTF_8)
                .replace("+", "%20");

        long fileSize = Files.size(file);
        response.reset();
        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType(CONTENT_TYPES.getOrDefault(fileType, "application/octet-stream"));
        response.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" + encodedName);
        response.setHeader("Content-Length", String.valueOf(fileSize));

        try (InputStream in = Files.newInputStream(file);
             OutputStream out = response.getOutputStream()) {
            byte[] buffer = new byte[64 * 1024];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
            out.flush();
        } catch (IOException clientGone) {
            // 客户端中断下载属正常现象
        }
    }

    private void writeJsonError(HttpServletResponse response, int status, int code, String message)
            throws IOException {
        response.reset();
        response.setStatus(status);
        response.setContentType("application/json; charset=UTF-8");
        response.getWriter().write(Json.write(Map.of(
                "code", code,
                "message", message,
                "detail", ""
        )));
    }
}
