package com.example.managementplatform.enums;

import java.util.Arrays;
import java.util.Optional;

/** 账单状态。 */
public enum BillStatus {
    DRAFT("待提交"),
    PENDING("待审核"),
    APPROVED("已通过"),
    REJECTED("已驳回"),
    PAID("已支付"),
    VOIDED("已作废");

    private final String label;

    BillStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static Optional<BillStatus> fromCode(String code) {
        return Arrays.stream(values()).filter(item -> item.name().equals(code)).findFirst();
    }
}
