package com.example.managementplatform.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.managementplatform.dto.StatsModels.AgingBucket;
import com.example.managementplatform.dto.StatsModels.Comparison;
import com.example.managementplatform.dto.StatsModels.DimensionGroups;
import com.example.managementplatform.dto.StatsModels.DimensionItem;
import com.example.managementplatform.dto.StatsModels.MoneyCount;
import com.example.managementplatform.dto.StatsModels.StatsView;
import com.example.managementplatform.dto.StatsModels.TrendPoint;
import com.example.managementplatform.entity.Bill;
import com.example.managementplatform.entity.UserAccount;
import com.example.managementplatform.enums.BillStatus;
import com.example.managementplatform.enums.NavPermission;
import com.example.managementplatform.exception.BusinessException;
import com.example.managementplatform.mapper.BillMapper;
import com.example.managementplatform.mapper.UserMapper;
import com.example.managementplatform.support.AppTimes;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/** 按所选范围汇总本人或全员的报销。 */
@Service
public class StatsService {

    private static final String[] MONTHS = {
        "", "一", "二", "三", "四", "五", "六", "七", "八", "九", "十", "十一", "十二"
    };

    private final BillMapper billMapper;
    private final UserMapper userMapper;

    public StatsService(BillMapper billMapper, UserMapper userMapper) {
        this.billMapper = billMapper;
        this.userMapper = userMapper;
    }

    public StatsView current(String month, String scope, String from, String to) {
        boolean company = companyScope(scope);
        long userId = StpUtil.getLoginIdAsLong();
        Long owner = company ? null : userId;
        Period period = periodOf(month, from, to);
        List<Bill> history = loadRange(period.anchor().minusMonths(5).atDay(1), period.end(), owner);
        List<Bill> monthBills = history.stream()
                .filter(bill -> !bill.getOccurredOn().isBefore(period.start()) && !bill.getOccurredOn().isAfter(period.end()))
                .toList();
        boolean singleMonth = period.start().equals(period.anchor().atDay(1)) && period.end().equals(period.anchor().atEndOfMonth());
        List<Bill> previousBills = List.of();
        boolean previousAny = false;
        if (singleMonth) {
            YearMonth previous = period.anchor().minusMonths(1);
            previousBills = loadRange(previous.atDay(1), previous.atEndOfMonth(), owner);
            previousAny = !previousBills.isEmpty();
        }
        BigDecimal total = sum(monthBills);
        String monthLabel = singleMonth ? MONTHS[period.anchor().getMonthValue()] + "月" : period.start() + " 至 " + period.end();
        String title = company ? monthLabel + "报销" : applicantName(userId) + "的" + monthLabel;
        MoneyCount paid = countOf(monthBills, BillStatus.PAID);
        MoneyCount pending = countOf(monthBills, BillStatus.PENDING);
        MoneyCount approved = countOf(monthBills, BillStatus.APPROVED);
        MoneyCount rejected = countOf(monthBills, BillStatus.REJECTED);
        MoneyCount inTransit = money(monthBills.stream()
                .filter(bill -> BillStatus.PENDING.name().equals(bill.getStatus()) || BillStatus.APPROVED.name().equals(bill.getStatus()))
                .toList());
        MoneyCount submitted = money(monthBills);
        DimensionGroups dimensions = new DimensionGroups(
                group(monthBills, Bill::getExpenseType, total),
                company ? group(monthBills, Bill::getDepartment, total) : List.of(),
                group(monthBills, bill -> BillStatus.fromCode(bill.getStatus()).map(BillStatus::label).orElse(bill.getStatus()), total),
                company ? group(monthBills, Bill::getApplicantName, total) : List.of());
        String lede = (company ? companyLede(monthBills) : personalLede(monthBills))
                + " 已入账只计已支付。已提交合计含在途和已驳回，不含待提交和已作废。替票费用单独合计，不并入实际费用。按费用发生日汇总。";
        return new StatsView(company ? "company" : "mine", monthLabel, title, total, monthBills.size(), lede,
                pending, paid, rejected, inTransit, submitted,
                compare(paid, countOf(previousBills, BillStatus.PAID), previousAny && singleMonth),
                compare(inTransit, money(previousBills.stream().filter(bill -> BillStatus.PENDING.name().equals(bill.getStatus())
                        || BillStatus.APPROVED.name().equals(bill.getStatus())).toList()), previousAny && singleMonth),
                compare(submitted, money(previousBills), previousAny && singleMonth),
                compare(rejected, countOf(previousBills, BillStatus.REJECTED), previousAny && singleMonth),
                trend(period.anchor(), history), dimensions,
                company ? aging(monthBills) : List.of(),
                company ? group(monthBills, Bill::getPaymentMethod, total) : List.of(),
                substituteOf(monthBills));
    }

