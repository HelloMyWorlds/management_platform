package com.example.managementplatform.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.managementplatform.dto.BillModels.AttachmentView;
import com.example.managementplatform.dto.BillModels.BillPage;
import com.example.managementplatform.dto.BillModels.BillRequest;
import com.example.managementplatform.dto.BillModels.BillView;
import com.example.managementplatform.entity.Bill;
import com.example.managementplatform.entity.BillAttachment;
import com.example.managementplatform.entity.UserAccount;
import com.example.managementplatform.enums.BillStatus;
import com.example.managementplatform.enums.Department;
import com.example.managementplatform.enums.ExpenseType;
import com.example.managementplatform.enums.NavPermission;
import com.example.managementplatform.enums.PaymentMethod;
import com.example.managementplatform.exception.BusinessException;
import com.example.managementplatform.mapper.BillMapper;
import com.example.managementplatform.mapper.BillSeqMapper;
import com.example.managementplatform.mapper.UserMapper;
import com.example.managementplatform.support.AppTimes;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 账单录入、本人列表和审核流转。 */
@Service
public class BillService {

    private final BillMapper billMapper;
    private final BillSeqMapper billSeqMapper;
    private final UserMapper userMapper;
    private final AttachmentService attachmentService;
    private final ApprovalService approvalService;
    private final PolicyService policyService;
    private final NoticeService noticeService;

    public BillService(BillMapper billMapper, BillSeqMapper billSeqMapper, UserMapper userMapper,
            AttachmentService attachmentService, ApprovalService approvalService, PolicyService policyService,
            NoticeService noticeService) {
        this.billMapper = billMapper;
        this.billSeqMapper = billSeqMapper;
        this.userMapper = userMapper;
        this.attachmentService = attachmentService;
        this.approvalService = approvalService;
        this.policyService = policyService;
        this.noticeService = noticeService;
    }

