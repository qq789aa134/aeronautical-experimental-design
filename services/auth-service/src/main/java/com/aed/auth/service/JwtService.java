package com.aed.auth.service;

import com.aed.common.security.jwt.JwtTokenService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 登录令牌服务：委托 common-security 的 JwtTokenService 统一签发。
 */
@Service
public class JwtService {

    private final JwtTokenService jwtTokenService;

    public JwtService(JwtTokenService jwtTokenService) {
        this.jwtTokenService = jwtTokenService;
    }

    /**
     * 签发登录 Token（含用户 ID、角色、权限点）。
     *
     * @param userId      用户 ID
     * @param username    用户名
     * @param roles       角色编码列表
     * @param permissions 权限点编码列表
     * @return JWT 字符串
     */
    public String generateToken(String userId, String username, List<String> roles, List<String> permissions) {
        return jwtTokenService.generateToken(userId, username, roles, permissions);
    }
}
