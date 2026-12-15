package com.aed.auth.service;

import com.aed.auth.dto.LoginUserResult;
import com.aed.auth.entity.UserEntity;
import com.aed.auth.mapper.UserMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Pattern;

/**
 * 认证服务：用户校验、角色与权限点装载。
 */
@Service
public class AuthService {

    /** BCrypt 哈希前缀（$2a/$2b/$2y + cost），用于区分已哈希与历史明文密码。 */
    private static final Pattern BCRYPT_PATTERN = Pattern.compile("^\\$2[aby]\\$\\d{2}\\$");

    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;

    public AuthService(PasswordEncoder passwordEncoder, UserMapper userMapper) {
        this.passwordEncoder = passwordEncoder;
        this.userMapper = userMapper;
    }

    /**
     * 校验用户名密码并装载角色/权限点。
     * 兼容历史明文密码：存储值非 BCrypt 前缀时按明文比对（暂不自动升级哈希）。
     *
     * @param username 用户名
     * @param password 明文密码
     * @return 登录用户认证信息，校验失败抛出 IllegalArgumentException
     */
    public LoginUserResult authenticate(String username, String password) {
        UserEntity user = userMapper.selectOne(
                new LambdaQueryWrapper<UserEntity>().eq(UserEntity::getUsername, username).last("limit 1")
        );
        if (user == null || !passwordMatches(user, password)) {
            throw new IllegalArgumentException("Invalid username or password");
        }

        List<String> roles = userMapper.selectRoleCodesByUserId(user.getId());
        List<String> permissions = userMapper.selectPermissionCodesByUserId(user.getId());

        user.setLastLoginAt(LocalDateTime.now());
        userMapper.updateById(user);

        String primaryRole = roles.isEmpty() ? user.getRole() : roles.get(0);
        return new LoginUserResult(user.getId(), user.getUsername(), user.getDisplayName(),
                primaryRole, roles, permissions);
    }

    /**
     * 按用户 ID 装载用户档案（角色与权限点以数据库为准）。
     *
     * @param userId 用户 ID
     * @return 用户档案，不存在返回 null
     */
    public LoginUserResult getUserProfile(String userId) {
        UserEntity user = userMapper.selectById(userId);
        if (user == null) {
            return null;
        }
        List<String> roles = userMapper.selectRoleCodesByUserId(userId);
        List<String> permissions = userMapper.selectPermissionCodesByUserId(userId);
        String primaryRole = roles.isEmpty() ? user.getRole() : roles.get(0);
        return new LoginUserResult(user.getId(), user.getUsername(), user.getDisplayName(),
                primaryRole, roles, permissions);
    }

    /**
     * 校验密码：BCrypt 值走 matches；历史明文按明文比对。
     * 注意：暂不将明文升级为 BCrypt——运行时 BCrypt 校验异常排查完成前，升级会导致下次登录失败。
     */
    private boolean passwordMatches(UserEntity user, String rawPassword) {
        String stored = user.getPasswordHash();
        if (BCRYPT_PATTERN.matcher(stored).matches()) {
            return passwordEncoder.matches(rawPassword, stored);
        }
        return rawPassword.equals(stored);
    }
}
