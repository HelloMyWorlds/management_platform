package com.example.managementplatform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.managementplatform.entity.UserAccount;
import org.apache.ibatis.annotations.Select;

public interface UserMapper extends BaseMapper<UserAccount> {

    @Select("""
            SELECT COUNT(*) FROM mp_user u
            WHERE u.enabled = TRUE AND EXISTS (
              SELECT 1 FROM mp_role_permission p
              WHERE p.role_id = u.role_id AND p.perm_code IN ('users', 'roles')
            )
            """)
    long countManagers();

    @Select("SELECT enabled FROM mp_user WHERE id = #{id}")
    Boolean selectEnabled(Long id);

    // 登录签发会话和停用账号共用用户行锁，避免停用时签发新的会话。
    @Select("SELECT enabled FROM mp_user WHERE id = #{id} FOR UPDATE")
    Boolean lockEnabled(Long id);
}
