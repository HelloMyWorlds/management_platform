package com.example.managementplatform.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Digits;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

/** 账单和附件。 */
public final class BillModels {

    private BillModels() {
    }

    public record BillRequest(
            @NotBlank(message = "请填写标题") @Size(max = 40, message = "标题不能超过 40 个字") String title,
            @NotBlank(message = "请选择费用类型") String expenseType,
            @NotNull(message = "请填写发生日期") LocalDate occurredOn,
            @NotNull(message = "请填写金额") @DecimalMin(value = "0.01", message = "金额至少为 0.01 元")
            @Digits(integer = 10, fraction = 2, message = "金额最多保留两位小数") BigDecimal amount,
            @NotBlank(message = "请选择支付方式") String paymentMethod,
            @NotBlank(message = "请填写事由") @Size(max = 200, message = "事由不能超过 200 个字") String reason,
            @Size(max = 200, message = "超标说明不能超过 200 个字") String overageNote,
            @Size(max = 40, message = "发票号码不能超过 40 个字") String invoiceNo,
            @DecimalMin(value = "0.01", message = "替票费用至少为 0.01 元")
            @Digits(integer = 10, fraction = 2, message = "替票费用最多保留两位小数") BigDecimal substituteAmount,
            boolean submit) {
    }

    public record RejectRequest(@Size(max = 200, message = "驳回说明不能超过 200 个字") String reason) {
    }

    public record AttachmentView(Long id, String originalName, long sizeBytes, String invoiceNo) {
    }

    public record BillView(
            Long id,
            Long userId,
            String billNo,
            String title,
            String applicantName,
            String department,
            String expenseType,
            LocalDate occurredOn,
            BigDecimal amount,
            String paymentMethod,
            String reason,
            String status,
            String statusLabel,
            String rejectReason,
            LocalDateTime submittedAt,
            LocalDateTime reviewedAt,
            String reviewerName,
            LocalDateTime paidAt,
            String payerName,
            String overageNote,
            Integer approvalLevel,
            String invoiceNo,
            BigDecimal substituteAmount,
            List<AttachmentView> attachments) {
    }

    public record BillPage(long totalCount, BigDecimal totalAmount, List<BillView> items) {
    }
}
