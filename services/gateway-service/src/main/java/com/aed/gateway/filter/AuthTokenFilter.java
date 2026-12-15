package com.aed.gateway.filter;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * 网关认证过滤器：校验 JWT（签名与过期），并将用户身份透传为 X-User-* 头。
 * 透传头仅供下游参考（日志/工具），下游服务仍自行解析 JWT 鉴权；
 * 透传前先剥离入站 X-User-* 头，防止客户端伪造身份。
 */
@Component
public class AuthTokenFilter implements GlobalFilter, Ordered {

    private static final String AUTH_PREFIX = "Bearer ";
    /** 免认证路径：仅登录接口。 */
    private static final String LOGIN_PATH = "/api/v1/auth/login";
    /** 免认证路径前缀：文件预览（供前端 img 标签直连，fileId 为随机 UUID 不可枚举）。 */
    private static final String FILE_PREVIEW_PATH_PREFIX = "/api/v1/file/preview/";

    private final SecretKey secretKey;

    public AuthTokenFilter(@Value("${security.jwt.secret}") String secret) {
        this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        if (path.equals(LOGIN_PATH) || path.startsWith(FILE_PREVIEW_PATH_PREFIX)) {
            return chain.filter(exchange);
        }

        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith(AUTH_PREFIX)) {
            return unauthorized(exchange.getResponse(), "Missing or invalid Authorization header");
        }

        String token = authHeader.substring(AUTH_PREFIX.length()).trim();
        if (token.isEmpty()) {
            return unauthorized(exchange.getResponse(), "Token is required");
        }

        try {
            Claims claims = Jwts.parser().verifyWith(secretKey).build().parseSignedClaims(token).getPayload();
            ServerHttpRequest mutated = request.mutate()
                    .headers(headers -> {
                        stripUserHeaders(headers);
                        headers.add("X-User-Id", String.valueOf(claims.get("uid")));
                        headers.add("X-User-Username", claims.getSubject());
                        headers.add("X-User-Roles", String.join(",", toStringList(claims.get("roles"))));
                        headers.add("X-User-Permissions", String.join(",", toStringList(claims.get("perms"))));
                    })
                    .build();
            return chain.filter(exchange.mutate().request(mutated).build());
        } catch (JwtException | IllegalArgumentException ex) {
            return unauthorized(exchange.getResponse(), "Invalid or expired token");
        }
    }

    @Override
    public int getOrder() {
        return -100;
    }

    /**
     * 剥离入站 X-User-* 头，防止伪造。
     */
    private void stripUserHeaders(HttpHeaders headers) {
        new ArrayList<>(headers.keySet()).forEach(key -> {
            if (key.toLowerCase().startsWith("x-user-")) {
                headers.remove(key);
            }
        });
    }

    /**
     * 将 claims 中的列表值转为字符串列表。
     */
    private List<String> toStringList(Object value) {
        if (value instanceof List<?> list) {
            return list.stream().map(String::valueOf).toList();
        }
        return List.of();
    }

    private Mono<Void> unauthorized(ServerHttpResponse response, String message) {
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        byte[] body = ("{\"success\":false,\"message\":\"" + message + "\"}")
                .getBytes(StandardCharsets.UTF_8);
        return response.writeWith(Mono.just(response.bufferFactory().wrap(body)));
    }
}
