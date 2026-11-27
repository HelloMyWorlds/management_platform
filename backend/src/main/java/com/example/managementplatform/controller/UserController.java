package com.example.managementplatform.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.example.managementplatform.bean.BaseResp;
import com.example.managementplatform.dto.AuthModels.UserRoleRequest;
import com.example.managementplatform.dto.AuthModels.UserList;
import com.example.managementplatform.dto.AuthModels.UserStatusRequest;
import com.example.managementplatform.service.UserAdminService;
import javax.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 用户列表、角色分配和账号状态。 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserAdminService userAdminService;

    public UserController(UserAdminService userAdminService) {
        this.userAdminService = userAdminService;
    }

    @GetMapping
    @SaCheckPermission("users")
    public BaseResp<UserList> list() {
        return BaseResp.success(userAdminService.list());
    }

    @PutMapping("/{id}/status")
    @SaCheckPermission("users")
    public BaseResp<Void> updateStatus(@PathVariable Long id, @Valid @RequestBody UserStatusRequest request) {
        userAdminService.updateStatus(id, request.enabled());
        return BaseResp.success(null);
    }

    @PutMapping("/{id}/role")
    @SaCheckPermission("users")
    public BaseResp<Void> assignRole(@PathVariable Long id, @Valid @RequestBody UserRoleRequest request) {
        userAdminService.assignRole(id, request.roleId(), request.confirmSelf());
        return BaseResp.success(null);
    }
}
