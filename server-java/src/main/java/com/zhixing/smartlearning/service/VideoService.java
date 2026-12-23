package com.zhixing.smartlearning.service;

import com.zhixing.smartlearning.config.AppConfig;
import com.zhixing.smartlearning.dao.AiKnowledgeDao;
import com.zhixing.smartlearning.dao.CourseDao;
import com.zhixing.smartlearning.dao.VideoDao;
import com.zhixing.smartlearning.db.Tx;
import com.zhixing.smartlearning.dto.business.CourseDtos;
import com.zhixing.smartlearning.exception.ApiException;

import javax.servlet.http.Part;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

/**
 * 视频资源服务：统一托管课程视频（上传 / 授权链接导入 / 删除 / 查询 / 流式播放取件）。
 *
 * <p>安全与边界说明：</p>
 * <ul>
 *   <li>仅允许 mp4（按文件魔数 ftyp 校验，不信任扩展名），大小上限由配置控制；</li>
 *   <li>同一课程内按 MD5 做重复文件判断，拒绝重复上传；</li>
 *   <li>「根据链接下载」仅为<b>授权课程资源导入</b>功能：主机必须在
 *       IMPORT_ALLOWED_HOSTS 白名单内（未配置则整体禁用），绝不是通用爬虫；
 *       使用者须自行确保对导入资源拥有合法版权或授权，本模块不做任何站外抓取。</li>
 *   <li>可选转码为预留项：无 ffmpeg 依赖时直接存储原始 mp4（status=ok），
 *       如后续接入转码队列，可在落库前将状态置为 transcoding。</li>
 * </ul>
 */
public final class VideoService {

    private VideoService() {
    }

    /** MP4 文件魔数：第 4~7 字节为 "ftyp"（ISO BMFF 容器）。 */
    private static final byte[] MP4_FTYP_MAGIC = {'f', 't', 'y', 'p'};
    private static final int MAGIC_CHECK_BYTES = 12;

    // ------------------------------------------------------------------
    // 教师端：上传
    // ------------------------------------------------------------------

    public static CourseDtos.VideoDto upload(long teacherId, long lessonId, Part filePart,
                                             Integer durationSeconds) {
        if (filePart == null || filePart.getSize() <= 0) {
            throw ApiException.validation("请选择要上传的视频文件");
        }
        AppConfig config = AppConfig.get();
        long maxBytes = config.videoMaxSizeMb() * 1024L * 1024L;
        if (filePart.getSize() > maxBytes) {
            throw ApiException.validation("视频大小超出上限（" + config.videoMaxSizeMb() + " MB）");
        }
        String originalName = resolveOriginalName(filePart);
        try {
            Path tempFile = Files.createTempFile("smartlearning-upload-", ".mp4");
            try {
                try (InputStream in = filePart.getInputStream()) {
                    Files.copy(in, tempFile, StandardCopyOption.REPLACE_EXISTING);
                }
                return persistVideo(teacherId, lessonId, originalName, tempFile, durationSeconds);
            } finally {
                Files.deleteIfExists(tempFile);
            }
        } catch (IOException e) {
            throw ApiException.internal();
        }
    }

    // ------------------------------------------------------------------
    // 教师端：授权链接导入（非通用爬虫，见类注释版权说明）
    // ------------------------------------------------------------------

