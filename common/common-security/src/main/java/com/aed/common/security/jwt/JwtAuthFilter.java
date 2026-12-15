package com.aed.common.security.jwt;

import com.aed.common.security.config.JwtSecurityProperties;
import com.aed.common.security.model.CurrentUser;
import com.aed.common.web.ApiResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * JWT 认证过滤器：解析 Authorization: Bearer 头并写入 SecurityContext。
 * 无 Token 时放行（由 AuthenticationEntryPoint 对受保护路径统一返回 401）；
 * Token 无效时直接返回 401 JSON。
 */
public class JwtAuthFilter extends OncePerRequestFilter {

    private static final String AUTH_PREFIX = "Bearer ";

    private final JwtTokenService jwtTokenService;
    private final JwtSecurityProperties properties;
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    public JwtAuthFilter(JwtTokenService jwtTokenService, JwtSecurityProperties properties) {
        this.jwtTokenService = jwtTokenService;
        this.properties = properties;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (isWhitelisted(request.getRequestURI())) {
            filterChain.doFilter(request, response);
            return;
        }

        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith(AUTH_PREFIX)) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(AUTH_PREFIX.length()).trim();
        try {
            Claims claims = jwtTokenService.parseToken(token);
            CurrentUser currentUser = new CurrentUser(
                    String.valueOf(claims.get(JwtTokenService.CLAIM_USER_ID)),
                    claims.getSubject(),
                    toStringSet(claims.get(JwtTokenService.CLAIM_ROLES)),
                    toStringSet(claims.get(JwtTokenService.CLAIM_PERMISSIONS)));
            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(currentUser, null, buildAuthorities(currentUser));
            SecurityContextHolder.getContext().setAuthentication(authentication);
        } catch (JwtException | IllegalArgumentException ex) {
            // 仅捕获 Token 解析阶段的异常；下游 filter 链抛出的异常不应被误报为 401
            if (!response.isCommitted()) {
                writeUnauthorized(response);
            }
            return;
        }
        filterChain.doFilter(request, response);
    }

    /**
     * ASYNC 派发（如流式下载完成后的 async dispatch）同样要重新解析 JWT 建立认证上下文。
     * Spring Security 6 的 AuthorizationFilter 默认在 ASYNC 派发上重新校验授权，
     * 认证过滤器若跳过 async dispatch，会因上下文缺失被拒并刷出无效错误日志。
     */
    @Override
    protected boolean shouldNotFilterAsyncDispatch() {
        return false;
    }

    /** 判断请求路径是否在免认证白名单内。 */
    private boolean isWhitelisted(String path) {
        return properties.getWhitelist().stream()
                .anyMatch(pattern -> pathMatcher.match(pattern, path));
    }

    /** 构造权限集合：每个角色对应 ROLE_xxx，权限点编码原样作为 authority。 */
    private List<SimpleGrantedAuthority> buildAuthorities(CurrentUser user) {
        Set<String> authorities = new LinkedHashSet<>();
        user.roles().forEach(role -> authorities.add("ROLE_" + role));
        authorities.addAll(user.permissions());
        return authorities.stream().map(SimpleGrantedAuthority::new).toList();
    }

    /** 将 claims 中的列表值转为字符串集合。 */
    @SuppressWarnings("unchecked")
    private Set<String> toStringSet(Object value) {
        if (value instanceof List<?> list) {
            return list.stream()
                    .map(String::valueOf)
                    .collect(Collectors.toCollection(LinkedHashSet::new));
        }
        return new LinkedHashSet<>();
    }

    /** 写出 401 统一响应体。 */
    private void writeUnauthorized(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(objectMapper.writeValueAsString(ApiResponse.fail("未认证或令牌已失效")));
    }
}
