package com.example.managementplatform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.managementplatform.entity.UserAccount;
import org.apache.ibatis.annotations.Select;

public interface UserMapper extends BaseMapper<UserAccount> {

    @Select("""
            SELECT COUNT(*) FROM mp_user u
            WHERE EXISTS (
              SELECT 1 FROM mp_role_permission p
              WHERE p.role_id = u.role_id AND p.perm_code IN ('users', 'roles')
            )
            """)
    long countManagers();
}
