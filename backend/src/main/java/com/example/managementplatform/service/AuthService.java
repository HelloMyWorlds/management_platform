package com.example.managementplatform.service;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.managementplatform.dto.AuthModels.LoginRequest;
import com.example.managementplatform.dto.AuthModels.LoginResult;
import com.example.managementplatform.dto.AuthModels.RegisterRequest;
import com.example.managementplatform.dto.AuthModels.UserProfile;
import com.example.managementplatform.entity.Role;
import com.example.managementplatform.entity.UserAccount;
import com.example.managementplatform.enums.Department;
import com.example.managementplatform.exception.BusinessException;
import com.example.managementplatform.mapper.RoleMapper;
import com.example.managementplatform.mapper.RolePermissionMapper;
import com.example.managementplatform.mapper.UserMapper;
import com.example.managementplatform.support.AppTimes;
import java.util.List;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** 注册、登录和当前用户资料。 */
@Service
public class AuthService {

    private static final String LEGACY_DEMO_HASH = "$2a$10$qQM2OKOTX2yB/u.6JyB9m.MOovY9tnLX0bCY9Mrq16aKznu4MwnL6";
    private static final String LOCAL_DEMO_HASH = "$2y$10$oyZNFRPqVajf9vEvFfhzsuGihNKOD9OnDNeb6rrR/JuooZSJigiZi";

    private final UserMapper userMapper;
    private final RoleMapper roleMapper;
    private final RolePermissionMapper rolePermissionMapper;
    private final PasswordEncoder passwordEncoder;
    private final boolean localDemo;

    public AuthService(UserMapper userMapper, RoleMapper roleMapper, RolePermissionMapper rolePermissionMapper,
            PasswordEncoder passwordEncoder, Environment environment) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.rolePermissionMapper = rolePermissionMapper;
        this.passwordEncoder = passwordEncoder;
        this.localDemo = environment.acceptsProfiles(Profiles.of("local & !pro & !dev"));
    }

    @Transactional
    public void register(RegisterRequest request) {
        String name = request.name().trim();
        String account = request.account().trim();
        if (name.isEmpty()) {
            throw new BusinessException("请填写姓名");
        }
        if (account.isEmpty() || account.chars().anyMatch(Character::isWhitespace)) {
            throw new BusinessException("账号不能包含空格");
        }
        Department.fromLabel(request.department()).orElseThrow(() -> new BusinessException("部门不正确"));
        UserAccount user = new UserAccount();
        user.setAccount(account);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setName(name);
        user.setDepartment(request.department());
        user.setRoleId(defaultRole().getId());
        user.setCreatedAt(AppTimes.now());
        try {
            userMapper.insert(user);
        } catch (DuplicateKeyException ex) {
            throw new BusinessException("账号已存在");
        }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public LoginResult login(LoginRequest request) {
        String account = request.account().trim();
        UserAccount user = userMapper.selectOne(new LambdaQueryWrapper<UserAccount>().eq(UserAccount::getAccount, account));
        if (user == null || LEGACY_DEMO_HASH.equals(user.getPasswordHash())
                || (!localDemo && LOCAL_DEMO_HASH.equals(user.getPasswordHash()))
                || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BusinessException("账号或密码不正确");
        }
        if (!Boolean.TRUE.equals(userMapper.lockEnabled(user.getId()))) {
            throw new BusinessException(403, "账号已停用，请联系管理员");
        }
        StpUtil.login(user.getId());
        return new LoginResult(StpUtil.getTokenValue(), profile(user.getId()));
    }

    public void logout() {
        StpUtil.logout();
    }

    public UserProfile currentProfile() {
        return profile(StpUtil.getLoginIdAsLong());
    }

    public UserProfile profile(Long userId) {
        UserAccount user = userMapper.selectById(userId);
        if (user == null) {
            throw new BusinessException(401, "请先登录");
        }
        Role role = roleMapper.selectById(user.getRoleId());
        List<String> permissions = user.getRoleId() == null
                ? List.of()
                : rolePermissionMapper.selectByRoleId(user.getRoleId());
        return new UserProfile(user.getId(), user.getAccount(), user.getName(), user.getDepartment(),
                user.getRoleId(), role == null ? "" : role.getName(), permissions);
    }

    private Role defaultRole() {
        Role role = roleMapper.selectOne(new LambdaQueryWrapper<Role>().eq(Role::getCode, "user").last("LIMIT 1"));
        if (role != null) {
            return role;
        }
        role = roleMapper.selectOne(new LambdaQueryWrapper<Role>().orderByAsc(Role::getId).last("LIMIT 1"));
        if (role == null) {
            throw new BusinessException("还没有可分配的角色");
        }
        return role;
    }
}
