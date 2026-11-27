package com.example.managementplatform.dto;

import java.util.List;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

/** 角色和栏目权限。 */
public final class RoleModels {

    private RoleModels() {
    }

    public record RoleRequest(
            @NotBlank(message = "角色名称不能为空") @Size(max = 12, message = "角色名称不能超过 12 个字") String name,
            @NotNull(message = "请提交栏目权限") List<@NotBlank String> permissions) {
    }

    public record RoleView(Long id, String name, List<String> permissions) {
    }
}
