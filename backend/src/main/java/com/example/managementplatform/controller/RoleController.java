package com.example.managementplatform.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.example.managementplatform.bean.BaseResp;
import com.example.managementplatform.dto.RoleModels.RoleRequest;
import com.example.managementplatform.dto.RoleModels.RoleView;
import com.example.managementplatform.service.RoleService;
import java.util.List;
import java.util.Map;
import javax.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 角色增删改。 */
@RestController
@RequestMapping("/api/roles")
public class RoleController {

    private final RoleService roleService;

    public RoleController(RoleService roleService) {
        this.roleService = roleService;
    }

    @GetMapping
    @SaCheckPermission("roles")
    public BaseResp<List<RoleView>> list() {
        return BaseResp.success(roleService.list());
    }

    @PostMapping
    @SaCheckPermission("roles")
    public BaseResp<RoleView> create(@Valid @RequestBody RoleRequest request) {
        return BaseResp.success(roleService.create(request));
    }

    @PutMapping("/{id}")
    @SaCheckPermission("roles")
    public BaseResp<RoleView> update(@PathVariable Long id, @Valid @RequestBody RoleRequest request) {
        return BaseResp.success(roleService.update(id, request));
    }

    @GetMapping("/{id}/users")
    @SaCheckPermission("roles")
    public BaseResp<List<String>> members(@PathVariable Long id) {
        return BaseResp.success(roleService.memberLabels(id));
    }

    @DeleteMapping("/{id}")
    @SaCheckPermission("roles")
    public BaseResp<Map<String, String>> delete(@PathVariable Long id) {
        return BaseResp.success(Map.of("fallbackName", roleService.delete(id)));
    }
}
