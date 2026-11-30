package com.example.managementplatform.enums;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/** 侧栏栏目权限。 */
public enum NavPermission {
    STATS("stats", "统计"),
    BILLS("bills", "我的账单"),
    REVIEW("review", "审核"),
    ENTRY("entry", "录入"),
    USERS("users", "用户"),
    ROLES("roles", "权限"),
    PAY("pay", "支付");

    private final String code;
    private final String label;

    NavPermission(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String code() {
        return code;
    }

    public String label() {
        return label;
    }

    public static List<String> codes() {
        return Arrays.stream(values()).map(NavPermission::code).toList();
    }

    public static Optional<NavPermission> fromCode(String code) {
        return Arrays.stream(values()).filter(item -> item.code.equals(code)).findFirst();
    }
}
