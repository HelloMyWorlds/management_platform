package com.example.managementplatform.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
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

    public StatsView current(String month, String scope) {
        boolean company = companyScope(scope);
        long userId = StpUtil.getLoginIdAsLong();
        YearMonth current = monthOf(month);
        List<Bill> submitted = loadSubmitted(current.minusMonths(5), current, company ? null : userId);
        List<Bill> monthBills = submitted.stream()
                .filter(bill -> YearMonth.from(bill.getOccurredOn()).equals(current))
                .toList();
        BigDecimal total = sum(monthBills);
        String monthLabel = MONTHS[current.getMonthValue()] + "月";
        String title = company ? monthLabel + "报销" : applicantName(userId) + "的" + monthLabel;
        DimensionGroups dimensions = company
                ? new DimensionGroups(
                        group(monthBills, Bill::getExpenseType, total),
                        group(monthBills, Bill::getDepartment, total),
                        group(monthBills, bill -> BillStatus.fromCode(bill.getStatus()).map(BillStatus::label).orElse(bill.getStatus()), total),
                        group(monthBills, Bill::getApplicantName, total))
                : null;
        return new StatsView(company ? "company" : "mine", monthLabel, title, total, monthBills.size(),
                (company ? companyLede(monthBills) : personalLede(monthBills)) + " 按费用发生月份汇总，合计不含待提交。",
                countOf(monthBills, BillStatus.PENDING), countOf(monthBills, BillStatus.PAID),
                countOf(monthBills, BillStatus.REJECTED), trend(current, submitted), dimensions);
    }

    public byte[] export(String month, String scope) {
        boolean company = companyScope(scope);
        long userId = StpUtil.getLoginIdAsLong();
        YearMonth current = monthOf(month);
        List<Bill> bills = loadSubmitted(current, current, company ? null : userId);
        StringBuilder csv = new StringBuilder("\uFEFF单号,标题,报销人,部门,类型,金额,状态,发生日期\n");
        for (Bill bill : bills) {
            csv.append(csvCell(bill.getBillNo())).append(',')
                    .append(csvCell(bill.getTitle())).append(',')
                    .append(csvCell(bill.getApplicantName())).append(',')
                    .append(csvCell(bill.getDepartment())).append(',')
                    .append(csvCell(bill.getExpenseType())).append(',')
                    .append(bill.getAmount().toPlainString()).append(',')
                    .append(csvCell(BillStatus.fromCode(bill.getStatus()).map(BillStatus::label).orElse(bill.getStatus()))).append(',')
                    .append(bill.getOccurredOn())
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
    private List<Bill> loadSubmitted(YearMonth from, YearMonth to, Long userId) {
        LocalDate start = from.atDay(1);
        LocalDate end = to.atEndOfMonth();
        LambdaQueryWrapper<Bill> query = new LambdaQueryWrapper<Bill>()
                .ge(Bill::getOccurredOn, start)
                .le(Bill::getOccurredOn, end)
                .ne(Bill::getStatus, BillStatus.DRAFT.name())
                .orderByDesc(Bill::getOccurredOn)
                .orderByDesc(Bill::getId);
        if (userId != null) {
            query.eq(Bill::getUserId, userId);
        }
        return billMapper.selectList(query);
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
        for (Bill bill : bills) {
            String name = key.apply(bill);
            if (name == null || name.isBlank()) {
                continue;
            }
            sums.merge(name, bill.getAmount(), BigDecimal::add);
        }
        return sums.entrySet().stream()
                .filter(entry -> entry.getValue().signum() > 0)
                .sorted(Map.Entry.comparingByValue(Comparator.reverseOrder()))
                .map(entry -> new DimensionItem(entry.getKey(), entry.getValue(), share(entry.getValue(), total)))
                .toList();
    }

    private double share(BigDecimal amount, BigDecimal total) {
        if (total.signum() == 0) {
            return 0;
        }
        return amount.multiply(BigDecimal.valueOf(100)).divide(total, 1, RoundingMode.HALF_UP).doubleValue();
    }

    private MoneyCount countOf(List<Bill> bills, BillStatus status) {
        List<Bill> matched = bills.stream().filter(bill -> status.name().equals(bill.getStatus())).toList();
        return new MoneyCount(matched.size(), sum(matched));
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
