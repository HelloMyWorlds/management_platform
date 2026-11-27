package com.example.managementplatform.support;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** 业务时间统一使用上海时区。 */
public final class AppTimes {

    public static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    private AppTimes() {
    }

    public static LocalDateTime now() {
        return LocalDateTime.now(ZONE);
    }

    public static LocalDate today() {
        return LocalDate.now(ZONE);
    }
}
