package com.example.managementplatform.enums;

import java.util.Arrays;
import java.util.Optional;

/** 支付方式。 */
public enum PaymentMethod {
    SELF("个人垫付"),
    CORP("对公支付");

    private final String label;

    PaymentMethod(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static Optional<PaymentMethod> fromLabel(String label) {
        return Arrays.stream(values()).filter(item -> item.label.equals(label)).findFirst();
    }
}
