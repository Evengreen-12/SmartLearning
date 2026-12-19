package com.zhixing.smartlearning.util;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

/**
 * 全库统一使用 UTC 时间，数据库字段为 DATETIME（无时区）。
 * 展示文本统一按 Asia/Shanghai 生成，避免各端时间格式不一致。
 */
public final class TimeUtil {

    private static final ZoneId DISPLAY_ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter MONTH_DAY = DateTimeFormatter.ofPattern("M 月 d 日");
    private static final DateTimeFormatter HOUR_MINUTE = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'");

    private TimeUtil() {
    }

    /** 当前 UTC 时间，截断到秒（与 MySQL DATETIME 精度一致）。 */
    public static LocalDateTime utcNow() {
        return LocalDateTime.now(ZoneOffset.UTC).withNano(0);
    }

    /** ISO-8601 UTC 字符串，供客户端解析考试截止时间等精确时间。 */
    public static String toIso(LocalDateTime utc) {
        return utc == null ? null : utc.format(ISO);
    }

    /** 相对时间文本：刚刚 / n 分钟前 / n 小时前 / 昨天 / n 天前 / M 月 d 日。 */
    public static String toRelativeText(LocalDateTime utc) {
        if (utc == null) {
            return "";
        }
        LocalDateTime display = toDisplay(utc);
        LocalDateTime now = toDisplay(utcNow());
        Duration duration = Duration.between(display, now);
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
        return display.format(MONTH_DAY);
    }

    /** 日期文本：M 月 d 日。 */
    public static String toDateText(LocalDateTime utc) {
        return utc == null ? "" : toDisplay(utc).format(MONTH_DAY);
    }

    /** 时刻文本：今天 20:00 / 明天 19:30 / M 月 d 日 HH:mm。 */
    public static String toScheduleText(LocalDateTime utc) {
        if (utc == null) {
            return "";
        }
        LocalDateTime display = toDisplay(utc);
        LocalDateTime now = toDisplay(utcNow());
        if (display.toLocalDate().equals(now.toLocalDate())) {
            return "今天 " + display.format(HOUR_MINUTE);
        }
        if (display.toLocalDate().equals(now.toLocalDate().plusDays(1))) {
            return "明天 " + display.format(HOUR_MINUTE);
        }
        return display.format(MONTH_DAY) + " " + display.format(HOUR_MINUTE);
    }

    /** 时间段文本：HH:mm - HH:mm。 */
    public static String toRangeText(LocalDateTime startUtc, LocalDateTime endUtc) {
        if (startUtc == null || endUtc == null) {
            return "";
        }
        return toDisplay(startUtc).format(HOUR_MINUTE) + " - "
                + toDisplay(endUtc).format(HOUR_MINUTE);
    }

    /** 日期键：yyyy-MM-dd（展示时区）。 */
    public static String toDateKey(LocalDateTime utc) {
        return toDisplay(utc).toLocalDate().toString();
    }

    /** 展示时区的日期（用于按天聚合）。 */
    public static java.time.LocalDate toDisplayDate(LocalDateTime utc) {
        return toDisplay(utc).toLocalDate();
    }

    private static LocalDateTime toDisplay(LocalDateTime utc) {
        return utc.atOffset(ZoneOffset.UTC).atZoneSameInstant(DISPLAY_ZONE).toLocalDateTime();
    }
}
