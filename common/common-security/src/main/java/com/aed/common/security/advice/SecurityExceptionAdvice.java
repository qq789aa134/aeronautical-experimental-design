package com.aed.common.security.advice;

import com.aed.common.web.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 安全异常统一处理：方法级 @PreAuthorize 校验失败转 403，认证异常转 401，
 * 保持与网关/过滤器一致的统一响应体格式。
 */
@RestControllerAdvice
public class SecurityExceptionAdvice {

    /**
     * 方法级权限校验失败（@PreAuthorize 抛出的 AccessDeniedException）。
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Void>> handleAccessDenied(AccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(ApiResponse.fail("无权限访问该资源"));
    }

    /**
     * 认证异常。
     */
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ApiResponse<Void>> handleAuthentication(AuthenticationException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.fail("未认证或令牌已失效"));
    }
}
