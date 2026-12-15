package com.aed.auth.controller;

import com.aed.auth.dto.LoginRequest;
import com.aed.auth.dto.LoginUserResult;
import com.aed.auth.service.AuthService;
import com.aed.auth.service.JwtService;
import com.aed.common.security.model.CurrentUser;
import com.aed.common.security.util.SecurityUtils;
import com.aed.common.web.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final JwtService jwtService;
    private final AuthService authService;

    public AuthController(JwtService jwtService, AuthService authService) {
        this.jwtService = jwtService;
        this.authService = authService;
    }

    /**
     * 登录：校验用户名密码（BCrypt，兼容历史明文自动升级），签发含角色与权限点的 JWT。
     */
    @PostMapping("/login")
    public ResponseEntity<ApiResponse<Map<String, String>>> login(@RequestBody LoginRequest req) {
        if (req == null || isBlank(req.username()) || isBlank(req.password())) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(ApiResponse.fail("username and password are required"));
        }

        String username = req.username().trim();
        LoginUserResult loginUser;
        try {
            loginUser = authService.authenticate(username, req.password());
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(ApiResponse.fail("Invalid username or password"));
        }

        String token = jwtService.generateToken(loginUser.userId(), loginUser.username(),
                loginUser.roles(), loginUser.permissions());
        return ResponseEntity.ok(ApiResponse.ok(Map.of("token", token, "tokenType", "Bearer")));
    }

    /**
     * 当前用户档案：从 SecurityContext 取登录用户，角色与权限点以数据库为准。
     */
    @GetMapping("/me")
    public ApiResponse<Map<String, Object>> me() {
        CurrentUser currentUser = SecurityUtils.getCurrentUser();
        if (currentUser == null) {
            return ApiResponse.fail("未认证或令牌已失效");
        }
        LoginUserResult profile = authService.getUserProfile(currentUser.userId());
        if (profile == null) {
            return ApiResponse.fail("用户不存在");
        }
        return ApiResponse.ok(Map.of(
                "id", profile.userId(),
                "username", profile.username(),
                "displayName", profile.displayName(),
                "roles", profile.roles(),
                "permissions", profile.permissions(),
                "role", profile.role()
        ));
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
