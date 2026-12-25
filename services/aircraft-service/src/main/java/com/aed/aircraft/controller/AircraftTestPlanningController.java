package com.aed.aircraft.controller;

import com.aed.aircraft.dto.AircraftFunItemConstraintDetail;
import com.aed.aircraft.dto.AircraftFunItemConstraintSaveRequest;
import com.aed.aircraft.dto.AircraftFunItemPdfExportRequest;
import com.aed.aircraft.dto.AircraftFunItemPdfExportResult;
import com.aed.aircraft.dto.AircraftTestPlanningTreeNode;
import com.aed.aircraft.dto.ReuseFunTestPointRequest;
import com.aed.aircraft.dto.SortRequest;
import com.aed.aircraft.entity.AircraftFunTestItemEntity;
import com.aed.aircraft.entity.AircraftFunTestPointEntity;
import com.aed.aircraft.entity.AircraftTestItemEntity;
import com.aed.aircraft.pdf.PdfExportConcurrencyLimiter;
import com.aed.aircraft.pdf.PdfExportHttpException;
import com.aed.aircraft.pdf.PdfExportPermit;
import com.aed.aircraft.pdf.PdfExportRejectedException;
import com.aed.aircraft.service.AircraftFunItemConstraintDomainService;
import com.aed.aircraft.service.AircraftFunItemPdfExportDomainService;
import com.aed.aircraft.service.AircraftFunTestItemDomainService;
import com.aed.aircraft.service.AircraftFunTestPointDomainService;
import com.aed.aircraft.service.AircraftTestItemDomainService;
import com.aed.aircraft.service.AircraftTestPlanningTreeDomainService;
import com.aed.common.web.ApiResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.context.request.async.AsyncWebRequest;
import org.springframework.web.context.request.async.CallableProcessingInterceptor;
import org.springframework.web.context.request.async.WebAsyncManager;
import org.springframework.web.context.request.async.WebAsyncUtils;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Supplier;

/**
 * 试验视图规划控制器：树查询、试验项、功能项、功能点的全部接口。
 */
@RestController
@RequestMapping("/api/v1")
public class AircraftTestPlanningController {

    private final AircraftTestPlanningTreeDomainService treeDomainService;
    private final AircraftTestItemDomainService testItemDomainService;
    private final AircraftFunTestItemDomainService funTestItemDomainService;
    private final AircraftFunTestPointDomainService funTestPointDomainService;
    private final AircraftFunItemConstraintDomainService constraintDomainService;
    private final AircraftFunItemPdfExportDomainService pdfExportDomainService;
    private final PdfExportConcurrencyLimiter pdfExportLimiter;
    private final ObjectMapper objectMapper;

    public AircraftTestPlanningController(AircraftTestPlanningTreeDomainService treeDomainService,
                                          AircraftTestItemDomainService testItemDomainService,
                                          AircraftFunTestItemDomainService funTestItemDomainService,
                                          AircraftFunTestPointDomainService funTestPointDomainService,
                                          AircraftFunItemConstraintDomainService constraintDomainService,
                                          AircraftFunItemPdfExportDomainService pdfExportDomainService,
                                          PdfExportConcurrencyLimiter pdfExportLimiter,
                                          ObjectMapper objectMapper) {
        this.treeDomainService = treeDomainService;
        this.testItemDomainService = testItemDomainService;
        this.funTestItemDomainService = funTestItemDomainService;
        this.funTestPointDomainService = funTestPointDomainService;
        this.constraintDomainService = constraintDomainService;
        this.pdfExportDomainService = pdfExportDomainService;
        this.pdfExportLimiter = pdfExportLimiter;
        this.objectMapper = objectMapper;
    }

