package com.example.managementplatform.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.managementplatform.entity.ApprovalRule;
import com.example.managementplatform.entity.Bill;
import com.example.managementplatform.entity.BillApproval;
import com.example.managementplatform.entity.UserAccount;
import com.example.managementplatform.exception.BusinessException;
import com.example.managementplatform.mapper.ApprovalRuleMapper;
import com.example.managementplatform.mapper.BillApprovalMapper;
import com.example.managementplatform.support.AppTimes;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Service;

/** 按部门和金额决定审批级数，并记录每一级通过。 */
@Service
public class ApprovalService {

    private final ApprovalRuleMapper ruleMapper;
    private final BillApprovalMapper approvalMapper;

    public ApprovalService(ApprovalRuleMapper ruleMapper, BillApprovalMapper approvalMapper) {
        this.ruleMapper = ruleMapper;
        this.approvalMapper = approvalMapper;
    }

    public int requiredLevels(Bill bill) {
        List<ApprovalRule> rules = ruleMapper.selectList(new LambdaQueryWrapper<ApprovalRule>().orderByDesc(ApprovalRule::getMinAmount));
        int levels = 1;
        for (ApprovalRule rule : rules) {
            boolean departmentOk = rule.getDepartment() == null || rule.getDepartment().isBlank()
                    || rule.getDepartment().equals(bill.getDepartment());
            boolean amountOk = bill.getAmount().compareTo(rule.getMinAmount() == null ? BigDecimal.ZERO : rule.getMinAmount()) >= 0;
            if (departmentOk && amountOk) {
                levels = Math.max(levels, rule.getLevels() == null ? 1 : rule.getLevels());
            }
        }
        return Math.min(Math.max(levels, 1), 2);
    }

    public void record(Bill bill, int level, UserAccount reviewer) {
        boolean repeated = approvalMapper.selectCount(new LambdaQueryWrapper<BillApproval>()
                .eq(BillApproval::getBillId, bill.getId())
                .eq(BillApproval::getReviewerId, reviewer.getId())) > 0;
        if (repeated) {
            throw new BusinessException("你已经审批过这张账单");
        }
        BillApproval row = new BillApproval();
        row.setBillId(bill.getId());
        row.setLevelNo(level);
        row.setReviewerId(reviewer.getId());
        row.setReviewerName(reviewer.getName());
        row.setCreatedAt(AppTimes.now());
        approvalMapper.insert(row);
    }

    public List<ApprovalRule> list() {
        return ruleMapper.selectList(new LambdaQueryWrapper<ApprovalRule>().orderByAsc(ApprovalRule::getId));
    }

    public ApprovalRule save(Long id, String department, BigDecimal minAmount, int levels) {
        if (levels < 1 || levels > 2) {
            throw new BusinessException("审批级数只能是 1 或 2");
        }
        if (minAmount == null || minAmount.signum() < 0) {
            throw new BusinessException("金额下限不能小于 0");
        }
        ApprovalRule rule = id == null ? new ApprovalRule() : ruleMapper.selectById(id);
        if (id != null && rule == null) {
            throw new BusinessException("审批规则不存在");
        }
        rule.setDepartment(department == null || department.isBlank() ? null : department);
        rule.setMinAmount(minAmount);
        rule.setLevels(levels);
        if (id == null) {
            rule.setCreatedAt(AppTimes.now());
            ruleMapper.insert(rule);
        } else {
            ruleMapper.updateById(rule);
        }
        return rule;
    }

    public void delete(Long id) {
        ruleMapper.deleteById(id);
    }
}
