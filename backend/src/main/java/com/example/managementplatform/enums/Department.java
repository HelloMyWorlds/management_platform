package com.example.managementplatform.enums;

import java.util.Arrays;
import java.util.Optional;

/** 固定部门。 */
public enum Department {
    MARKET("市场部"),
    HR("人力"),
    ADMIN("行政"),
    RD("研发"),
    FINANCE("财务");

    private final String label;

    Department(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static Optional<Department> fromLabel(String label) {
        return Arrays.stream(values()).filter(item -> item.label.equals(label)).findFirst();
    }
}