    public static CourseDtos.VideoDto importFromUrl(long teacherId, long lessonId,
                                                    CourseDtos.VideoImportRequest request) {
        if (request == null || request.sourceUrl() == null || request.sourceUrl().isBlank()) {
            throw ApiException.validation("请提供视频源链接");
        }
        AppConfig config = AppConfig.get();
        List<String> allowlist = config.videoImportAllowedHosts();
        if (allowlist.isEmpty()) {
            throw ApiException.validation("未配置授权视频源白名单（IMPORT_ALLOWED_HOSTS），导入功能已禁用");
        }
        URI uri;
        try {
            uri = URI.create(request.sourceUrl().trim());
        } catch (RuntimeException e) {
            throw ApiException.validation("视频源链接格式不正确");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase();
        if (!scheme.equals("http") && !scheme.equals("https")) {
            throw ApiException.validation("仅支持 http/https 链接");
        }
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase();
        boolean allowed = allowlist.stream().anyMatch(h ->
                host.equals(h.toLowerCase()) || host.endsWith("." + h.toLowerCase()));
        if (!allowed) {
            throw ApiException.validation("视频源不在授权主机白名单内，禁止导入");
        }

        long maxBytes = config.videoMaxSizeMb() * 1024L * 1024L;
        try {
            Path tempFile = Files.createTempFile("smartlearning-import-", ".mp4");
            try {
                HttpURLConnection connection = (HttpURLConnection) uri.toURL().openConnection();
                connection.setConnectTimeout(10_000);
                connection.setReadTimeout(30_000);
                connection.setInstanceFollowRedirects(true);
                int status = connection.getResponseCode();
                if (status < 200 || status >= 300) {
                    throw ApiException.validation("视频源返回异常状态：" + status);
                }
                long downloaded = 0;
                try (InputStream in = connection.getInputStream();
                     OutputStream out = Files.newOutputStream(tempFile)) {
                    byte[] buffer = new byte[8192];
                    int read;
                    while ((read = in.read(buffer)) != -1) {
                        downloaded += read;
                        if (downloaded > maxBytes) {
                            throw ApiException.validation(
                                    "视频大小超出上限（" + config.videoMaxSizeMb() + " MB）");
                        }
                        out.write(buffer, 0, read);
                    }
                }
                if (downloaded <= 0) {
                    throw ApiException.validation("视频源内容为空");
                }
                return persistVideo(teacherId, lessonId, resolveFileName(uri, request.sourceUrl()),
                        tempFile, request.durationSeconds());
            } finally {
                Files.deleteIfExists(tempFile);
            }
        } catch (IOException e) {
            throw ApiException.validation("视频下载失败，请确认链接可访问");
        }
    }

    // ------------------------------------------------------------------
    // 教师端：删除 / 查询
    // ------------------------------------------------------------------

    public static CourseDtos.MessageDto deleteVideo(long teacherId, long videoId) {
        return Tx.inTransaction(connection -> {
            VideoDao.VideoRow video = VideoDao.findById(connection, videoId);
            if (video == null || !"ok".equals(video.status())) {
                throw ApiException.notFound();
            }
            CourseDao.requireCourseOwner(connection, video.courseId(), teacherId);
            VideoDao.markInvalid(connection, videoId);
            return new CourseDtos.MessageDto("视频已删除");
        });
    }

    public static CourseDtos.VideoDto videoInfo(long teacherId, long videoId) {
        return Tx.query(connection -> {
            VideoDao.VideoRow video = VideoDao.findById(connection, videoId);
            if (video == null) {
                throw ApiException.notFound();
            }
            CourseDao.requireCourseOwner(connection, video.courseId(), teacherId);
            return toDto(video);
        });
    }

    public static List<CourseDtos.VideoDto> listByLesson(long teacherId, long lessonId) {
        return Tx.query(connection -> {
            CourseDao.LessonRow lesson = CourseDao.findLesson(connection, lessonId);
            if (lesson == null) {
                throw ApiException.notFound();
            }
            CourseDao.requireCourseOwner(connection, lesson.courseId(), teacherId);
            List<CourseDtos.VideoDto> result = new ArrayList<>();
            VideoDao.VideoRow video = VideoDao.findByLesson(connection, lessonId);
            if (video != null) {
                result.add(toDto(video));
            }
            return result;
        });
    }

    // ------------------------------------------------------------------
    // 学生端播放：课时详情使用的流地址（相对路径，客户端拼接 Base URL）
    // ------------------------------------------------------------------

    /** 课时绑定的托管视频；无则返回 null（课时详情回退使用原 video_url 外链）。 */
    public static VideoDao.VideoRow findPlayableByLesson(long lessonId) {
        return Tx.query(connection -> VideoDao.findByLesson(connection, lessonId));
    }

    public static String streamRelativePath(long videoId) {
        return "/api/v1/videos/" + videoId + "/stream";
    }

    // ------------------------------------------------------------------
    // 内部：落盘 + 校验 + 入库（上传与导入共用）
    // ------------------------------------------------------------------

    private static CourseDtos.VideoDto persistVideo(long teacherId, long lessonId,
                                                    String originalName, Path downloadedFile,
                                                    Integer durationSeconds) throws IOException {
        // 1. MP4 魔数校验（不信任扩展名）
        try (InputStream header = Files.newInputStream(downloadedFile)) {
            byte[] head = header.readNBytes(MAGIC_CHECK_BYTES);
            if (!isMp4(head)) {
                throw ApiException.validation("仅支持 mp4 格式的视频文件");
            }
        }
        long size = Files.size(downloadedFile);
        long maxBytes = AppConfig.get().videoMaxSizeMb() * 1024L * 1024L;
        if (size > maxBytes) {
            throw ApiException.validation(
                    "视频大小超出上限（" + AppConfig.get().videoMaxSizeMb() + " MB）");
        }

        // 真实时长以文件容器为准（mvhd），客户端上报值仅在探测失败时兜底，
        // 避免「课时完成判定」被错误时长放大或缩小。
        int probed = com.zhixing.smartlearning.util.Mp4Probe.durationSeconds(downloadedFile);
        Integer effectiveDuration = probed > 0 ? probed
                : (durationSeconds != null && durationSeconds > 0 ? durationSeconds : null);

        // 文件落盘与 MD5 计算放到事务外（IO 异常独立处理，不污染数据库事务）
        String md5;
        try {
            md5 = md5Hex(downloadedFile);
        } catch (IOException e) {
            throw ApiException.internal();
        }
        final Path[] stored = new Path[1];
        try {
            CourseDao.LessonRow lesson = Tx.query(connection -> {
                CourseDao.LessonRow row = CourseDao.findLesson(connection, lessonId);
                if (row == null) {
                    throw ApiException.notFound();
                }
                CourseDao.requireCourseOwner(connection, row.courseId(), teacherId);
                VideoDao.VideoRow duplicate = VideoDao.findByMd5(connection, row.courseId(), md5);
                if (duplicate != null) {
                    throw ApiException.validation("该视频文件已存在于本课程（课时 "
                            + duplicate.lessonId() + "），请勿重复上传");
                }
                return row;
            });
            Path storageDir = AppConfig.get().videoStorageDir().resolve(
                    String.valueOf(lesson.courseId()));
            Files.createDirectories(storageDir);
            Path target = storageDir.resolve(java.util.UUID.randomUUID() + ".mp4");
            Files.move(downloadedFile, target, StandardCopyOption.REPLACE_EXISTING);
            stored[0] = target;
        } catch (IOException e) {
            throw ApiException.internal();
        }

        return Tx.inTransaction(connection -> {
            CourseDao.LessonRow lesson = CourseDao.findLesson(connection, lessonId);
            // 同课时重复绑定：先失效旧视频记录（磁盘旧文件保留，由后续清理处理）
            VideoDao.VideoRow existing = VideoDao.findByLesson(connection, lessonId);
            if (existing != null) {
                VideoDao.markInvalid(connection, existing.id());
            }
            long videoId = VideoDao.insert(connection, lessonId, lesson.courseId(),
                    originalName, stored[0].toString(), size, effectiveDuration, md5, teacherId);
            VideoDao.VideoRow row = VideoDao.findById(connection, videoId);
            // 关键回写：学生端课时详情读取 course_lessons.video_url 才能播放；
            // 课时时长同步为真实时长，保证列表展示与完成判定口径一致。
            VideoDao.bindLessonVideo(connection, lessonId, streamRelativePath(videoId),
                    effectiveDuration == null ? 0 : effectiveDuration);
            // 异步后置任务：为视频生成带时间戳的字幕分片（只预处理一次）
            scheduleSegmentGeneration(videoId, effectiveDuration);
            return toDto(row);
        });
    }

    /** 异步生成字幕分片：视频上传成功后后台执行，不阻塞上传响应；失败不影响主流程。 */
    private static void scheduleSegmentGeneration(long videoId, Integer durationSeconds) {
        SEGMENT_EXECUTOR.execute(() -> {
            try {
                Tx.inTransaction(connection -> {
                    AiKnowledgeDao.generateSegments(connection, videoId,
                            durationSeconds == null ? 0 : durationSeconds, 60, 20);
                    return null;
                });
            } catch (RuntimeException ignored) {
                // 分片生成失败不影响视频播放；下次查询知识点时会在视频服务里补生成
            }
        });
    }

    /** 字幕分片生成专用线程池（守护线程，视频较多时也不会拖慢上传）。 */
    private static final java.util.concurrent.ExecutorService SEGMENT_EXECUTOR =
            java.util.concurrent.Executors.newFixedThreadPool(2, runnable -> {
                Thread thread = new Thread(runnable, "video-segment-generator");
                thread.setDaemon(true);
                return thread;
            });

    private static boolean isMp4(byte[] head) {
        if (head == null || head.length < MAGIC_CHECK_BYTES) {
            return false;
        }
        for (int i = 0; i < MP4_FTYP_MAGIC.length; i++) {
            if (head[4 + i] != MP4_FTYP_MAGIC[i]) {
                return false;
            }
        }
        return true;
    }

    private static String md5Hex(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            MessageDigest digest = MessageDigest.getInstance("MD5");
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                digest.update(buffer, 0, read);
            }
            StringBuilder hex = new StringBuilder();
            for (byte b : digest.digest()) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw ApiException.internal();
        }
    }

    private static String resolveOriginalName(Part part) {
        String submitted = part.getSubmittedFileName();
        if (submitted == null || submitted.isBlank()) {
            return "video.mp4";
        }
        // 只保留文件名，去除任何路径成分
        String name = submitted.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).trim();
        return name.isEmpty() ? "video.mp4" : name;
    }

    private static String resolveFileName(URI uri, String fallback) {
        String path = uri.getPath();
        if (path != null && !path.isBlank()) {
            String name = path.substring(path.lastIndexOf('/') + 1).trim();
            if (!name.isEmpty()) {
                return name;
            }
        }
        return "imported-video.mp4".equals(fallback) ? fallback : "imported-video.mp4";
    }

    private static CourseDtos.VideoDto toDto(VideoDao.VideoRow row) {
        return new CourseDtos.VideoDto(row.id(), row.lessonId(), row.courseId(),
                row.originalName(), row.fileSize(), row.durationSeconds(), row.status(),
                streamRelativePath(row.id()),
                row.createdAt() == null ? null : com.zhixing.smartlearning.util.TimeUtil.toIso(row.createdAt()));
    }
}
