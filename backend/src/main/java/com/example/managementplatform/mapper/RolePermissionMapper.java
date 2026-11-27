package com.example.managementplatform.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface RolePermissionMapper {

    @Select("SELECT perm_code FROM mp_role_permission WHERE role_id = #{roleId} ORDER BY perm_code")
    List<String> selectByRoleId(@Param("roleId") Long roleId);

    @Select("SELECT role_id FROM mp_role_permission WHERE perm_code = #{permCode}")
    List<Long> selectRoleIdsByPerm(@Param("permCode") String permCode);

    @Delete("DELETE FROM mp_role_permission WHERE role_id = #{roleId}")
    int deleteByRoleId(@Param("roleId") Long roleId);

    @Insert("INSERT INTO mp_role_permission (role_id, perm_code) VALUES (#{roleId}, #{permCode})")
    int insert(@Param("roleId") Long roleId, @Param("permCode") String permCode);
}
