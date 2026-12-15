package com.aed.workflow.controller;

import com.aed.common.web.ApiResponse;
import com.aed.workflow.entity.TaskApprovalStepEntity;
import com.aed.workflow.service.WorkflowDomainService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 审批执行接口：classpath 流程部署、待办、通过和驳回。
 * 工作流设计（流程定义与版本）在 {@link WorkflowDesignController}，不要把两类接口混在一起。
 */
@RestController
@RequestMapping("/api/v1/workflows")
public class WorkflowController {
    private final WorkflowDomainService workflowDomainService;

    public WorkflowController(WorkflowDomainService workflowDomainService) {
        this.workflowDomainService = workflowDomainService;
    }

    /**
     * 部署流程定义（workflow:deploy）。
     */
    @PreAuthorize("hasAuthority('workflow:deploy')")
    @PostMapping("/definitions/deploy")
    public ApiResponse<Map<String, String>> deployDefinition() {
        return ApiResponse.ok(workflowDomainService.deployDefinition());
    }

    /**
     * 查询待审批步骤（workflow:todo）。
     */
    @PreAuthorize("hasAuthority('workflow:todo')")
    @GetMapping("/tasks/todo")
    public ApiResponse<List<TaskApprovalStepEntity>> todo() {
        return ApiResponse.ok(workflowDomainService.getTodoSteps());
    }

    /**
     * 审批通过（workflow:approve）。当前用户须具备该步骤的审批角色且为指定审批人。
     */
    @PreAuthorize("hasAuthority('workflow:approve')")
    @PostMapping("/tasks/{stepUid}/approve")
    public ApiResponse<TaskApprovalStepEntity> approve(@PathVariable String stepUid,
                                                       @RequestBody(required = false) Map<String, String> body) {
        String comment = body == null ? null : body.get("comment");
        try {
            return ApiResponse.ok(workflowDomainService.approve(stepUid, comment));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 审批驳回（workflow:approve）。当前用户须具备该步骤的审批角色且为指定审批人。
     */
    @PreAuthorize("hasAuthority('workflow:approve')")
    @PostMapping("/tasks/{stepUid}/reject")
    public ApiResponse<TaskApprovalStepEntity> reject(@PathVariable String stepUid,
                                                      @RequestBody(required = false) Map<String, String> body) {
        String comment = body == null ? null : body.get("comment");
        try {
            return ApiResponse.ok(workflowDomainService.reject(stepUid, comment));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }
}
