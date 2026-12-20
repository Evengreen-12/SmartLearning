package com.zhixing.smartlearning.servlet;

import com.zhixing.smartlearning.dao.CourseDao;
import com.zhixing.smartlearning.dao.VideoDao;
import com.zhixing.smartlearning.db.Tx;
import com.zhixing.smartlearning.exception.ApiException;
import com.zhixing.smartlearning.model.CurrentAuth;
import com.zhixing.smartlearning.service.VideoService;
import com.zhixing.smartlearning.util.Json;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 视频流式播放接口：GET /api/v1/videos/{id}/stream
 *
 * <p>面向 Android ExoPlayer：支持 HTTP Range 请求（进度拖动 / 分段加载），
 * 返回 206 Partial Content；鉴权由 AuthFilter 统一完成后在此校验课程权限
 * （已选课的学生或课程归属教师）。</p>
 *
 * <p>响应头：Content-Type=video/mp4、Accept-Ranges=bytes；
 * 无 Range 头时返回 200 全量内容。文件丢失时把记录标记为失效并返回 404。</p>
 */
public class VideoStreamServlet extends HttpServlet {

    private static final long STREAM_CHUNK_SIZE = 64L * 1024L;
    private static final long MAX_STREAM_BYTES_PER_REQUEST = 512L * 1024L * 1024L;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        long videoId;
        try {
            // 路径形如 /{videoId}/stream
            String pathInfo = request.getPathInfo();
            String[] segments = pathInfo == null ? new String[0] : pathInfo.split("/");
            videoId = Long.parseLong(segments[1]);
        } catch (RuntimeException e) {
            writeJsonError(response, HttpServletResponse.SC_NOT_FOUND, 404, "视频不存在");
            return;
        }

        CurrentAuth auth = (CurrentAuth) request.getAttribute(CurrentAuth.ATTRIBUTE);
        if (auth == null) {
            writeJsonError(response, HttpServletResponse.SC_UNAUTHORIZED, 40102, "无效或过期的令牌");
            return;
        }

        VideoDao.VideoRow video;
        boolean permitted;
        try {
            video = Tx.query(connection -> VideoDao.findById(connection, videoId));
            if (video == null || !"ok".equals(video.status())) {
                writeJsonError(response, HttpServletResponse.SC_NOT_FOUND, 404, "视频不存在或已失效");
                return;
            }
            permitted = Tx.query(connection -> CourseDao.isEnrolled(connection, video.courseId(),
                    auth.user().id()))
                    || video.uploadedBy() == auth.user().id();
        } catch (RuntimeException e) {
            throw ApiException.internal();
        }
        if (!permitted) {
            writeJsonError(response, HttpServletResponse.SC_FORBIDDEN, 40301, "请先选修该课程");
            return;
        }

        Path filePath = Path.of(video.storagePath());
        File file = filePath.toFile();
        if (!file.exists() || !file.isFile()) {
            // 文件本体丢失：标记失效，避免后续请求继续命中坏记录
            Tx.inTransaction(connection -> {
                VideoDao.markInvalid(connection, videoId);
                return null;
            });
            writeJsonError(response, HttpServletResponse.SC_NOT_FOUND, 404, "视频文件不存在");
            return;
        }

        long fileLength = Files.size(filePath);
        long start = 0;
        long end = fileLength - 1;
        boolean isRangeRequest = false;
        String rangeHeader = request.getHeader("Range");
        if (rangeHeader != null && rangeHeader.startsWith("bytes=")) {
            // 仅处理标准单区间 Range，例如 bytes=start-end / bytes=start-
            String spec = rangeHeader.substring("bytes=".length()).split(",")[0].trim();
            int dash = spec.indexOf('-');
            try {
                if (dash >= 0) {
                    String startText = spec.substring(0, dash).trim();
                    String endText = spec.substring(dash + 1).trim();
                    if (!startText.isEmpty()) {
                        start = Long.parseLong(startText);
                        if (!endText.isEmpty()) {
                            end = Long.parseLong(endText);
                        }
                    } else if (!endText.isEmpty()) {
                        // bytes=-N：最后 N 字节
                        start = Math.max(0, fileLength - Long.parseLong(endText));
                    }
                }
            } catch (NumberFormatException e) {
                writeJsonError(response, HttpServletResponse.SC_BAD_REQUEST, 400, "Range 头格式不正确");
                return;
            }
            isRangeRequest = true;
        }

        if (start < 0 || start >= fileLength || end < start) {
            response.setHeader("Content-Range", "bytes */" + fileLength);
            writeJsonError(response, HttpServletResponse.SC_REQUESTED_RANGE_NOT_SATISFIABLE,
                    416, "请求的播放范围不合法");
            return;
        }
        // 单次响应长度上限：兼容播放器分段拉取，同时防止单请求拖走整个文件
        end = Math.min(end, start + MAX_STREAM_BYTES_PER_REQUEST - 1);
        end = Math.min(end, fileLength - 1);
        long contentLength = end - start + 1;

        response.reset();
        response.setStatus(isRangeRequest
                ? HttpServletResponse.SC_PARTIAL_CONTENT
                : HttpServletResponse.SC_OK);
        response.setContentType("video/mp4");
        response.setHeader("Accept-Ranges", "bytes");
        response.setHeader("Content-Range", "bytes " + start + "-" + end + "/" + fileLength);
        response.setHeader("Content-Length", String.valueOf(contentLength));

        try (RandomAccessFile source = new RandomAccessFile(file, "r");
             OutputStream out = response.getOutputStream()) {
            source.seek(start);
            long remaining = contentLength;
            byte[] buffer = new byte[(int) STREAM_CHUNK_SIZE];
            while (remaining > 0) {
                int toRead = (int) Math.min(buffer.length, remaining);
                int read = source.read(buffer, 0, toRead);
                if (read == -1) {
                    break;
                }
                out.write(buffer, 0, read);
                remaining -= read;
            }
            out.flush();
        } catch (IOException clientGone) {
            // 播放器拖动进度会主动断开连接，属正常现象，无需记录
        }
    }

    private void writeJsonError(HttpServletResponse response, int status, int code, String message)
            throws IOException {
        response.reset();
        response.setStatus(status);
        response.setContentType("application/json; charset=UTF-8");
        response.getWriter().write(Json.write(java.util.Map.of(
                "code", code,
                "message", message,
                "detail", ""
        )));
    }
}
