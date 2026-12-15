package com.aed.common.security.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * JWT 与安全白名单配置属性（前缀 security.jwt）。
 * 各服务需在 application.yml 中配置 security.jwt.secret（与网关、auth-service 保持一致）。
 */
@ConfigurationProperties(prefix = "security.jwt")
public class JwtSecurityProperties {

    /** JWT 签名密钥（HS256）。 */
    private String secret;

    /** Token 有效期（秒），默认 1800。 */
    private long expireSeconds = 1800;

    /** 免认证白名单路径（Ant 风格），默认放行登录、接口文档与错误端点。 */
    private List<String> whitelist = List.of(
            "/api/v1/auth/login",
            "/doc.html",
            "/webjars/**",
            "/v3/api-docs/**",
            "/swagger-ui/**",
            "/swagger-ui.html",
            "/error"
    );

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public long getExpireSeconds() {
        return expireSeconds;
    }

    public void setExpireSeconds(long expireSeconds) {
        this.expireSeconds = expireSeconds;
    }

    public List<String> getWhitelist() {
        return whitelist;
    }

    public void setWhitelist(List<String> whitelist) {
        this.whitelist = whitelist;
    }
}