    public byte[] export(String month, String scope, String from, String to) {
        boolean company = companyScope(scope);
        long userId = StpUtil.getLoginIdAsLong();
        Period period = periodOf(month, from, to);
        List<Bill> bills = loadRange(period.start(), period.end(), company ? null : userId);
        StringBuilder csv = new StringBuilder("\uFEFF单号,报销人,部门,类型,实际费用,替票费用,发票号码,发生日,状态,审核人,审核时间,支付人,支付时间,支付方式\n");
        for (Bill bill : bills) {
            csv.append(csvCell(bill.getBillNo())).append(',')
                    .append(csvCell(bill.getApplicantName())).append(',')
                    .append(csvCell(bill.getDepartment())).append(',')
                    .append(csvCell(bill.getExpenseType())).append(',')
                    .append(bill.getAmount().toPlainString()).append(',')
                    .append(bill.getSubstituteAmount() == null ? "" : bill.getSubstituteAmount().toPlainString()).append(',')
                    .append(csvCell(bill.getInvoiceNo())).append(',')
                    .append(bill.getOccurredOn()).append(',')
                    .append(csvCell(BillStatus.fromCode(bill.getStatus()).map(BillStatus::label).orElse(bill.getStatus()))).append(',')
                    .append(csvCell(bill.getReviewerName())).append(',')
                    .append(bill.getReviewedAt() == null ? "" : bill.getReviewedAt().toString()).append(',')
                    .append(csvCell(bill.getPayerName())).append(',')
                    .append(bill.getPaidAt() == null ? "" : bill.getPaidAt().toString()).append(',')
                    .append(csvCell(bill.getPaymentMethod()))
                    .append('\n');
        }
        return csv.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    /** 本人统计仅取登录账号，全员统计需审核权限。未传范围时兼容旧调用。 */
    private boolean companyScope(String scope) {
        if (scope == null) {
            return StpUtil.hasPermission(NavPermission.REVIEW.code());
        }
        return switch (scope) {
            case "mine" -> false;
            case "company" -> {
                StpUtil.checkPermission(NavPermission.REVIEW.code());
                yield true;
            }
            default -> throw new BusinessException("统计范围不正确");
        };
    }

    private YearMonth monthOf(String month) {
        if (month == null || month.isBlank()) {
            return YearMonth.from(AppTimes.today());
        }
        try {
            return YearMonth.parse(month);
        } catch (java.time.format.DateTimeParseException ex) {
            throw new BusinessException("月份不正确");
        }
    }

    private String csvCell(String value) {
        String text = value == null ? "" : value;
        // 用户填写的文本在表格软件中按文字打开，避免被当成公式。
        if (text.startsWith("\t") || text.startsWith("\r") || text.startsWith("\n")
                || text.stripLeading().matches("(?s)^[=+@-].*")) {
            text = "'" + text;
        }
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }

    /** 汇总和趋势均按费用发生日期归月，只统计已提交的账单。 */
    private List<Bill> loadRange(LocalDate start, LocalDate end, Long userId) {
        LambdaQueryWrapper<Bill> query = new LambdaQueryWrapper<Bill>()
                .ge(Bill::getOccurredOn, start)
                .le(Bill::getOccurredOn, end)
                .ne(Bill::getStatus, BillStatus.DRAFT.name())
                .ne(Bill::getStatus, BillStatus.VOIDED.name())
                .orderByDesc(Bill::getOccurredOn)
                .orderByDesc(Bill::getId);
        if (userId != null) {
            query.eq(Bill::getUserId, userId);
        }
        return billMapper.selectList(query);
    }

    private record Period(LocalDate start, LocalDate end, YearMonth anchor) {
    }

    private Period periodOf(String month, String from, String to) {
        if (from != null && !from.isBlank() && to != null && !to.isBlank()) {
            LocalDate start = LocalDate.parse(from);
            LocalDate end = LocalDate.parse(to);
            if (start.isAfter(end)) {
                throw new BusinessException("开始日期不能晚于结束日期");
            }
            if (end.isAfter(AppTimes.today())) {
                throw new BusinessException("结束日期不能晚于今天");
            }
            return new Period(start, end, YearMonth.from(end));
        }
        YearMonth current = monthOf(month);
        if (current.isAfter(YearMonth.from(AppTimes.today()))) {
            throw new BusinessException("未来月份不可选");
        }
        return new Period(current.atDay(1), current.atEndOfMonth(), current);
    }

    private List<TrendPoint> trend(YearMonth current, List<Bill> submitted) {
        List<TrendPoint> points = new ArrayList<>();
        for (int offset = 5; offset >= 0; offset--) {
            YearMonth month = current.minusMonths(offset);
            BigDecimal amount = submitted.stream()
                    .filter(bill -> YearMonth.from(bill.getOccurredOn()).equals(month))
                    .map(Bill::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            points.add(new TrendPoint(month.toString(), month.getMonthValue() + "月", amount));
        }
        return points;
    }

    private String applicantName(long userId) {
        UserAccount user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(401, "请先登录");
        }
        return user.getName();
    }

    private String personalLede(List<Bill> bills) {
        if (bills.isEmpty()) {
            return "本月还没有账单。";
        }
        Set<String> types = bills.stream().map(Bill::getExpenseType).collect(Collectors.toCollection(LinkedHashSet::new));
        String head = types.size() == 1
                ? bills.size() + " 笔都是" + types.iterator().next() + "。"
                : bills.size() + " 笔。";
        String detail = describeCounts(bills);
        MoneyCount rejected = countOf(bills, BillStatus.REJECTED);
        return head + detail + (rejected.count() > 0
                ? " 合计含已驳回 " + plain(rejected.amount()) + " 元，供对账。"
                : "");
    }

    private String companyLede(List<Bill> bills) {
        if (bills.isEmpty()) {
            return "本月还没有账单。";
        }
        StringBuilder text = new StringBuilder(bills.size() + " 笔账单合计在此。");
        MoneyCount pending = countOf(bills, BillStatus.PENDING);
        MoneyCount rejected = countOf(bills, BillStatus.REJECTED);
        if (pending.count() > 0) {
            text.append("待审核 ").append(plain(pending.amount())).append(" 元");
            if (rejected.count() > 0) {
                text.append("，已驳回 ").append(plain(rejected.amount())).append(" 元仍留在合计里，方便核对。");
            } else {
                text.append("。");
            }
        } else if (rejected.count() > 0) {
            text.append("已驳回 ").append(plain(rejected.amount())).append(" 元仍留在合计里，方便核对。");
        }
        return text.toString();
    }

    private String describeCounts(List<Bill> bills) {
        List<String> parts = new ArrayList<>();
        for (BillStatus status : List.of(BillStatus.PENDING, BillStatus.APPROVED, BillStatus.REJECTED, BillStatus.PAID)) {
            long count = bills.stream().filter(bill -> status.name().equals(bill.getStatus())).count();
            if (count > 0) {
                parts.add(count + " 笔" + status.label());
            }
        }
        return parts.isEmpty() ? "" : String.join("，", parts) + "。";
    }

    private List<DimensionItem> group(List<Bill> bills, Function<Bill, String> key, BigDecimal total) {
        Map<String, BigDecimal> sums = new LinkedHashMap<>();
        Map<String, Long> counts = new LinkedHashMap<>();
        for (Bill bill : bills) {
            String name = key.apply(bill);
            if (name == null || name.isBlank()) {
                continue;
            }
            sums.merge(name, bill.getAmount(), BigDecimal::add);
            counts.merge(name, 1L, Long::sum);
        }
        return sums.entrySet().stream()
                .filter(entry -> entry.getValue().signum() > 0)
                .sorted(Map.Entry.comparingByValue(Comparator.reverseOrder()))
                .map(entry -> new DimensionItem(entry.getKey(), entry.getValue(), share(entry.getValue(), total), counts.get(entry.getKey())))
                .toList();
    }

    private double share(BigDecimal amount, BigDecimal total) {
        if (total.signum() == 0) {
            return 0;
        }
        return amount.multiply(BigDecimal.valueOf(100)).divide(total, 1, RoundingMode.HALF_UP).doubleValue();
    }

    private MoneyCount countOf(List<Bill> bills, BillStatus status) {
        return money(bills.stream().filter(bill -> status.name().equals(bill.getStatus())).toList());
    }

    private MoneyCount substituteOf(List<Bill> bills) {
        List<Bill> filled = bills.stream().filter(bill -> bill.getSubstituteAmount() != null).toList();
        BigDecimal amount = filled.stream().map(Bill::getSubstituteAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal average = filled.isEmpty() ? null : amount.divide(BigDecimal.valueOf(filled.size()), 2, RoundingMode.HALF_UP);
        return new MoneyCount(filled.size(), amount, average);
    }

    private MoneyCount money(List<Bill> bills) {
        BigDecimal amount = sum(bills);
        BigDecimal average = bills.isEmpty() ? null : amount.divide(BigDecimal.valueOf(bills.size()), 2, RoundingMode.HALF_UP);
        return new MoneyCount(bills.size(), amount, average);
    }

    private Comparison compare(MoneyCount current, MoneyCount previous, boolean previousAny) {
        if (!previousAny) {
            return new Comparison(false, null, null, "上月无已提交记录");
        }
        return new Comparison(true, rate(current.amount(), previous.amount()), rate(current.count(), previous.count()), null);
    }

    private BigDecimal rate(BigDecimal now, BigDecimal before) {
        if (before == null || before.signum() == 0) {
            return null;
        }
        return now.subtract(before).multiply(BigDecimal.valueOf(100)).divide(before, 1, RoundingMode.HALF_UP);
    }

    private BigDecimal rate(long now, long before) {
        if (before == 0) {
            return null;
        }
        return BigDecimal.valueOf(now - before).multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(before), 1, RoundingMode.HALF_UP);
    }

    private List<AgingBucket> aging(List<Bill> bills) {
        List<Bill> pending = bills.stream().filter(bill -> BillStatus.PENDING.name().equals(bill.getStatus()) && bill.getSubmittedAt() != null).toList();
        java.time.LocalDateTime now = AppTimes.now();
        List<Bill> over3 = pending.stream().filter(bill -> bill.getSubmittedAt().isBefore(now.minusDays(3))).toList();
        List<Bill> over7 = pending.stream().filter(bill -> bill.getSubmittedAt().isBefore(now.minusDays(7))).toList();
        return List.of(
                new AgingBucket("超过 3 天（含超过 7 天）", over3.size(), sum(over3)),
                new AgingBucket("超过 7 天", over7.size(), sum(over7)));
    }

    private BigDecimal sum(List<Bill> bills) {
        return bills.stream().map(Bill::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private String plain(BigDecimal amount) {
        DecimalFormat format = new DecimalFormat("#,##0.##");
        format.setRoundingMode(RoundingMode.HALF_UP);
        return format.format(amount);
    }
}