    public BillPage mine(String month, String type, String status, String department, String keyword, String from, String to) {
        long userId = StpUtil.getLoginIdAsLong();
        LambdaQueryWrapper<Bill> query = new LambdaQueryWrapper<Bill>()
                .eq(Bill::getUserId, userId)
                .orderByDesc(Bill::getOccurredOn)
                .orderByDesc(Bill::getId);
        applyFilters(query, month, type, status, department, keyword, false, from, to);
        if (!BillStatus.VOIDED.name().equals(status)) {
            query.ne(Bill::getStatus, BillStatus.VOIDED.name());
        }
        List<Bill> bills = billMapper.selectList(query);
        BigDecimal total = bills.stream().map(Bill::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new BillPage(bills.size(), total, toViews(bills, true));
    }

    public List<BillView> review(String month, String type, String status, String department, String keyword, String from, String to) {
        StpUtil.checkPermissionOr(NavPermission.REVIEW.code(), NavPermission.PAY.code());
        LambdaQueryWrapper<Bill> query = new LambdaQueryWrapper<Bill>()
                .orderByDesc(Bill::getOccurredOn)
                .orderByDesc(Bill::getId);
        applyFilters(query, month, type, status, department, keyword, true, from, to);
        if (!present(status)) {
            query.ne(Bill::getStatus, BillStatus.DRAFT.name()).ne(Bill::getStatus, BillStatus.VOIDED.name());
        }
        if (!present(status)) {
            query.ne(Bill::getStatus, BillStatus.DRAFT.name());
        }
        List<Bill> bills = billMapper.selectList(query);
        return toViews(bills, true);
    }

    public BillView detail(Long id) {
        Bill bill = requireReadable(id);
        return toView(bill, attachmentService.listByBillIds(List.of(bill.getId())));
    }

    @Transactional
    public BillView create(BillRequest request) {
        UserAccount user = currentUser();
        LocalDateTime now = AppTimes.now();
        Bill bill = new Bill();
        applyContent(bill, request);
        bill.setBillNo(nextBillNo(now.getYear()));
        bill.setUserId(user.getId());
        bill.setApplicantName(user.getName());
        bill.setDepartment(user.getDepartment());
        bill.setStatus(request.submit() ? BillStatus.PENDING.name() : BillStatus.DRAFT.name());
        bill.setSubmittedAt(request.submit() ? now : null);
        bill.setCreatedAt(now);
        bill.setUpdatedAt(now);
        try {
            billMapper.insert(bill);
        } catch (DuplicateKeyException ex) {
            bill.setBillNo(nextBillNo(now.getYear()));
            billMapper.insert(bill);
        }
        if (request.submit()) {
            policyService.checkSubmit(bill);
            noticeService.notifyReviewers(bill);
        }
        return toView(bill, List.of());
    }

    @Transactional
    public BillView update(Long id, BillRequest request) {
        Bill bill = requireEditable(id);
        LocalDateTime now = AppTimes.now();
        applyContent(bill, request);
        LambdaUpdateWrapper<Bill> update = new LambdaUpdateWrapper<Bill>()
                .eq(Bill::getId, bill.getId())
                .set(Bill::getTitle, bill.getTitle())
                .set(Bill::getExpenseType, bill.getExpenseType())
                .set(Bill::getOccurredOn, bill.getOccurredOn())
                .set(Bill::getAmount, bill.getAmount())
                .set(Bill::getSubstituteAmount, bill.getSubstituteAmount())
                .set(Bill::getInvoiceNo, bill.getInvoiceNo())
                .set(Bill::getPaymentMethod, bill.getPaymentMethod())
                .set(Bill::getReason, bill.getReason())
                .set(Bill::getOverageNote, bill.getOverageNote())
                .set(Bill::getUpdatedAt, now);
        if (request.submit()) {
            policyService.checkSubmit(bill);
            update.set(Bill::getStatus, BillStatus.PENDING.name())
                    .set(Bill::getSubmittedAt, now)
                    .set(Bill::getRejectReason, null)
                    .set(Bill::getReviewedAt, null)
                    .set(Bill::getReviewedBy, null)
                    .set(Bill::getReviewerName, null)
                    .set(Bill::getApprovalLevel, 0);
        }
        billMapper.update(null, update);
        if (request.submit()) {
            noticeService.notifyReviewers(bill);
        }
        return detail(id);
    }

    @Transactional
    public void delete(Long id) {
        Bill bill = requireOwned(id);
        if (!BillStatus.DRAFT.name().equals(bill.getStatus())) {
            throw new BusinessException("只能删除待提交的账单");
        }
        attachmentService.deleteAll(id);
        billMapper.deleteById(id);
    }

    @Transactional
    public BillView submit(Long id) {
        Bill bill = requireOwned(id);
        if (!BillStatus.DRAFT.name().equals(bill.getStatus()) && !BillStatus.REJECTED.name().equals(bill.getStatus())) {
            throw new BusinessException("当前状态不能提交");
        }
        validateOccurredOn(bill.getOccurredOn());
        policyService.checkSubmit(bill);
        LocalDateTime now = AppTimes.now();
        billMapper.update(null, new LambdaUpdateWrapper<Bill>()
                .eq(Bill::getId, id)
                .set(Bill::getStatus, BillStatus.PENDING.name())
                .set(Bill::getSubmittedAt, now)
                .set(Bill::getRejectReason, null)
                .set(Bill::getReviewedAt, null)
                .set(Bill::getReviewedBy, null)
                .set(Bill::getReviewerName, null)
                .set(Bill::getApprovalLevel, 0)
                .set(Bill::getUpdatedAt, now));
        noticeService.notifyReviewers(bill);
        return detail(id);
    }

    @Transactional
    public BillView withdraw(Long id) {
        Bill bill = requireOwned(id);
        if (!BillStatus.PENDING.name().equals(bill.getStatus())) {
            throw new BusinessException("只有待审核的账单可以撤回");
        }
        billMapper.update(null, new LambdaUpdateWrapper<Bill>()
                .eq(Bill::getId, id)
                .set(Bill::getStatus, BillStatus.DRAFT.name())
                .set(Bill::getSubmittedAt, null)
                .set(Bill::getUpdatedAt, AppTimes.now()));
        return detail(id);
    }

    @Transactional
    public BillView approve(Long id) {
        Bill bill = requireStatus(id, BillStatus.PENDING, "只有待审核的账单可以通过");
        rejectSelfReview(bill);
        UserAccount actor = currentUser();
        int done = bill.getApprovalLevel() == null ? 0 : bill.getApprovalLevel();
        int next = done + 1;
        int required = approvalService.requiredLevels(bill);
        approvalService.record(bill, next, actor);
        LocalDateTime now = AppTimes.now();
        LambdaUpdateWrapper<Bill> update = new LambdaUpdateWrapper<Bill>()
                .eq(Bill::getId, id)
                .set(Bill::getApprovalLevel, next)
                .set(Bill::getUpdatedAt, now);
        if (next >= required) {
            update.set(Bill::getStatus, BillStatus.APPROVED.name())
                    .set(Bill::getReviewedAt, now)
                    .set(Bill::getReviewedBy, actor.getId())
                    .set(Bill::getReviewerName, actor.getName())
                    .set(Bill::getRejectReason, null);
            noticeService.finish(id, "SUBMIT");
            noticeService.notifySubmitter(bill, "APPROVE", bill.getBillNo() + " 已通过，等待支付");
            noticeService.notifySubmitter(bill, "PAY_READY", bill.getBillNo() + " 待支付");
        } else {
            noticeService.notifySubmitter(bill, "APPROVE", bill.getBillNo() + " 已通过第 " + next + " 级，等待下一级");
        }
        billMapper.update(null, update);
        return detail(id);
    }

    @Transactional
    public BillView reject(Long id, String reason) {
        Bill bill = requireStatus(id, BillStatus.PENDING, "只有待审核的账单可以驳回");
        rejectSelfReview(bill);
        String text = reason == null ? "" : reason.trim();
        if (text.isEmpty()) {
            throw new BusinessException("请填写驳回说明");
        }
        if (text.length() > 200) {
            throw new BusinessException("驳回说明不能超过 200 个字");
        }
        UserAccount actor = currentUser();
        LocalDateTime now = AppTimes.now();
        billMapper.update(null, new LambdaUpdateWrapper<Bill>()
                .eq(Bill::getId, id)
                .set(Bill::getStatus, BillStatus.REJECTED.name())
                .set(Bill::getRejectReason, text)
                .set(Bill::getReviewedAt, now)
                .set(Bill::getReviewedBy, actor.getId())
                .set(Bill::getReviewerName, actor.getName())
                .set(Bill::getUpdatedAt, now));
        noticeService.finish(id, "SUBMIT");
        noticeService.notifySubmitter(bill, "REJECT", bill.getBillNo() + " 已驳回");
        return detail(id);
    }

    @Transactional
    public BillView pay(Long id) {
        Bill bill = requireStatus(id, BillStatus.APPROVED, "只有已通过的账单可以标记已支付");
        if (bill.getUserId().equals(StpUtil.getLoginIdAsLong())) {
            throw new BusinessException(403, "不能支付自己的报销单，请交由其他有支付权限的人处理");
        }
        StpUtil.checkPermission(NavPermission.PAY.code());
        UserAccount actor = currentUser();
        LocalDateTime now = AppTimes.now();
        billMapper.update(null, new LambdaUpdateWrapper<Bill>()
                .eq(Bill::getId, id)
                .set(Bill::getStatus, BillStatus.PAID.name())
                .set(Bill::getPaidAt, now)
                .set(Bill::getPaidBy, actor.getId())
                .set(Bill::getPayerName, actor.getName())
                .set(Bill::getUpdatedAt, now));
        noticeService.finish(id, "PAY_READY");
        noticeService.notifySubmitter(bill, "PAID", bill.getBillNo() + " 已支付");
        return detail(id);
    }

    @Transactional
    public BillView voidBill(Long id) {
        Bill bill = requireBill(id, true);
        if (!BillStatus.REJECTED.name().equals(bill.getStatus())) {
            throw new BusinessException("只有已驳回的账单可以作废");
        }
        long userId = StpUtil.getLoginIdAsLong();
        if (!bill.getUserId().equals(userId) && !StpUtil.hasPermission(NavPermission.ROLES.code())) {
            throw new BusinessException(403, "只能作废自己的账单，或由管理员作废");
        }
        billMapper.update(null, new LambdaUpdateWrapper<Bill>()
                .eq(Bill::getId, id)
                .set(Bill::getStatus, BillStatus.VOIDED.name())
                .set(Bill::getUpdatedAt, AppTimes.now()));
        return detail(id);
    }

    public Bill requireEditable(Long id) {
        Bill bill = requireOwned(id);
        if (!BillStatus.DRAFT.name().equals(bill.getStatus()) && !BillStatus.REJECTED.name().equals(bill.getStatus())) {
            throw new BusinessException("当前状态不能修改");
        }
        return bill;
    }

    public Bill requireReadable(Long id) {
        Bill bill = requireBill(id, false);
        long userId = StpUtil.getLoginIdAsLong();
        if (bill.getUserId().equals(userId)) {
            return bill;
        }
        if (BillStatus.DRAFT.name().equals(bill.getStatus())
                || (!StpUtil.hasPermission(NavPermission.REVIEW.code()) && !StpUtil.hasPermission(NavPermission.PAY.code()))) {
            throw new BusinessException(403, "无权查看这张账单");
        }
        return bill;
    }

    private void rejectSelfReview(Bill bill) {
        if (bill.getUserId().equals(StpUtil.getLoginIdAsLong())) {
            throw new BusinessException(403, "不能审核自己的报销单，请交由其他有审核权限的人处理");
        }
    }

    private Bill requireOwned(Long id) {
        Bill bill = requireBill(id, true);
        if (!bill.getUserId().equals(StpUtil.getLoginIdAsLong())) {
            throw new BusinessException(403, "只能处理自己的账单");
        }
        return bill;
    }

    private Bill requireStatus(Long id, BillStatus status, String message) {
        Bill bill = requireBill(id, true);
        if (!status.name().equals(bill.getStatus())) {
            throw new BusinessException(message);
        }
        return bill;
    }

    private Bill requireBill(Long id, boolean forUpdate) {
        Bill bill = forUpdate ? billMapper.selectForUpdate(id) : billMapper.selectById(id);
        if (bill == null) {
            throw new BusinessException("账单不存在");
        }
        return bill;
    }

    private UserAccount currentUser() {
        UserAccount user = userMapper.selectById(StpUtil.getLoginIdAsLong());
        if (user == null) {
            throw new BusinessException(401, "请先登录");
        }
        return user;
    }

    private void applyContent(Bill bill, BillRequest request) {
        ExpenseType.fromLabel(request.expenseType()).orElseThrow(() -> new BusinessException("费用类型不正确"));
        PaymentMethod.fromLabel(request.paymentMethod()).orElseThrow(() -> new BusinessException("支付方式不正确"));
        String title = request.title().trim();
        String reason = request.reason().trim();
        if (title.isEmpty()) {
            throw new BusinessException("请填写标题");
        }
        if (reason.isEmpty()) {
            throw new BusinessException("请填写事由");
        }
        validateOccurredOn(request.occurredOn());
        bill.setTitle(title);
        bill.setExpenseType(request.expenseType());
        bill.setOccurredOn(request.occurredOn());
        bill.setAmount(request.amount().setScale(2, RoundingMode.HALF_UP));
        bill.setSubstituteAmount(request.substituteAmount() == null ? null : request.substituteAmount().setScale(2, RoundingMode.HALF_UP));
        bill.setPaymentMethod(request.paymentMethod());
        bill.setReason(reason);
        String overage = request.overageNote() == null ? "" : request.overageNote().trim();
        bill.setOverageNote(overage.isEmpty() ? null : overage);
        String invoiceNo = request.invoiceNo() == null ? "" : request.invoiceNo().trim();
        bill.setInvoiceNo(invoiceNo.isEmpty() ? null : invoiceNo);
    }

    private void validateOccurredOn(LocalDate occurredOn) {
        if (occurredOn.isAfter(AppTimes.today())) {
            throw new BusinessException("发生日期不能晚于今天");
        }
    }

    private String nextBillNo(int year) {
        Integer current = billSeqMapper.selectForUpdate(year);
        if (current == null) {
            try {
                billSeqMapper.insertYear(year);
                return formatBillNo(year, 1);
            } catch (DuplicateKeyException ex) {
                current = billSeqMapper.selectForUpdate(year);
            }
        }
        if (current == null) {
            throw new BusinessException("单号生成失败");
        }
        int next = current + 1;
        billSeqMapper.updateNext(year, next);
        return formatBillNo(year, next);
    }

    private String formatBillNo(int year, long seq) {
        return "BX-" + year + "-" + (seq < 1000 ? String.format("%03d", seq) : Long.toString(seq));
    }

    private YearMonth parseMonth(String month) {
        try {
            return YearMonth.parse(month);
        } catch (DateTimeParseException ex) {
            throw new BusinessException("月份不正确");
        }
    }

    private void applyFilters(LambdaQueryWrapper<Bill> query, String month, String type, String status,
            String department, String keyword, boolean review, String from, String to) {
        if (present(from) && present(to)) {
            try {
                query.ge(Bill::getOccurredOn, java.time.LocalDate.parse(from))
                        .le(Bill::getOccurredOn, java.time.LocalDate.parse(to));
            } catch (java.time.format.DateTimeParseException ex) {
                throw new BusinessException("日期不正确");
            }
        } else if (present(month)) {
            YearMonth yearMonth = parseMonth(month);
            query.ge(Bill::getOccurredOn, yearMonth.atDay(1)).le(Bill::getOccurredOn, yearMonth.atEndOfMonth());
        }
        if (present(type)) {
            ExpenseType.fromLabel(type).orElseThrow(() -> new BusinessException("费用类型不正确"));
            query.eq(Bill::getExpenseType, type);
        }
        if (present(status)) {
            BillStatus found = BillStatus.fromCode(status).orElseThrow(() -> new BusinessException("状态不正确"));
            if (review && found == BillStatus.DRAFT) {
                throw new BusinessException("审核列表不包含待提交的账单");
            }
            query.eq(Bill::getStatus, found.name());
        }
        if (present(department)) {
            Department.fromLabel(department).orElseThrow(() -> new BusinessException("部门不正确"));
            query.eq(Bill::getDepartment, department);
        }
        if (present(keyword)) {
            String text = keyword.trim();
            if (text.length() > 40) {
                throw new BusinessException("关键字不能超过 40 个字");
            }
            query.and(wrapper -> wrapper.like(Bill::getBillNo, text)
                    .or().like(Bill::getTitle, text)
                    .or().like(Bill::getReason, text)
                    .or().like(Bill::getApplicantName, text));
        }
    }

    private boolean present(String value) {
        return value != null && !value.isBlank() && !"全部".equals(value);
    }

    private List<BillView> toViews(List<Bill> bills, boolean withFiles) {
        Map<Long, List<BillAttachment>> files = withFiles
                ? attachmentService.groupByBill(bills.stream().map(Bill::getId).toList())
                : Map.of();
        Map<Long, String> names = historicalActorNames(bills);
        return bills.stream().map(bill -> toView(bill, files.getOrDefault(bill.getId(), List.of()), names)).toList();
    }

    private BillView toView(Bill bill, List<BillAttachment> files) {
        return toView(bill, files, historicalActorNames(List.of(bill)));
    }

    private BillView toView(Bill bill, List<BillAttachment> files, Map<Long, String> names) {
        String label = BillStatus.fromCode(bill.getStatus()).map(BillStatus::label).orElse(bill.getStatus());
        List<AttachmentView> attachments = files.stream().map(attachmentService::toView).toList();
        return new BillView(bill.getId(), bill.getUserId(), bill.getBillNo(), bill.getTitle(), bill.getApplicantName(),
                bill.getDepartment(), bill.getExpenseType(), bill.getOccurredOn(), bill.getAmount(),
                bill.getPaymentMethod(), bill.getReason(), bill.getStatus(), label, bill.getRejectReason(),
                bill.getSubmittedAt(), bill.getReviewedAt(), actorName(bill.getReviewerName(), bill.getReviewedBy(), names),
                bill.getPaidAt(), actorName(bill.getPayerName(), bill.getPaidBy(), names),
                bill.getOverageNote(), bill.getApprovalLevel() == null ? 0 : bill.getApprovalLevel(),
                bill.getInvoiceNo(), bill.getSubstituteAmount(), attachments);
    }

    /** 旧账单没有姓名快照时，按历史记录中的用户 ID 查询当前姓名。 */
    private Map<Long, String> historicalActorNames(List<Bill> bills) {
        var ids = new LinkedHashSet<Long>();
        for (Bill bill : bills) {
            if (bill.getReviewerName() == null && bill.getReviewedBy() != null) {
                ids.add(bill.getReviewedBy());
            }
            if (bill.getPayerName() == null && bill.getPaidBy() != null) {
                ids.add(bill.getPaidBy());
            }
        }
        return ids.isEmpty() ? Map.of() : userMapper.selectBatchIds(ids).stream()
                .collect(java.util.stream.Collectors.toMap(UserAccount::getId, UserAccount::getName));
    }

    private String actorName(String snapshot, Long userId, Map<Long, String> names) {
        return snapshot != null ? snapshot : userId == null ? null : names.get(userId);
    }
}
