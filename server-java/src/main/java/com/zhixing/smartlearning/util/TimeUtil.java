package com.zhixing.smartlearning.util;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

/**
 * 全库统一使用 UTC 时间，数据库字段为 DATETIME（无时区）。
 */
public final class TimeUtil {

    private TimeUtil() {
    }

    /** 当前 UTC 时间，截断到秒（与 MySQL DATETIME 精度一致）。 */
    public static LocalDateTime utcNow() {
        return LocalDateTime.now(ZoneOffset.UTC).withNano(0);
    }
}
