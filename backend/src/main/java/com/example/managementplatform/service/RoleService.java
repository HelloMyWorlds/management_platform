package com.example.managementplatform.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.managementplatform.auth.PermissionCache;
import com.example.managementplatform.dto.RoleModels.RoleRequest;
import com.example.managementplatform.dto.RoleModels.RoleView;
import com.example.managementplatform.entity.Role;
import com.example.managementplatform.entity.UserAccount;
import com.example.managementplatform.enums.NavPermission;
import com.example.managementplatform.exception.BusinessException;
import com.example.managementplatform.mapper.RoleMapper;
import com.example.managementplatform.mapper.RolePermissionMapper;
import com.example.managementplatform.mapper.UserMapper;
import com.example.managementplatform.support.AppTimes;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 角色和栏目权限维护。 */
@Service
public class RoleService {

    private final RoleMapper roleMapper;
    private final RolePermissionMapper rolePermissionMapper;
    private final UserMapper userMapper;

    public RoleService(RoleMapper roleMapper, RolePermissionMapper rolePermissionMapper, UserMapper userMapper) {
        this.roleMapper = roleMapper;
        this.rolePermissionMapper = rolePermissionMapper;
        this.userMapper = userMapper;
    }

    public List<RoleView> list() {
        return roleMapper.selectList(new LambdaQueryWrapper<Role>().orderByAsc(Role::getId)).stream()
                .map(role -> new RoleView(role.getId(), role.getName(), permissionsOf(role.getId())))
                .toList();
    }

    @Transactional
    public RoleView create(RoleRequest request) {
        String name = cleanName(request.name());
        Set<String> permissions = cleanPermissions(request.permissions());
        assertRolesPermKept(null, permissions.contains(NavPermission.ROLES.code()));
        assertNameAvailable(name, null);
        Role role = new Role();
        role.setName(name);
        role.setCreatedAt(AppTimes.now());
        try {
            roleMapper.insert(role);
        } catch (DuplicateKeyException ex) {
            throw new BusinessException("角色名称已存在");
        }
        replacePermissions(role.getId(), permissions);
        return new RoleView(role.getId(), role.getName(), permissionsOf(role.getId()));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public RoleView update(Long roleId, RoleRequest request) {
        roleMapper.lockRoles();
        Role role = requireRole(roleId);
        String name = cleanName(request.name());
        Set<String> permissions = cleanPermissions(request.permissions());
        assertRolesPermKept(roleId, permissions.contains(NavPermission.ROLES.code()));
        assertNameAvailable(name, roleId);
        role.setName(name);
        try {
            roleMapper.updateById(role);
        } catch (DuplicateKeyException ex) {
            throw new BusinessException("角色名称已存在");
        }
        replacePermissions(roleId, permissions);
        assertManagerKept();
        clearRoleUsers(roleId);
        return new RoleView(role.getId(), role.getName(), permissionsOf(role.getId()));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public String delete(Long roleId) {
        roleMapper.lockRoles();
        Role role = requireRole(roleId);
        if (roleMapper.selectCount(null) <= 1) {
            throw new BusinessException("至少保留一个角色。");
        }
        if (permissionsOf(roleId).contains(NavPermission.ROLES.code())) {
            boolean otherKeeper = rolePermissionMapper.selectRoleIdsByPerm(NavPermission.ROLES.code()).stream()
                    .anyMatch(id -> !id.equals(roleId));
            if (!otherKeeper) {
                throw new BusinessException("至少保留一个能看见「权限」的角色。");
            }
        }
        Role fallback = roleMapper.selectOne(new LambdaQueryWrapper<Role>()
                .ne(Role::getId, roleId)
                .orderByAsc(Role::getId)
                .last("LIMIT 1"));
        List<UserAccount> moved = userMapper.selectList(new LambdaQueryWrapper<UserAccount>().eq(UserAccount::getRoleId, roleId));
        for (UserAccount user : moved) {
            user.setRoleId(fallback.getId());
            userMapper.updateById(user);
        }
        rolePermissionMapper.deleteByRoleId(roleId);
        roleMapper.deleteById(roleId);
        assertManagerKept();
        PermissionCache.clearAfterCommit(moved.stream().map(UserAccount::getId).toList());
        return fallback.getName();
    }

    public List<String> memberLabels(Long roleId) {
        requireRole(roleId);
        return userMapper.selectList(new LambdaQueryWrapper<UserAccount>().eq(UserAccount::getRoleId, roleId)).stream()
                .map(user -> user.getName() + "（" + user.getAccount() + "）")
                .toList();
    }

    private Role requireRole(Long roleId) {
        Role role = roleMapper.selectById(roleId);
        if (role == null) {
            throw new BusinessException("角色不存在");
        }
        return role;
    }

    private List<String> permissionsOf(Long roleId) {
        List<String> saved = rolePermissionMapper.selectByRoleId(roleId);
        List<String> ordered = new ArrayList<>();
        for (String code : NavPermission.codes()) {
            if (saved.contains(code)) {
                ordered.add(code);
            }
        }
        return ordered;
    }

    private void replacePermissions(Long roleId, Set<String> permissions) {
        rolePermissionMapper.deleteByRoleId(roleId);
        for (String code : NavPermission.codes()) {
            if (permissions.contains(code)) {
                rolePermissionMapper.insert(roleId, code);
            }
        }
    }

    private Set<String> cleanPermissions(List<String> permissions) {
        Set<String> unique = new LinkedHashSet<>();
        for (String permission : permissions) {
            if (permission == null || NavPermission.fromCode(permission).isEmpty()) {
                throw new BusinessException("栏目权限不正确");
            }
            unique.add(permission);
        }
        return unique;
    }

    private void assertRolesPermKept(Long editingId, boolean nextHasRoles) {
        if (nextHasRoles) {
            return;
        }
        boolean otherKeeper = rolePermissionMapper.selectRoleIdsByPerm(NavPermission.ROLES.code()).stream()
                .anyMatch(id -> editingId == null || !id.equals(editingId));
        if (!otherKeeper) {
            throw new BusinessException("至少保留一个能看见「权限」的角色。");
        }
    }

    /** 保证至少有一个已启用的管理账号。调用前须锁定角色，失败时回滚变更。 */
    void assertManagerKept() {
        if (userMapper.countManagers() == 0) {
            throw new BusinessException("必须至少保留一名已启用且能管理用户或权限的管理员");
        }
    }

    private void assertNameAvailable(String name, Long ignoreId) {
        Role existing = roleMapper.selectOne(new LambdaQueryWrapper<Role>().eq(Role::getName, name).last("LIMIT 1"));
        if (existing != null && (ignoreId == null || !existing.getId().equals(ignoreId))) {
            throw new BusinessException("角色名称已存在");
        }
    }

    private String cleanName(String name) {
        String trimmed = name.trim();
        if (trimmed.isEmpty()) {
            throw new BusinessException("角色名称不能为空");
        }
        return trimmed;
    }

    private void clearRoleUsers(Long roleId) {
        List<Long> userIds = userMapper.selectList(new LambdaQueryWrapper<UserAccount>().eq(UserAccount::getRoleId, roleId))
                .stream()
                .map(UserAccount::getId)
                .toList();
        PermissionCache.clearAfterCommit(userIds);
    }
}
