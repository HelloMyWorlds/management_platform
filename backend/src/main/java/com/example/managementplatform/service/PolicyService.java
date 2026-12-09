package com.example.managementplatform.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.managementplatform.entity.Bill;
import com.example.managementplatform.entity.BillAttachment;
import com.example.managementplatform.entity.ExpensePolicy;
import com.example.managementplatform.enums.BillStatus;
import com.example.managementplatform.exception.BusinessException;
import com.example.managementplatform.mapper.BillAttachmentMapper;
import com.example.managementplatform.mapper.BillMapper;
import com.example.managementplatform.mapper.ExpensePolicyMapper;
import com.example.managementplatform.support.AppTimes;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;

/** 提交前检查发票、查重和费用类型限额。 */
@Service
public class PolicyService {

    private final ExpensePolicyMapper policyMapper;
    private final BillAttachmentMapper attachmentMapper;
    private final BillMapper billMapper;

    public PolicyService(ExpensePolicyMapper policyMapper, BillAttachmentMapper attachmentMapper, BillMapper billMapper) {
        this.policyMapper = policyMapper;
        this.attachmentMapper = attachmentMapper;
        this.billMapper = billMapper;
    }

    public void checkSubmit(Bill bill) {
        List<BillAttachment> files = attachmentMapper.selectList(new LambdaQueryWrapper<BillAttachment>()
                .eq(BillAttachment::getBillId, bill.getId()));
        ExpensePolicy policy = policyMapper.selectOne(new LambdaQueryWrapper<ExpensePolicy>()
                .eq(ExpensePolicy::getExpenseType, bill.getExpenseType())
                .last("LIMIT 1"));
        boolean requireFile = policy != null && policy.getRequireAttachment() != null && policy.getRequireAttachment() == 1;
        if (files.isEmpty()) {
            throw new BusinessException(requireFile ? "该费用类型提交前必须上传附件" : "提交前请先上传发票或收据");
        }
        Set<String> numbers = new HashSet<>();
        String primary = bill.getInvoiceNo() == null ? "" : bill.getInvoiceNo().trim();
        if (primary.isEmpty()) {
            throw new BusinessException("提交前请填写发票号码");
        }
        numbers.add(primary);
        rejectReusedInvoice(primary, bill);
        for (BillAttachment file : files) {
            String number = file.getInvoiceNo() == null ? "" : file.getInvoiceNo().trim();
            if (number.isEmpty() || number.equals(primary)) {
                continue;
            }
            if (!numbers.add(number)) {
                throw new BusinessException("同一张账单里的发票号码不能重复");
            }
            rejectReusedInvoice(number, bill);
        }
        if (policy == null) {
            return;
        }
        boolean over = false;
        if (policy.getSingleLimit() != null && bill.getAmount().compareTo(policy.getSingleLimit()) > 0) {
            over = true;
        }
        if (policy.getMonthlyLimit() != null) {
            LocalDate start = bill.getOccurredOn().withDayOfMonth(1);
            LocalDate end = start.plusMonths(1).minusDays(1);
            BigDecimal used = billMapper.selectList(new LambdaQueryWrapper<Bill>()
                    .eq(Bill::getUserId, bill.getUserId())
                    .eq(Bill::getExpenseType, bill.getExpenseType())
                    .ne(Bill::getId, bill.getId())
                    .notIn(Bill::getStatus, List.of(BillStatus.DRAFT.name(), BillStatus.VOIDED.name()))
                    .ge(Bill::getOccurredOn, start)
                    .le(Bill::getOccurredOn, end)).stream()
                    .map(Bill::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (used.add(bill.getAmount()).compareTo(policy.getMonthlyLimit()) > 0) {
                over = true;
            }
        }
        if (over && (bill.getOverageNote() == null || bill.getOverageNote().isBlank())) {
            throw new BusinessException("超过该类型限额，请填写超标说明后再提交");
        }
    }

    private void rejectReusedInvoice(String number, Bill bill) {
        List<Bill> sameBills = billMapper.selectList(new LambdaQueryWrapper<Bill>()
                .eq(Bill::getInvoiceNo, number)
                .ne(Bill::getId, bill.getId())
                .notIn(Bill::getStatus, List.of(BillStatus.DRAFT.name(), BillStatus.VOIDED.name())));
        if (!sameBills.isEmpty()) {
            throw new BusinessException("发票号码 " + number + " 已在其他有效报销单中使用");
        }
        List<BillAttachment> sameFiles = attachmentMapper.selectList(new LambdaQueryWrapper<BillAttachment>()
                .eq(BillAttachment::getInvoiceNo, number));
        for (BillAttachment otherFile : sameFiles) {
            if (otherFile.getBillId().equals(bill.getId())) {
                continue;
            }
            Bill other = billMapper.selectById(otherFile.getBillId());
            if (other != null && !BillStatus.DRAFT.name().equals(other.getStatus())
                    && !BillStatus.VOIDED.name().equals(other.getStatus())) {
                throw new BusinessException("发票号码 " + number + " 已在其他有效报销单中使用");
            }
        }
    }

    public List<ExpensePolicy> list() {
        return policyMapper.selectList(new LambdaQueryWrapper<ExpensePolicy>().orderByAsc(ExpensePolicy::getId));
    }

    public ExpensePolicy save(ExpensePolicy incoming) {
        ExpensePolicy existing = policyMapper.selectOne(new LambdaQueryWrapper<ExpensePolicy>()
                .eq(ExpensePolicy::getExpenseType, incoming.getExpenseType())
                .last("LIMIT 1"));
        if (existing == null) {
            incoming.setId(null);
            incoming.setCreatedAt(AppTimes.now());
            policyMapper.insert(incoming);
            return incoming;
        }
        existing.setSingleLimit(incoming.getSingleLimit());
        existing.setMonthlyLimit(incoming.getMonthlyLimit());
        existing.setRequireAttachment(incoming.getRequireAttachment());
        policyMapper.updateById(existing);
        return existing;
    }
}
