package com.zhixing.smartlearning.live.util;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/** 统一 UTC 时间工具（与认证后端数据库口径保持一致）。 */
public final class TimeUtil {

    private static final DateTimeFormatter ISO_UTC =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'");

    private TimeUtil() {
    }

    public static LocalDateTime nowUtc() {
        return LocalDateTime.now(ZoneOffset.UTC).withNano(0);
    }

    public static String formatUtc(LocalDateTime value) {
        return value == null ? null : ISO_UTC.format(value);
    }
}
