package com.aed.aircraft.controller;

import com.aed.aircraft.dto.AddLineRequest;
import com.aed.aircraft.dto.AirStatusSyncRecord;
import com.aed.aircraft.dto.AirStatusSyncRequest;
import com.aed.aircraft.dto.DiagramGraphData;
import com.aed.aircraft.dto.DiagramSortieSummary;
import com.aed.aircraft.dto.FunTestItemPickerItem;
import com.aed.aircraft.dto.SaveNodeLayoutRequest;
import com.aed.aircraft.dto.StartupConditionCalculateRequest;
import com.aed.aircraft.service.DiagramDomainService;
import com.aed.common.web.ApiResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.CrossOrigin;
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

/**
 * 时序图控制器：全局图列表、查图、功能项选择、加前置关系、删线、飞机状态查询/同步、开工条件计算。
 * 统一返回 {@link ApiResponse}；业务校验失败时捕获 IllegalArgumentException 转为 success=false。
 */
@RestController
@RequestMapping("/api/v1/diagrams")
@CrossOrigin
public class AircraftDiagramController {

    private final DiagramDomainService diagramDomainService;

    public AircraftDiagramController(DiagramDomainService diagramDomainService) {
        this.diagramDomainService = diagramDomainService;
    }

    /**
     * 全局时序图列表：按架次统计图组/节点/连线数量。
     */
    @PreAuthorize("hasAuthority('diagram:query')")
    @GetMapping
    public ApiResponse<List<DiagramSortieSummary>> listSortieSummaries(
            @RequestParam(value = "modelId", required = false) String modelId) {
        try {
            return ApiResponse.ok(diagramDomainService.listSortieSummaries(modelId));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 查图：返回该（机型,架次）全部图组的节点与连线并集；
     * withStartupStatus=true 时附带已落库的开工条件计算结果（不重新计算）。
     */
    @PreAuthorize("hasAuthority('diagram:query')")
    @GetMapping("/graph")
    public ApiResponse<DiagramGraphData> getGraph(
            @RequestParam(value = "modelId", required = false) String modelId,
            @RequestParam(value = "sortie", required = false) String sortie,
            @RequestParam(value = "withStartupStatus", required = false, defaultValue = "false") boolean withStartupStatus) {
        try {
            return ApiResponse.ok(diagramDomainService.getGraph(modelId, sortie, withStartupStatus));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 功能项选择列表：已发布、validity 架次范围匹配，可按名称/编号模糊过滤。
     */
    @PreAuthorize("hasAuthority('diagram:query')")
    @GetMapping("/fun-test-items")
    public ApiResponse<List<FunTestItemPickerItem>> listFunTestItems(
            @RequestParam(value = "modelId", required = false) String modelId,
            @RequestParam(value = "sortie", required = false) String sortie,
            @RequestParam(value = "name", required = false) String name) {
        try {
            return ApiResponse.ok(diagramDomainService.listFunTestItems(modelId, sortie, name));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 加前置关系（旧 beforeFunTest）：成功后返回该（机型,架次）的图快照。
     */
    @PreAuthorize("hasAuthority('diagram:add')")
    @PostMapping("/lines")
    public ApiResponse<DiagramGraphData> addLine(
            @RequestBody(required = false) AddLineRequest request) {
        try {
            return ApiResponse.ok(diagramDomainService.addLine(request));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 删线（旧 removeFunItem）：成功后返回该（机型,架次）的图快照。
     */
    @PreAuthorize("hasAuthority('diagram:delete')")
    @DeleteMapping("/lines/{lineId}")
    public ApiResponse<DiagramGraphData> deleteLine(@PathVariable("lineId") String lineId) {
        try {
            return ApiResponse.ok(diagramDomainService.deleteLine(lineId));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 保存节点布局：更新该（机型,架次）下各功能项节点的画布左上角坐标（仅坐标，不动连线与开工条件结果）。
     */
    @PreAuthorize("hasAuthority('diagram:add')")
    @PutMapping("/layout")
    public ApiResponse<Void> saveNodeLayout(
            @RequestBody(required = false) SaveNodeLayoutRequest request) {
        try {
            diagramDomainService.saveNodeLayout(request);
            return new ApiResponse<>(true, null, "保存成功！");
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 飞机状态总表：按机型编码与架次查询同步落库的装机清单。
     */
    @PreAuthorize("hasAuthority('diagram:query')")
    @GetMapping("/air-status")
    public ApiResponse<List<AirStatusSyncRecord>> getAirStatus(
            @RequestParam(value = "modelCode", required = false) String modelCode,
            @RequestParam(value = "sortie", required = false) String sortie) {
        try {
            return ApiResponse.ok(diagramDomainService.getAirStatus(modelCode, sortie));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 第三方同步飞机状态（Mock）：按（机型编码,架次）全量刷新装机清单。
     */
    @PreAuthorize("hasAuthority('diagram:calculate')")
    @PostMapping("/air-status/sync")
    public ApiResponse<Void> syncAirStatus(
            @RequestBody(required = false) AirStatusSyncRequest request) {
        try {
            String message = diagramDomainService.syncAirStatus(
                    request == null ? null : request.modelCode(),
                    request == null ? null : request.sortie());
            return new ApiResponse<>(true, null, message);
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 开工条件计算（旧 countDirgram）：结果落库后返回带 satisfied 的图快照。
     */
    @PreAuthorize("hasAuthority('diagram:calculate')")
    @PostMapping("/startup-conditions/calculate")
    public ApiResponse<DiagramGraphData> calculate(
            @RequestBody(required = false) StartupConditionCalculateRequest request) {
        try {
            return ApiResponse.ok(diagramDomainService.calculate(request));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }
}
