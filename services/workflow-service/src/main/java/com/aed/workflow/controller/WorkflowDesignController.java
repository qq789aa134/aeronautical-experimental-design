package com.aed.workflow.controller;

import com.aed.common.web.ApiResponse;
import com.aed.workflow.dto.WorkflowDesignCopyRequest;
import com.aed.workflow.dto.WorkflowDesignCreateRequest;
import com.aed.workflow.dto.WorkflowDesignModelView;
import com.aed.workflow.dto.WorkflowDesignPageResult;
import com.aed.workflow.dto.WorkflowDesignPublishRequest;
import com.aed.workflow.dto.WorkflowDesignVersionView;
import com.aed.workflow.dto.WorkflowDesignXmlRequest;
import com.aed.workflow.service.WorkflowDesignException;
import com.aed.workflow.service.WorkflowDesignService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.function.Supplier;

/**
 * 工作流设计接口。只维护已经设计好的流程定义和 BPMN 版本。
 * 已发布流程的开启、办理和结束在 {@link WorkflowRuntimeController}，路径是 {@code /api/v1/workflow/Runtime}。
 * 审批执行、待办、任务办理仍在 {@link WorkflowController}，路径是 {@code /api/v1/workflows}。
 *
 * <p>类级路径为 {@code /api/v1/workflow/Design}：第三段是模块名，第四段是类接口名。
 * 方法路径一般一层、最多两层。复制、草稿、版本、发布、停用、启用挂在流程 id 下，超过两层，是既有特殊路径，本次不改方法地址。
 * 业务失败返回 HTTP 200，响应体为 {@code ApiResponse.fail}。未认证 401、无权限 403 仍由安全过滤器处理。
 */
@RestController
@RequestMapping("/api/v1/workflow/Design")
public class WorkflowDesignController {

    private final WorkflowDesignService workflowDesignService;

    public WorkflowDesignController(WorkflowDesignService workflowDesignService) {
        this.workflowDesignService = workflowDesignService;
    }

