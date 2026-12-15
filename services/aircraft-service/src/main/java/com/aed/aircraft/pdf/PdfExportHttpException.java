package com.aed.aircraft.pdf;

import org.springframework.http.HttpStatus;

/**
 * PDF 导出错误到 HTTP 响应的映射异常。
 * <p>
 * 导出接口声明的返回类型必须是 {@code ResponseEntity<StreamingResponseBody>}，错误响应无法再作为
 * 普通返回体从方法返回（会被流式返回值处理器误判），因此错误路径抛出本异常，
 * 由控制器 {@code @ExceptionHandler} 统一转为 ApiResponse JSON 错误响应。
 */
public class PdfExportHttpException extends RuntimeException {

    /** 响应状态码。 */
    private final HttpStatus status;

    /** 503 时的 Retry-After 秒数，其他错误为 null。 */
    private final Integer retryAfterSeconds;

    public PdfExportHttpException(HttpStatus status, String message, Integer retryAfterSeconds) {
        super(message);
        this.status = status;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public Integer getRetryAfterSeconds() {
        return retryAfterSeconds;
    }
}
