package com.example.managementplatform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.managementplatform.entity.Role;
import java.util.List;
import org.apache.ibatis.annotations.Select;

public interface RoleMapper extends BaseMapper<Role> {

    // 角色权限和用户角色共用这组锁，串行检查管理员是否仍然存在。
    @Select("SELECT id FROM mp_role ORDER BY id FOR UPDATE")
    List<Long> lockRoles();
}
