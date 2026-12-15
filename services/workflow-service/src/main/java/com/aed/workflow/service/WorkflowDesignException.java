package com.aed.workflow.service;

/**
 * 工作流设计业务异常。控制器捕获后返回 HTTP 200 的 {@code ApiResponse.fail}。
 * 状态 401 仍映射为 HTTP 401；无权限 403 由安全过滤器返回，不在这里处理。
 */
public class WorkflowDesignException extends IllegalArgumentException {

    private static final long serialVersionUID = 1L;

    private final int status;

    public WorkflowDesignException(String message) {
        this(200, message);
    }

    public WorkflowDesignException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int getStatus() {
        return status;
    }
}
