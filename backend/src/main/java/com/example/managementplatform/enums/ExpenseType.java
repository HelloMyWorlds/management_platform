package com.example.managementplatform.enums;

import java.util.Arrays;
import java.util.Optional;

/** 费用类型。 */
public enum ExpenseType {
    TRAVEL("差旅"),
    MEAL("餐饮"),
    OFFICE("办公"),
    TRANSIT("交通"),
    OTHER("其他");

    private final String label;

    ExpenseType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static Optional<ExpenseType> fromLabel(String label) {
        return Arrays.stream(values()).filter(item -> item.label.equals(label)).findFirst();
    }
}
