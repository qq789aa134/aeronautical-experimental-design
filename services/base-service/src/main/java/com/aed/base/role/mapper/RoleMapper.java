package com.aed.base.role.mapper;

import com.aed.base.role.entity.RoleEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface RoleMapper extends BaseMapper<RoleEntity> {

    /**
     * 统计引用该角色的用户关系行数（{@code user_role.role_id}）。
     *
     * @param roleId 角色 ID
     * @return 引用行数
     */
    @Select("SELECT COUNT(*) FROM user_role WHERE role_id = #{roleId}")
    Long countUserRoles(@Param("roleId") String roleId);

    /**
     * 统计引用该角色的权限关系行数（{@code role_permission.role_id}）。
     *
     * @param roleId 角色 ID
     * @return 引用行数
     */
    @Select("SELECT COUNT(*) FROM role_permission WHERE role_id = #{roleId}")
    Long countRolePermissions(@Param("roleId") String roleId);
}
