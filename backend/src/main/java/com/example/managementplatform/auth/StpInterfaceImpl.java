package com.example.managementplatform.auth;

import cn.dev33.satoken.stp.StpInterface;
import com.example.managementplatform.entity.Role;
import com.example.managementplatform.entity.UserAccount;
import com.example.managementplatform.mapper.RoleMapper;
import com.example.managementplatform.mapper.RolePermissionMapper;
import com.example.managementplatform.mapper.UserMapper;
import java.util.List;
import org.springframework.stereotype.Component;

/** 从数据库读取 Sa-Token 需要的角色和栏目权限。 */
@Component
public class StpInterfaceImpl implements StpInterface {

    private final UserMapper userMapper;
    private final RoleMapper roleMapper;
    private final RolePermissionMapper rolePermissionMapper;

    public StpInterfaceImpl(UserMapper userMapper, RoleMapper roleMapper, RolePermissionMapper rolePermissionMapper) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.rolePermissionMapper = rolePermissionMapper;
    }

    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        UserAccount user = userMapper.selectById(Long.valueOf(loginId.toString()));
        if (user == null || user.getRoleId() == null) {
            return List.of();
        }
        return rolePermissionMapper.selectByRoleId(user.getRoleId());
    }

    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        UserAccount user = userMapper.selectById(Long.valueOf(loginId.toString()));
        if (user == null || user.getRoleId() == null) {
            return List.of();
        }
        Role role = roleMapper.selectById(user.getRoleId());
        if (role == null) {
            return List.of();
        }
        if (role.getCode() != null && !role.getCode().isBlank()) {
            return List.of(role.getCode());
        }
        return List.of(String.valueOf(role.getId()));
    }
}
