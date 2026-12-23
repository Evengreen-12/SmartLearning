package com.zhixing.smartlearning.util;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

/**
 * 轻量 MP4（ISO BMFF）时长探测。
 *
 * <p>只读取容器头部结构，不解码音视频，不依赖 ffmpeg 等外部进程：
 * 从顶层 box 中定位 {@code moov}，再在其中读取 {@code mvhd} 的
 * timescale 与 duration，换算出真实播放时长（秒）。</p>
 *
 * <p>用途：视频上传时以文件本身的真实时长入库，避免信任客户端上报值
 * 导致「课时完成判定」失真。</p>
 */
public final class Mp4Probe {

    private Mp4Probe() {
    }

    private static final int MAX_SCAN_BOXES = 4096;

    /** 探测真实时长（秒）；无法解析时返回 0，调用方需自行回退。 */
    public static int durationSeconds(Path file) {
        if (file == null) {
            return 0;
        }
        try (RandomAccessFile raf = new RandomAccessFile(file.toFile(), "r")) {
            long length = raf.length();
            long offset = 0;
            int boxes = 0;
            while (offset + 8 <= length && boxes++ < MAX_SCAN_BOXES) {
                raf.seek(offset);
                long size = readUint32(raf);
                byte[] typeBytes = new byte[4];
                raf.readFully(typeBytes);
                String type = new String(typeBytes, StandardCharsets.US_ASCII);
                long headerSize = 8;
                if (size == 1) {
                    size = readUint64(raf);
                    headerSize = 16;
                } else if (size == 0) {
                    size = length - offset;
                }
                if (size < headerSize || offset + size > length) {
                    return 0;
                }
                if ("moov".equals(type)) {
                    return readMvhd(raf, offset + headerSize, offset + size);
                }
                offset += size;
            }
            return 0;
        } catch (IOException | RuntimeException e) {
            return 0;
        }
    }

    /** 在 moov 的载荷范围内查找 mvhd。 */
    private static int readMvhd(RandomAccessFile raf, long start, long end) throws IOException {
        long offset = start;
        int boxes = 0;
        while (offset + 8 <= end && boxes++ < MAX_SCAN_BOXES) {
            raf.seek(offset);
            long size = readUint32(raf);
            byte[] typeBytes = new byte[4];
            raf.readFully(typeBytes);
            String type = new String(typeBytes, StandardCharsets.US_ASCII);
            long headerSize = 8;
            if (size == 1) {
                size = readUint64(raf);
                headerSize = 16;
            } else if (size == 0) {
                size = end - offset;
            }
            if (size < headerSize || offset + size > end) {
                return 0;
            }
            if ("mvhd".equals(type)) {
                long payload = offset + headerSize;
                raf.seek(payload);
                int version = raf.readUnsignedByte();
                raf.skipBytes(3); // flags
                long timescale;
                long duration;
                if (version == 1) {
                    raf.skipBytes(16);       // creation + modification (64bit)
                    timescale = readUint32(raf);
                    duration = readUint64(raf);
                } else {
                    raf.skipBytes(8);        // creation + modification (32bit)
                    timescale = readUint32(raf);
                    duration = readUint32(raf);
                }
                if (timescale <= 0 || duration <= 0) {
                    return 0;
                }
                long seconds = Math.round((double) duration / (double) timescale);
                if (seconds <= 0 || seconds > 24 * 3600L) {
                    return 0;
                }
                return (int) seconds;
            }
            offset += size;
        }
        return 0;
    }

    private static long readUint32(RandomAccessFile raf) throws IOException {
        return raf.readInt() & 0xFFFFFFFFL;
    }

    private static long readUint64(RandomAccessFile raf) throws IOException {
        long value = raf.readLong();
        return value < 0 ? Long.MAX_VALUE : value;
    }
}
