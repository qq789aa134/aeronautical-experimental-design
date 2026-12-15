package com.aed.workflow.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 只读查询用户显示名，供工作流设计接口把用户 ID 显示出来。不维护用户。
 */
@Mapper
public interface WorkflowDesignUserMapper {

    /**
     * 按用户 ID 读取显示名。用户不存在时返回 null。
     */
    @Select("SELECT display_name FROM users WHERE id = #{userId}")
    String selectDisplayName(@Param("userId") String userId);
}
