package com.aed.common.security.jwt;

import com.aed.common.security.config.JwtSecurityProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;

/**
 * JWT 签发与解析服务（HS256）。
 * claim 约定：sub=用户名、uid=用户ID、roles=角色编码列表、perms=权限点编码列表。
 * auth-service 签发、各服务与网关共同使用本类保持解析一致。
 */
public class JwtTokenService {

    /** claim 键：用户 ID。 */
    public static final String CLAIM_USER_ID = "uid";
    /** claim 键：角色编码列表。 */
    public static final String CLAIM_ROLES = "roles";
    /** claim 键：权限点编码列表。 */
    public static final String CLAIM_PERMISSIONS = "perms";

    private final SecretKey secretKey;
    private final long expireSeconds;

    public JwtTokenService(JwtSecurityProperties properties) {
        this.secretKey = Keys.hmacShaKeyFor(properties.getSecret().getBytes(StandardCharsets.UTF_8));
        this.expireSeconds = properties.getExpireSeconds();
    }

    /**
     * 签发 Token。
     *
     * @param userId      用户 ID
     * @param username    用户名
     * @param roles       角色编码列表
     * @param permissions 权限点编码列表
     * @return JWT 字符串
     */
    public String generateToken(String userId, String username, List<String> roles, List<String> permissions) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(username)
                .claim(CLAIM_USER_ID, userId)
                .claim(CLAIM_ROLES, roles)
                .claim(CLAIM_PERMISSIONS, permissions)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(expireSeconds)))
                .signWith(secretKey)
                .compact();
    }

    /**
     * 解析并校验 Token（签名与过期），失败抛出 JwtException。
     *
     * @param token JWT 字符串
     * @return claims
     */
    public Claims parseToken(String token) {
        return Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
