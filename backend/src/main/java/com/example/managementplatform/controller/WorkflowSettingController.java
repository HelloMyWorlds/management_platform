package com.example.managementplatform.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.example.managementplatform.bean.BaseResp;
import com.example.managementplatform.entity.ApprovalRule;
import com.example.managementplatform.entity.ExpensePolicy;
import com.example.managementplatform.service.ApprovalService;
import com.example.managementplatform.service.PolicyService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 审批级数和费用政策，仅权限管理员可改。 */
@RestController
@RequestMapping("/api/settings")
public class WorkflowSettingController {

    private final ApprovalService approvalService;
    private final PolicyService policyService;

    public WorkflowSettingController(ApprovalService approvalService, PolicyService policyService) {
        this.approvalService = approvalService;
        this.policyService = policyService;
    }

    @GetMapping("/approval-rules")
    @SaCheckPermission("roles")
    public BaseResp<List<ApprovalRule>> rules() {
        return BaseResp.success(approvalService.list());
    }

    @PostMapping("/approval-rules")
    @SaCheckPermission("roles")
    public BaseResp<ApprovalRule> saveRule(@RequestBody Map<String, Object> body) {
        Long id = body.get("id") == null ? null : Long.valueOf(body.get("id").toString());
        String department = body.get("department") == null ? null : body.get("department").toString();
        BigDecimal minAmount = new BigDecimal(body.get("minAmount").toString());
        int levels = Integer.parseInt(body.get("levels").toString());
        return BaseResp.success(approvalService.save(id, department, minAmount, levels));
    }

    @DeleteMapping("/approval-rules/{id}")
    @SaCheckPermission("roles")
    public BaseResp<Void> deleteRule(@PathVariable Long id) {
        approvalService.delete(id);
        return BaseResp.success(null);
    }

    @GetMapping("/policies")
    @SaCheckPermission("roles")
    public BaseResp<List<ExpensePolicy>> policies() {
        return BaseResp.success(policyService.list());
    }

    @PostMapping("/policies")
    @SaCheckPermission("roles")
    public BaseResp<ExpensePolicy> savePolicy(@RequestBody ExpensePolicy policy) {
        return BaseResp.success(policyService.save(policy));
    }
}
