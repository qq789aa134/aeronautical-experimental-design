package com.aed.auth.mapper;

import com.aed.auth.entity.UserEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface UserMapper extends BaseMapper<UserEntity> {

    /**
     * 查询用户角色编码列表（经 user_role 关联 sys_role）。
     *
     * @param userId 用户 ID
     * @return 角色编码列表
     */
    @Select("SELECT r.code FROM sys_role r JOIN user_role ur ON r.id = ur.role_id WHERE ur.user_id = #{userId}")
    List<String> selectRoleCodesByUserId(@Param("userId") String userId);

    /**
     * 查询用户权限点编码列表（经 user_role、role_permission 关联 sys_permission）。
     *
     * @param userId 用户 ID
     * @return 权限点编码列表
     */
    @Select("SELECT DISTINCT p.code FROM sys_permission p JOIN role_permission rp ON p.id = rp.permission_id JOIN user_role ur ON rp.role_id = ur.role_id WHERE ur.user_id = #{userId}")
    List<String> selectPermissionCodesByUserId(@Param("userId") String userId);
}
