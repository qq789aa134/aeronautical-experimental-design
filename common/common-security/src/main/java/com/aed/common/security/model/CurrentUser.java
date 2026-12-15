package com.aed.common.security.model;

import java.util.Set;

/**
 * 当前登录用户上下文信息（由 JwtAuthFilter 解析 Token 后写入 SecurityContext）。
 *
 * @param userId      用户 ID
 * @param username    用户名
 * @param roles       角色编码集合
 * @param permissions 权限点编码集合
 */
public record CurrentUser(String userId, String username, Set<String> roles, Set<String> permissions) {
}
