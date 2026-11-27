package com.example.managementplatform.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.managementplatform.auth.PermissionCache;
import com.example.managementplatform.dto.AuthModels.RoleName;
import com.example.managementplatform.dto.AuthModels.UserList;
import com.example.managementplatform.dto.AuthModels.UserRow;
import com.example.managementplatform.entity.Role;
import com.example.managementplatform.entity.UserAccount;
import com.example.managementplatform.exception.BusinessException;
import com.example.managementplatform.mapper.RoleMapper;
import com.example.managementplatform.mapper.UserMapper;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 管理员查看用户并调整角色。 */
@Service
public class UserAdminService {

    private final UserMapper userMapper;
    private final RoleMapper roleMapper;
    private final RoleService roleService;

    public UserAdminService(UserMapper userMapper, RoleMapper roleMapper, RoleService roleService) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.roleService = roleService;
    }

    public UserList list() {
        List<UserRow> users = userMapper.selectList(new LambdaQueryWrapper<UserAccount>().orderByAsc(UserAccount::getId)).stream()
                .map(user -> new UserRow(user.getId(), user.getAccount(), user.getName(), user.getDepartment(),
                        user.getRoleId(), user.getCreatedAt()))
                .toList();
        List<RoleName> roles = roleMapper.selectList(new LambdaQueryWrapper<Role>().orderByAsc(Role::getId)).stream()
                .map(role -> new RoleName(role.getId(), role.getName()))
                .toList();
        return new UserList(users, roles);
    }

    /** 分配角色，修改本人角色需要显式确认，并保护最后一名管理员。 */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void assignRole(Long userId, Long roleId, boolean confirmSelf) {
        roleMapper.lockRoles();
        UserAccount user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException("用户不存在");
        }
        Role role = roleMapper.selectById(roleId);
        if (role == null) {
            throw new BusinessException("角色不存在");
        }
        if (roleId.equals(user.getRoleId())) {
            return;
        }
        if (userId.equals(StpUtil.getLoginIdAsLong()) && !confirmSelf) {
            throw new BusinessException("修改自己的角色需要确认");
        }
        user.setRoleId(roleId);
        userMapper.updateById(user);
        roleService.assertManagerKept();
        PermissionCache.clearAfterCommit(List.of(userId));
    }
}
