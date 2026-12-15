package com.aed.common.security.config;

import com.aed.common.security.advice.SecurityExceptionAdvice;
import com.aed.common.security.handler.RestAccessDeniedHandler;
import com.aed.common.security.handler.RestAuthenticationEntryPoint;
import com.aed.common.security.jwt.JwtAuthFilter;
import com.aed.common.security.jwt.JwtTokenService;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.util.matcher.AntPathRequestMatcher;

/**
 * 通用安全自动配置：各服务引入 common-security 依赖后自动装配
 * JWT 过滤器链、方法级鉴权（@PreAuthorize）与 401/403 统一响应。
 * 所有 bean 必须在本类注册（各服务组件扫描仅覆盖自身包）。
 */
@AutoConfiguration
@EnableConfigurationProperties(JwtSecurityProperties.class)
@EnableMethodSecurity
public class AedSecurityAutoConfiguration {

    /**
     * JWT 签发/解析服务。
     */
    @Bean
    public JwtTokenService jwtTokenService(JwtSecurityProperties properties) {
        return new JwtTokenService(properties);
    }

    /**
     * JWT 认证过滤器。
     */
    @Bean
    public JwtAuthFilter jwtAuthFilter(JwtTokenService jwtTokenService, JwtSecurityProperties properties) {
        return new JwtAuthFilter(jwtTokenService, properties);
    }

    /**
     * BCrypt 密码编码器。
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * 安全过滤器链：无状态会话、白名单放行、其余请求需认证。
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   JwtAuthFilter jwtAuthFilter,
                                                   JwtSecurityProperties properties,
                                                   RestAuthenticationEntryPoint authenticationEntryPoint,
                                                   RestAccessDeniedHandler accessDeniedHandler) throws Exception {
        http.csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(eh -> eh.authenticationEntryPoint(authenticationEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .authorizeHttpRequests(auth -> {
                    // 显式用 AntPathRequestMatcher：容器中存在多个可映射 servlet 时（如引入
                    // Flowable REST servlet），requestMatchers(String) 会因无法构造
                    // MvcRequestMatcher 而抛 IllegalArgumentException，导致所有请求 500
                    properties.getWhitelist().forEach(path ->
                            auth.requestMatchers(new AntPathRequestMatcher(path)).permitAll());
                    auth.anyRequest().authenticated();
                })
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    /**
     * 未认证入口点（401）。
     */
    @Bean
    public RestAuthenticationEntryPoint restAuthenticationEntryPoint() {
        return new RestAuthenticationEntryPoint();
    }

    /**
     * 拒绝访问处理器（403）。
     */
    @Bean
    public RestAccessDeniedHandler restAccessDeniedHandler() {
        return new RestAccessDeniedHandler();
    }

    /**
     * 安全异常统一处理（方法级 403 / 认证 401）。
     */
    @Bean
    public SecurityExceptionAdvice securityExceptionAdvice() {
        return new SecurityExceptionAdvice();
    }
}
