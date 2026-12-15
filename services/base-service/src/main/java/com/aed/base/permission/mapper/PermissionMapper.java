package com.aed.base.permission.mapper;

import com.aed.base.permission.entity.PermissionEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface PermissionMapper extends BaseMapper<PermissionEntity> {

    /**
     * 统计引用该权限点的角色关系行数（{@code role_permission.permission_id}）。
     *
     * @param permissionId 权限点 ID
     * @return 引用行数
     */
    @Select("SELECT COUNT(*) FROM role_permission WHERE permission_id = #{permissionId}")
    Long countRolePermissions(@Param("permissionId") String permissionId);
}
