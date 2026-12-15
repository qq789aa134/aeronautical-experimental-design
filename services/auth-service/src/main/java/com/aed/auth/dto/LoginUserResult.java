package com.aed.auth.dto;

import java.util.List;

/**
 * 登录成功后返回的用户认证信息（角色与权限点以关联表为准）。
 *
 * @param userId      用户 ID
 * @param username    用户名
 * @param displayName 显示名称
 * @param role        主角色编码（roles 首个，兼容旧字段）
 * @param roles       角色编码列表
 * @param permissions 权限点编码列表
 */
public record LoginUserResult(String userId, String username, String displayName, String role,
                              List<String> roles, List<String> permissions) {
}