    /**
     * 查询试验视图规划树（机型 → 结构部件 → 试验项 → 功能项）。
     */
    @PreAuthorize("hasAuthority('testplan:query')")
    @GetMapping("/test-planning/tree")
    public ApiResponse<List<AircraftTestPlanningTreeNode>> getTestPlanningTree(
            @RequestParam(value = "modelId", required = false) String modelId) {
        try {
            return ApiResponse.ok(treeDomainService.listTree(modelId));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 查询试验项列表，可按机型、所属结构部件、名称（模糊）与发布状态过滤。
     */
    @PreAuthorize("hasAuthority('testplan:query')")
    @GetMapping("/test-planning/test-items")
    public ApiResponse<List<AircraftTestItemEntity>> listTestItems(
            @RequestParam(value = "modelId", required = false) String modelId,
            @RequestParam(value = "partId", required = false) String partId,
            @RequestParam(value = "name", required = false) String name,
            @RequestParam(value = "releaseState", required = false) String releaseState) {
        return ApiResponse.ok(testItemDomainService.listTestItems(modelId, partId, name, releaseState));
    }

    /**
     * 新建试验项，挂接到结构部件。
     */
    @PreAuthorize("hasAuthority('testplan:add')")
    @PostMapping("/test-planning/test-items")
    public ApiResponse<AircraftTestItemEntity> createTestItem(@RequestBody AircraftTestItemEntity item) {
        try {
            return ApiResponse.ok(testItemDomainService.createTestItem(item));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 按 ID 查询试验项详情。
     */
    @PreAuthorize("hasAuthority('testplan:query')")
    @GetMapping("/test-planning/test-items/{id}")
    public ApiResponse<AircraftTestItemEntity> getTestItem(@PathVariable("id") String id) {
        try {
            return ApiResponse.ok(testItemDomainService.getTestItem(id));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 更新试验项；仅未发布可更新。
     */
    @PreAuthorize("hasAuthority('testplan:update')")
    @PutMapping("/test-planning/test-items/{id}")
    public ApiResponse<AircraftTestItemEntity> updateTestItem(@PathVariable("id") String id,
                                                              @RequestBody AircraftTestItemEntity item) {
        try {
            return ApiResponse.ok(testItemDomainService.updateTestItem(id, item));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 删除试验项；已发布或存在功能项时拒绝删除并在 message 中返回原因。
     */
    @PreAuthorize("hasAuthority('testplan:delete')")
    @DeleteMapping("/test-planning/test-items/{id}")
    public ApiResponse<Void> deleteTestItem(@PathVariable("id") String id) {
        try {
            testItemDomainService.deleteTestItem(id);
            return ApiResponse.ok(null);
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 发布试验项（直接置为已发布；不级联其下功能项）。请求体可空，可携带 releasedBy。
     * 发布成功后异步投递 RabbitMQ 启动流程命令，调用方仍立即拿到已发布实体。
     */
    @PreAuthorize("hasAuthority('testplan:release')")
    @PostMapping("/test-planning/test-items/{id}/release")
    public ApiResponse<AircraftTestItemEntity> releaseTestItem(@PathVariable("id") String id,
                                                               @RequestBody(required = false) AircraftTestItemEntity request) {
        try {
            String releasedBy = request == null ? null : request.getReleasedBy();
            return ApiResponse.ok(testItemDomainService.releaseTestItem(id, releasedBy));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 撤回试验项（置回未发布；不联动其下功能项）。同时把审批状态回到 none。
     */
    @PreAuthorize("hasAuthority('testplan:release')")
    @PostMapping("/test-planning/test-items/{id}/recall")
    public ApiResponse<AircraftTestItemEntity> recallTestItem(@PathVariable("id") String id) {
        try {
            return ApiResponse.ok(testItemDomainService.recallTestItem(id));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 查询功能项列表，可按所属试验项、机型、名称（模糊）与发布状态过滤。
     */
    @PreAuthorize("hasAuthority('testplan:query')")
    @GetMapping("/test-planning/fun-test-items")
    public ApiResponse<List<AircraftFunTestItemEntity>> listFunTestItems(
            @RequestParam(value = "testItemId", required = false) String testItemId,
            @RequestParam(value = "modelId", required = false) String modelId,
            @RequestParam(value = "name", required = false) String name,
            @RequestParam(value = "releaseState", required = false) String releaseState) {
        return ApiResponse.ok(funTestItemDomainService.listFunTestItems(testItemId, modelId, name, releaseState));
    }

    /**
     * 新建功能项，挂接到试验项；所属试验项必须已发布。
     */
    @PreAuthorize("hasAuthority('testplan:add')")
    @PostMapping("/test-planning/fun-test-items")
    public ApiResponse<AircraftFunTestItemEntity> createFunTestItem(@RequestBody AircraftFunTestItemEntity item) {
        try {
            return ApiResponse.ok(funTestItemDomainService.createFunTestItem(item));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 按 ID 查询功能项详情。
     */
    @PreAuthorize("hasAuthority('testplan:query')")
    @GetMapping("/test-planning/fun-test-items/{id}")
    public ApiResponse<AircraftFunTestItemEntity> getFunTestItem(@PathVariable("id") String id) {
        try {
            return ApiResponse.ok(funTestItemDomainService.getFunTestItem(id));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 更新功能项；仅未发布可更新。
     */
    @PreAuthorize("hasAuthority('testplan:update')")
    @PutMapping("/test-planning/fun-test-items/{id}")
    public ApiResponse<AircraftFunTestItemEntity> updateFunTestItem(@PathVariable("id") String id,
                                                                    @RequestBody AircraftFunTestItemEntity item) {
        try {
            return ApiResponse.ok(funTestItemDomainService.updateFunTestItem(id, item));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 删除功能项；已发布或存在功能点时拒绝删除并在 message 中返回原因。
     */
    @PreAuthorize("hasAuthority('testplan:delete')")
    @DeleteMapping("/test-planning/fun-test-items/{id}")
    public ApiResponse<Void> deleteFunTestItem(@PathVariable("id") String id) {
        try {
            funTestItemDomainService.deleteFunTestItem(id);
            return ApiResponse.ok(null);
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 发布功能项：校验实施单位后置为已发布并级联发布其下功能点。
     * 请求体可空，可携带 releasedBy。
     */
    @PreAuthorize("hasAuthority('testplan:release')")
    @PostMapping("/test-planning/fun-test-items/{id}/release")
    public ApiResponse<AircraftFunTestItemEntity> releaseFunTestItem(@PathVariable("id") String id,
                                                                     @RequestBody(required = false) AircraftFunTestItemEntity request) {
        try {
            String releasedBy = request == null ? null : request.getReleasedBy();
            return ApiResponse.ok(funTestItemDomainService.releaseFunTestItem(id, releasedBy));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 撤回功能项（置回未发布，并级联撤回其下已发布的功能点）。
     */
    @PreAuthorize("hasAuthority('testplan:release')")
    @PostMapping("/test-planning/fun-test-items/{id}/recall")
    public ApiResponse<AircraftFunTestItemEntity> recallFunTestItem(@PathVariable("id") String id) {
        try {
            return ApiResponse.ok(funTestItemDomainService.recallFunTestItem(id));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 功能项排序：批量保存列表内 sindex（序号）。
     */
    @PreAuthorize("hasAuthority('testplan:update')")
    @PostMapping("/test-planning/fun-test-items/sort")
    public ApiResponse<Void> sortFunTestItems(@RequestBody SortRequest request) {
        try {
            funTestItemDomainService.sortFunTestItems(request);
            return ApiResponse.ok(null);
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 导出单个功能项 PDF 文档：功能项表单属性、功能项约束条件（含图片/附件清单）、
     * 其下功能点表单属性与各功能点约束条件（含图片/附件清单）。
     * 成功时以分块流写出 application/pdf，不在内存中保留整份文件字节。
     * 功能项不存在返回 404；线程池已满或堆内存超过暂停阈值返回 503，均为统一错误结构。
     * 路径超过两层：存量下载子资源，保持原路径。
     * 返回类型必须声明为 {@link ResponseEntity}{@code <StreamingResponseBody>}（不能用通配符），
     * 否则 Spring 无法识别流式返回值处理器，会按普通对象序列化导致 500。
     */
    @PreAuthorize("hasAuthority('testplan:query')")
    @GetMapping("/test-planning/fun-test-items/{id}/export-pdf")
    public ResponseEntity<StreamingResponseBody> exportFunTestItemPdf(@PathVariable("id") String id) {
        return streamPdf(() -> pdfExportDomainService.prepareFunItemPdf(id), HttpStatus.NOT_FOUND);
    }

    /**
     * 批量导出功能项 PDF 文档：ids 为一个或多个功能项主键 ID，按数组顺序合并为一份 PDF
     * （每个功能项从新页开始，重复 ID 去重，任一不存在整批失败）。
     * 成功时以分块流写出 application/pdf。参数错误返回 400；过载返回 503，均为统一错误结构。
     * 返回类型必须声明为 {@link ResponseEntity}{@code <StreamingResponseBody>}（不能用通配符）。
     */
    @PreAuthorize("hasAuthority('testplan:query')")
    @PostMapping("/test-planning/fun-test-items/export-pdf")
    public ResponseEntity<StreamingResponseBody> exportFunTestItemsPdf(@RequestBody AircraftFunItemPdfExportRequest request) {
        return streamPdf(
                () -> pdfExportDomainService.prepareFunItemsPdf(request == null ? null : request.getIds()),
                HttpStatus.BAD_REQUEST);
    }

    /**
     * 先做并发准入，再准备 PDF，最后由导出线程池把 PDF 直接写入响应流。
     * 校验失败或过载时抛出 {@link PdfExportHttpException}，由 {@link #handlePdfExportError} 转为统一错误 JSON。
     * 许可在工作线程渲染结束时释放；异步请求未把任务交给线程池就结束时，由回调兜底释放。
     */
    private ResponseEntity<StreamingResponseBody> streamPdf(Supplier<AircraftFunItemPdfExportResult> prepare,
                                                            HttpStatus clientErrorStatus) {
        PdfExportPermit permit;
        try {
            permit = pdfExportLimiter.acquire();
        } catch (PdfExportRejectedException ex) {
            throw new PdfExportHttpException(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage(), 10);
        }
        armAsyncCleanup(permit);
        AircraftFunItemPdfExportResult prepared;
        try {
            prepared = prepare.get();
            pdfExportLimiter.ensureMemoryAvailable();
        } catch (PdfExportRejectedException ex) {
            permit.release();
            throw new PdfExportHttpException(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage(), 10);
        } catch (IllegalArgumentException ex) {
            permit.release();
            throw new PdfExportHttpException(clientErrorStatus, ex.getMessage(), null);
        } catch (RuntimeException ex) {
            permit.release();
            throw ex;
        }
        StreamingResponseBody body = outputStream -> pdfExportLimiter.writeOnPool(permit,
                () -> pdfExportDomainService.writePdf(prepared, outputStream));
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, contentDisposition(prepared))
                .body(body);
    }

    /**
     * PDF 导出错误统一响应：指定状态码 + ApiResponse JSON；503 时带 Retry-After 提示稍后重试。
     */
    @ExceptionHandler(PdfExportHttpException.class)
    public ResponseEntity<byte[]> handlePdfExportError(PdfExportHttpException ex) {
        try {
            byte[] body = objectMapper.writeValueAsBytes(ApiResponse.fail(ex.getMessage()));
            ResponseEntity.BodyBuilder builder = ResponseEntity.status(ex.getStatus())
                    .contentType(MediaType.APPLICATION_JSON);
            if (ex.getRetryAfterSeconds() != null) {
                builder.header(HttpHeaders.RETRY_AFTER, String.valueOf(ex.getRetryAfterSeconds()));
            }
            return builder.body(body);
        } catch (Exception writeEx) {
            return ResponseEntity.status(ex.getStatus()).build();
        }
    }

    /**
     * 为本次导出设置异步超时，并在异步结束时释放尚未交给线程池的许可。
     */
    private void armAsyncCleanup(PdfExportPermit permit) {
        ServletRequestAttributes attributes =
                (ServletRequestAttributes) RequestContextHolder.currentRequestAttributes();
        WebAsyncManager manager = WebAsyncUtils.getAsyncManager(attributes.getRequest());
        AsyncWebRequest asyncRequest = manager.getAsyncWebRequest();
        if (asyncRequest != null) {
            asyncRequest.setTimeout(pdfExportLimiter.asyncTimeoutMillis());
            asyncRequest.addCompletionHandler(permit::releaseIfNotHandedToPool);
        }
        manager.registerCallableInterceptor("pdf-export-permit", new CallableProcessingInterceptor() {
            @Override
            public <T> void afterCompletion(NativeWebRequest request, Callable<T> task) {
                permit.releaseIfNotHandedToPool();
            }
        });
    }

    /**
     * 组装下载文件名响应头：filename 为 ASCII 兜底名，filename* 为 UTF-8 编码的中文展示名。
     */
    private String contentDisposition(AircraftFunItemPdfExportResult result) {
        String encoded = UriUtils.encode(result.filename(), StandardCharsets.UTF_8);
        return "attachment; filename=\"" + result.fallbackFilename() + "\"; filename*=UTF-8''" + encoded;
    }

    /**
     * 查询功能点列表，可按所属功能项、所属试验项、名称（模糊）与发布状态过滤。
     */
    @PreAuthorize("hasAuthority('testplan:query')")
    @GetMapping("/test-planning/fun-test-points")
    public ApiResponse<List<AircraftFunTestPointEntity>> listFunTestPoints(
            @RequestParam(value = "funTestItemId", required = false) String funTestItemId,
            @RequestParam(value = "testItemId", required = false) String testItemId,
            @RequestParam(value = "name", required = false) String name,
            @RequestParam(value = "releaseState", required = false) String releaseState) {
        return ApiResponse.ok(funTestPointDomainService.listFunTestPoints(funTestItemId, testItemId, name, releaseState));
    }

    /**
     * 新建功能点，挂接到功能项。
     */
    @PreAuthorize("hasAuthority('testplan:add')")
    @PostMapping("/test-planning/fun-test-points")
    public ApiResponse<AircraftFunTestPointEntity> createFunTestPoint(@RequestBody AircraftFunTestPointEntity point) {
        try {
            return ApiResponse.ok(funTestPointDomainService.createFunTestPoint(point));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 按 ID 查询功能点详情。
     */
    @PreAuthorize("hasAuthority('testplan:query')")
    @GetMapping("/test-planning/fun-test-points/{id}")
    public ApiResponse<AircraftFunTestPointEntity> getFunTestPoint(@PathVariable("id") String id) {
        try {
            return ApiResponse.ok(funTestPointDomainService.getFunTestPoint(id));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 更新功能点；仅未发布可更新。
     */
    @PreAuthorize("hasAuthority('testplan:update')")
    @PutMapping("/test-planning/fun-test-points/{id}")
    public ApiResponse<AircraftFunTestPointEntity> updateFunTestPoint(@PathVariable("id") String id,
                                                                      @RequestBody AircraftFunTestPointEntity point) {
        try {
            return ApiResponse.ok(funTestPointDomainService.updateFunTestPoint(id, point));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 删除功能点；已发布时拒绝删除并在 message 中返回原因。
     */
    @PreAuthorize("hasAuthority('testplan:delete')")
    @DeleteMapping("/test-planning/fun-test-points/{id}")
    public ApiResponse<Void> deleteFunTestPoint(@PathVariable("id") String id) {
        try {
            funTestPointDomainService.deleteFunTestPoint(id);
            return ApiResponse.ok(null);
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 功能点排序：批量保存列表内 sindex（序号）。
     */
    @PreAuthorize("hasAuthority('testplan:update')")
    @PostMapping("/test-planning/fun-test-points/sort")
    public ApiResponse<Void> sortFunTestPoints(@RequestBody SortRequest request) {
        try {
            funTestPointDomainService.sortFunTestPoints(request);
            return ApiResponse.ok(null);
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 发布功能点：校验所属功能项已发布后直接置为已发布（用于已发布功能项下新增功能点的发布）。
     * 请求体可空，可携带 releasedBy。
     */
    @PreAuthorize("hasAuthority('testplan:release')")
    @PostMapping("/test-planning/fun-test-points/{id}/release")
    public ApiResponse<AircraftFunTestPointEntity> releaseFunTestPoint(@PathVariable("id") String id,
                                                                       @RequestBody(required = false) AircraftFunTestPointEntity request) {
        try {
            String releasedBy = request == null ? null : request.getReleasedBy();
            return ApiResponse.ok(funTestPointDomainService.releaseFunTestPoint(id, releasedBy));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 撤回功能点（置回未发布）。
     */
    @PreAuthorize("hasAuthority('testplan:release')")
    @PostMapping("/test-planning/fun-test-points/{id}/recall")
    public ApiResponse<AircraftFunTestPointEntity> recallFunTestPoint(@PathVariable("id") String id) {
        try {
            return ApiResponse.ok(funTestPointDomainService.recallFunTestPoint(id));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 功能点复用：把源功能点复制到目标功能项下（连同约束条件与图片/附件文件）。
     */
    @PreAuthorize("hasAuthority('testplan:add')")
    @PostMapping("/test-planning/fun-test-points/reuse")
    public ApiResponse<AircraftFunTestPointEntity> reuseFunTestPoint(@RequestBody ReuseFunTestPointRequest request) {
        try {
            return ApiResponse.ok(funTestPointDomainService.reuseFunTestPoint(
                    request == null ? null : request.sourcePointId(),
                    request == null ? null : request.targetFunItemId()));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 查询约束条件列表（试验要求）：按关联功能项/功能点查询，sortNo 升序，含 images/attachments 文件引用。
     */
    @PreAuthorize("hasAuthority('testplan:query')")
    @GetMapping("/constraint/list")
    public ApiResponse<List<AircraftFunItemConstraintDetail>> listConstraints(
            @RequestParam(value = "funItemId") String funItemId,
            @RequestParam(value = "funItemType") String funItemType) {
        try {
            return ApiResponse.ok(constraintDomainService.listConstraints(funItemId, funItemType));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 新增约束条件；sortNo 缺省时取同关联对象下 max(sortNo)+1，文件按数组顺序写入子表。
     */
    @PreAuthorize("hasAuthority('testplan:add')")
    @PostMapping("/constraint")
    public ApiResponse<AircraftFunItemConstraintDetail> createConstraint(
            @RequestBody AircraftFunItemConstraintSaveRequest request) {
        try {
            return ApiResponse.ok(constraintDomainService.createConstraint(request));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 编辑约束条件：支持修改全部字段（含 sortNo）；图片/附件按提交数组全量覆盖。
     */
    @PreAuthorize("hasAuthority('testplan:update')")
    @PutMapping("/constraint/{id}")
    public ApiResponse<AircraftFunItemConstraintDetail> updateConstraint(
            @PathVariable("id") String id,
            @RequestBody AircraftFunItemConstraintSaveRequest request) {
        try {
            return ApiResponse.ok(constraintDomainService.updateConstraint(id, request));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 删除约束条件：级联删除文件子表，同关联对象下剩余记录序号重排为 1..n，文件实体异步清理。
     */
    @PreAuthorize("hasAuthority('testplan:delete')")
    @DeleteMapping("/constraint/{id}")
    public ApiResponse<Void> deleteConstraint(@PathVariable("id") String id) {
        try {
            constraintDomainService.deleteConstraint(id);
            return ApiResponse.ok(null);
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }
}
