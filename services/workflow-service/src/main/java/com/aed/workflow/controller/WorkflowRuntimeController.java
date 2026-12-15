package com.aed.workflow.controller;

import com.aed.common.web.ApiResponse;
import com.aed.workflow.dto.WorkflowRuntimeActionRequest;
import com.aed.workflow.dto.WorkflowRuntimeEndRequest;
import com.aed.workflow.dto.WorkflowRuntimeInstanceView;
import com.aed.workflow.dto.WorkflowRuntimePageResult;
import com.aed.workflow.dto.WorkflowRuntimeStartRequest;
import com.aed.workflow.service.WorkflowRuntimeException;
import com.aed.workflow.service.WorkflowRuntimeService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.function.Supplier;

/**
 * 流程运行接口。按已发布流程开启实例，查询运行中和已结束实例，同意或拒绝当前待办，以及强制结束在途实例。
 * 流程设计在 {@link WorkflowDesignController}，旧的任务步骤审批在 {@link WorkflowController}，不要混用。
 *
 * <p>类级路径为 {@code /api/v1/workflow/Runtime}：第三段是模块名，第四段是类接口名。
 * 同意、拒绝、结束的方法路径是 {@code /instances/{id}/agree} 等，超过两层，因为动作必须落在指定运行实例上。
 * 业务失败返回 HTTP 200，响应体为 {@code ApiResponse.fail}。未认证 401、无权限 403 仍由安全过滤器处理。
 */
@RestController
@RequestMapping("/api/v1/workflow/Runtime")
public class WorkflowRuntimeController {

    private final WorkflowRuntimeService workflowRuntimeService;

    public WorkflowRuntimeController(WorkflowRuntimeService workflowRuntimeService) {
        this.workflowRuntimeService = workflowRuntimeService;
    }

    /**
     * 分页查询流程实例。登录即可。status 为空时只返回运行中。
     */
    @GetMapping("/instances")
    public ResponseEntity<ApiResponse<WorkflowRuntimePageResult>> page(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "pageSize", defaultValue = "15") int pageSize) {
        return execute(() -> workflowRuntimeService.page(keyword, status, page, pageSize));
    }

    /**
     * 开启已发布流程。登录即可。草稿或停用时业务失败。
     */
    @PostMapping("/instances")
    public ResponseEntity<ApiResponse<WorkflowRuntimeInstanceView>> start(
            @RequestBody(required = false) WorkflowRuntimeStartRequest request) {
        return execute(() -> workflowRuntimeService.start(request));
    }

    /**
     * 查询单个流程实例。登录即可。不存在时业务失败。
     */
    @GetMapping("/instances/{id}")
    public ResponseEntity<ApiResponse<WorkflowRuntimeInstanceView>> get(@PathVariable("id") String id) {
        return execute(() -> workflowRuntimeService.get(id));
    }

    /**
     * 同意当前待办。需要 workflow:approve，并且当前用户是办理人或任务尚未指定办理人。
     * 方法路径超过两层，动作挂在指定实例上。
     */
    @PreAuthorize("hasAuthority('workflow:approve')")
    @PostMapping("/instances/{id}/agree")
    public ResponseEntity<ApiResponse<WorkflowRuntimeInstanceView>> agree(
            @PathVariable("id") String id,
            @RequestBody(required = false) WorkflowRuntimeActionRequest request) {
        return execute(() -> workflowRuntimeService.agree(id,
                request == null ? null : request.getTaskId(),
                request == null ? null : request.getComment()));
    }

    /**
     * 拒绝当前待办。需要 workflow:approve，办理人规则与同意相同。
     * 方法路径超过两层，动作挂在指定实例上。
     */
    @PreAuthorize("hasAuthority('workflow:approve')")
    @PostMapping("/instances/{id}/reject")
    public ResponseEntity<ApiResponse<WorkflowRuntimeInstanceView>> reject(
            @PathVariable("id") String id,
            @RequestBody(required = false) WorkflowRuntimeActionRequest request) {
        return execute(() -> workflowRuntimeService.reject(id,
                request == null ? null : request.getTaskId(),
                request == null ? null : request.getComment()));
    }

    /**
     * 强制结束在途实例。发起人或具备 workflow:deploy 的用户可以结束。
     * 方法路径超过两层，动作挂在指定实例上。
     */
    @PostMapping("/instances/{id}/end")
    public ResponseEntity<ApiResponse<WorkflowRuntimeInstanceView>> end(
            @PathVariable("id") String id,
            @RequestBody(required = false) WorkflowRuntimeEndRequest request) {
        return execute(() -> workflowRuntimeService.end(id, request == null ? null : request.getReason()));
    }

    /**
     * 执行运行操作。业务异常返回 HTTP 200 的 {@code ApiResponse.fail}。
     * 未认证仍返回 HTTP 401。非法查询参数（如 {@code page=abc}）不进这里，仍由 Spring 返回 400。
     */
    private <T> ResponseEntity<ApiResponse<T>> execute(Supplier<T> action) {
        try {
            return ResponseEntity.ok(ApiResponse.ok(action.get()));
        } catch (WorkflowRuntimeException ex) {
            if (ex.getStatus() == 401) {
                return ResponseEntity.status(401).body(ApiResponse.fail(ex.getMessage()));
            }
            return ResponseEntity.ok(ApiResponse.fail(ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.ok(ApiResponse.fail(ex.getMessage()));
        }
    }
}
