package com.zhixing.smartlearning.util;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/**
 * 时间约定：数据库 DATETIME 统一存 UTC（连接串 connectionTimeZone=UTC，
 * 应用写入走 utcNow()/UTC_TIMESTAMP()），展示时统一换算到东八区。
 */
public final class TimeUtil {

    /** 展示时区：东八区。 */
    public static final ZoneId DISPLAY_ZONE = ZoneId.of("Asia/Shanghai");

    private static final DateTimeFormatter MONTH_DAY = DateTimeFormatter.ofPattern("M 月 d 日");
    private static final DateTimeFormatter HOUR_MINUTE = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'");

    private TimeUtil() {
    }

    /** 当前 UTC 时间，截断到秒（与 MySQL DATETIME 精度一致）。 */
    public static LocalDateTime utcNow() {
        return LocalDateTime.now(ZoneOffset.UTC).withNano(0);
    }

    /** 把数据库里的 UTC 时间换算成展示用的东八区时间。 */
    public static LocalDateTime toDisplay(LocalDateTime utc) {
        return utc == null ? null : utc.atZone(ZoneOffset.UTC).withZoneSameInstant(DISPLAY_ZONE).toLocalDateTime();
    }

    /** ISO-8601 UTC 字符串（带 Z），供客户端 Instant 解析。 */
    public static String toIso(LocalDateTime utc) {
        return utc == null ? null : utc.withNano(0).format(ISO);
    }

    /** 相对时间文本：刚刚 / n 分钟前 / n 小时前 / 昨天 / n 天前 / M 月 d 日。 */
    public static String toRelativeText(LocalDateTime utc) {
        if (utc == null) {
            return "";
        }
        Duration duration = Duration.between(utc, utcNow());
        long minutes = duration.toMinutes();
        if (minutes < 1) {
            return "刚刚";
        }
        if (minutes < 60) {
            return minutes + " 分钟前";
        }
        long hours = duration.toHours();
        if (hours < 24) {
            return hours + " 小时前";
        }
        long days = duration.toDays();
        if (days == 1) {
            return "昨天";
        }
        if (days < 30) {
            return days + " 天前";
        }
        return toDisplay(utc).format(MONTH_DAY);
    }

    /** 日期文本：M 月 d 日（东八区）。 */
    public static String toDateText(LocalDateTime utc) {
        return utc == null ? "" : toDisplay(utc).format(MONTH_DAY);
    }

    /** 时刻文本：今天 20:00 / 明天 19:30 / M 月 d 日 HH:mm（东八区）。 */
    public static String toScheduleText(LocalDateTime utc) {
        if (utc == null) {
            return "";
        }
        LocalDateTime local = toDisplay(utc);
        LocalDate today = toDisplay(utcNow()).toLocalDate();
        if (local.toLocalDate().equals(today)) {
            return "今天 " + local.format(HOUR_MINUTE);
        }
        if (local.toLocalDate().equals(today.plusDays(1))) {
            return "明天 " + local.format(HOUR_MINUTE);
        }
        return local.format(MONTH_DAY) + " " + local.format(HOUR_MINUTE);
    }

    /** 时间段文本：HH:mm - HH:mm（东八区）。 */
    public static String toRangeText(LocalDateTime startUtc, LocalDateTime endUtc) {
        if (startUtc == null || endUtc == null) {
            return "";
        }
        return toDisplay(startUtc).format(HOUR_MINUTE) + " - " + toDisplay(endUtc).format(HOUR_MINUTE);
    }

    /** 日期键：yyyy-MM-dd（东八区），用于按天聚合。 */
    public static String toDateKey(LocalDateTime utc) {
        return utc == null ? "" : toDisplay(utc).toLocalDate().toString();
    }

    /** 展示时区的日期（用于按天聚合）。 */
    public static LocalDate toDisplayDate(LocalDateTime utc) {
        return utc == null ? null : toDisplay(utc).toLocalDate();
    }
}

