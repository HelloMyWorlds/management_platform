package com.example.managementplatform.dto;

import java.math.BigDecimal;
import java.util.List;

/** 统计页数据。scope 为 mine 或 company。 */
public final class StatsModels {

    private StatsModels() {
    }

    public record MoneyCount(long count, BigDecimal amount, BigDecimal average) {
    }

    public record Comparison(boolean available, BigDecimal amountChange, BigDecimal countChange, String empty) {
    }

    public record TrendPoint(String month, String label, BigDecimal amount) {
    }

    public record DimensionItem(String name, BigDecimal amount, double share, long count) {
    }

    public record DimensionGroups(
            List<DimensionItem> type,
            List<DimensionItem> department,
            List<DimensionItem> status,
            List<DimensionItem> person) {
    }

    public record AgingBucket(String label, long count, BigDecimal amount) {
    }

    public record StatsView(
            String scope,
            String monthLabel,
            String title,
            BigDecimal totalAmount,
            long totalCount,
            String lede,
            MoneyCount pending,
            MoneyCount paid,
            MoneyCount rejected,
            MoneyCount inTransit,
            MoneyCount submitted,
            Comparison paidCompare,
            Comparison transitCompare,
            Comparison submittedCompare,
            Comparison rejectedCompare,
            List<TrendPoint> trend,
            DimensionGroups dimensions,
            List<AgingBucket> aging,
            List<DimensionItem> payments,
            MoneyCount substitute) {
    }
}
