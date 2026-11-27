package com.example.managementplatform.dto;

import java.util.List;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

/** 登录、注册和用户资料。 */
public final class AuthModels {

    private AuthModels() {
    }

    public record LoginRequest(
            @NotBlank(message = "请填写账号") @Size(max = 32, message = "账号不能超过 32 个字") String account,
            @NotBlank(message = "请填写密码") String password) {
    }

    public record RegisterRequest(
            @NotBlank(message = "请填写姓名") @Size(max = 20, message = "姓名不能超过 20 个字") String name,
            @NotBlank(message = "请选择部门") String department,
            @NotBlank(message = "请填写账号") @Size(max = 32, message = "账号不能超过 32 个字") String account,
            @NotBlank(message = "请填写密码") @Size(min = 8, max = 64, message = "密码至少 8 位") String password) {
    }

    public record UserProfile(
            Long id,
            String account,
            String name,
            String department,
            Long roleId,
            String roleName,
            List<String> permissions) {
    }

    public record LoginResult(String token, UserProfile user) {
    }

    /** enabled 为 false 时账号已停用。 */
    public record UserRow(Long id, String account, String name, String department, Long roleId,
            java.time.LocalDateTime createdAt, Boolean enabled) {
    }

    public record RoleName(Long id, String name) {
    }

    public record UserList(List<UserRow> users, List<RoleName> roles) {
    }

    public record UserStatusRequest(@NotNull(message = "请指定账号是否启用") Boolean enabled) {
    }

    public record UserRoleRequest(@NotNull(message = "请选择角色") Long roleId, boolean confirmSelf) {
    }
}