    /**
     * 查询已设计流程列表。登录即可，不返回 XML。
     */
    @GetMapping("/models")
    public ResponseEntity<ApiResponse<WorkflowDesignPageResult>> page(
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "pageSize", defaultValue = "15") int pageSize) {
        return execute(() -> workflowDesignService.page(keyword, status, page, pageSize));
    }

    /**
     * 新建流程定义，并创建版本 1 草稿。需要 workflow:model:add。
     */
    @PreAuthorize("hasAuthority('workflow:model:add')")
    @PostMapping("/models")
    public ResponseEntity<ApiResponse<WorkflowDesignModelView>> create(
            @RequestBody(required = false) WorkflowDesignCreateRequest request) {
        return execute(() -> workflowDesignService.create(request));
    }

    /**
     * 查询单个流程定义，不含 XML。不存在时业务失败。
     */
    @GetMapping("/models/{id}")
    public ResponseEntity<ApiResponse<WorkflowDesignModelView>> get(
            @PathVariable("id") String id) {
        return execute(() -> workflowDesignService.getModel(id));
    }

    /**
     * 复制流程定义。需要 workflow:model:add。副本带上源流程说明，并改写第一个 process id。
     */
    @PreAuthorize("hasAuthority('workflow:model:add')")
    @PostMapping("/models/{id}/copy")
    public ResponseEntity<ApiResponse<WorkflowDesignModelView>> copy(
            @PathVariable("id") String id,
            @RequestBody(required = false) WorkflowDesignCopyRequest request) {
        return execute(() -> workflowDesignService.copy(id, request));
    }

    /**
     * 删除从未发布过的流程及其版本。需要 workflow:model:delete。已发布过则业务失败。
     */
    @PreAuthorize("hasAuthority('workflow:model:delete')")
    @DeleteMapping("/models/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable("id") String id) {
        return execute(() -> {
            workflowDesignService.deleteModel(id);
            return null;
        });
    }

    /**
     * 查询版本列表，版本号从大到小，不返回 XML。
     */
    @GetMapping("/models/{id}/versions")
    public ResponseEntity<ApiResponse<List<WorkflowDesignVersionView>>> versions(
            @PathVariable("id") String id) {
        return execute(() -> workflowDesignService.listVersions(id));
    }

    /**
     * 读取单个版本，包含 XML。
     */
    @GetMapping("/models/{id}/versions/{versionId}")
    public ResponseEntity<ApiResponse<WorkflowDesignVersionView>> version(
            @PathVariable("id") String id,
            @PathVariable("versionId") String versionId) {
        return execute(() -> workflowDesignService.getVersion(id, versionId));
    }

    /**
     * 删除草稿版本。需要 workflow:model:delete。没有生效版本或不是草稿时业务失败。
     */
    @PreAuthorize("hasAuthority('workflow:model:delete')")
    @DeleteMapping("/models/{id}/versions/{versionId}")
    public ResponseEntity<ApiResponse<Void>> deleteVersion(
            @PathVariable("id") String id,
            @PathVariable("versionId") String versionId) {
        return execute(() -> {
            workflowDesignService.deleteDraftVersion(id, versionId);
            return null;
        });
    }

    /**
     * 确保当前流程有一份草稿，供设计页打开。需要 workflow:model:update。
     */
    @PreAuthorize("hasAuthority('workflow:model:update')")
    @PostMapping("/models/{id}/draft")
    public ResponseEntity<ApiResponse<WorkflowDesignVersionView>> draft(@PathVariable("id") String id) {
        return execute(() -> workflowDesignService.ensureDraft(id));
    }

    /**
     * 保存草稿 XML。需要 workflow:model:update。非草稿或 process id 不一致时业务失败。
     */
    @PreAuthorize("hasAuthority('workflow:model:update')")
    @PutMapping("/models/{id}/versions/{versionId}")
    public ResponseEntity<ApiResponse<WorkflowDesignVersionView>> save(
            @PathVariable("id") String id,
            @PathVariable("versionId") String versionId,
            @RequestBody(required = false) WorkflowDesignXmlRequest request) {
        return execute(() -> {
            if (request == null) {
                throw new WorkflowDesignException("请求体不能为空");
            }
            return workflowDesignService.saveXml(id, versionId, request.getXml());
        });
    }

    /**
     * 发布草稿到 Flowable。需要 workflow:deploy。
     */
    @PreAuthorize("hasAuthority('workflow:deploy')")
    @PostMapping("/models/{id}/versions/{versionId}/publish")
    public ResponseEntity<ApiResponse<WorkflowDesignVersionView>> publish(
            @PathVariable("id") String id,
            @PathVariable("versionId") String versionId,
            @RequestBody(required = false) WorkflowDesignPublishRequest request) {
        return execute(() -> {
            if (request == null) {
                throw new WorkflowDesignException("请求体不能为空");
            }
            return workflowDesignService.publish(id, versionId, request.getXml(), request.getRemark());
        });
    }

    /**
     * 停用已发布流程。需要 workflow:deploy。在途实例不随模型停用。
     */
    @PreAuthorize("hasAuthority('workflow:deploy')")
    @PostMapping("/models/{id}/suspend")
    public ResponseEntity<ApiResponse<WorkflowDesignModelView>> suspend(@PathVariable("id") String id) {
        return execute(() -> workflowDesignService.suspend(id));
    }

    /**
     * 启用已停用流程。需要 workflow:deploy。
     */
    @PreAuthorize("hasAuthority('workflow:deploy')")
    @PostMapping("/models/{id}/activate")
    public ResponseEntity<ApiResponse<WorkflowDesignModelView>> activate(@PathVariable("id") String id) {
        return execute(() -> workflowDesignService.activate(id));
    }

    /**
     * 执行设计操作。业务异常返回 HTTP 200 的 {@code ApiResponse.fail}，与其他业务接口一致。
     * 未认证仍返回 HTTP 401。非法查询参数（如 {@code page=abc}）不进这里，仍由 Spring 返回 400。
     */
    private <T> ResponseEntity<ApiResponse<T>> execute(Supplier<T> action) {
        try {
            return ResponseEntity.ok(ApiResponse.ok(action.get()));
        } catch (WorkflowDesignException ex) {
            if (ex.getStatus() == 401) {
                return ResponseEntity.status(401).body(ApiResponse.fail(ex.getMessage()));
            }
            return ResponseEntity.ok(ApiResponse.fail(ex.getMessage()));
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.ok(ApiResponse.fail(ex.getMessage()));
        }
    }
}
