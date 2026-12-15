package com.aed.aircraft.controller;

import com.aed.aircraft.dto.PartSyncRequest;
import com.aed.aircraft.dto.PartTreeNode;
import com.aed.aircraft.dto.PartTreeTrimRequest;
import com.aed.aircraft.entity.AircraftModelPartEntity;
import com.aed.aircraft.service.AircraftModelPartDomainService;
import com.aed.common.web.ApiResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class AircraftModelPartController {

    private final AircraftModelPartDomainService partDomainService;

    public AircraftModelPartController(AircraftModelPartDomainService partDomainService) {
        this.partDomainService = partDomainService;
    }

    /**
     * 查询结构部件列表，可选按机型过滤。
     */
    @PreAuthorize("hasAuthority('part:query')")
    @GetMapping("/parts")
    public ApiResponse<List<AircraftModelPartEntity>> listParts(
            @RequestParam(value = "modelId", required = false) String modelId) {
        return ApiResponse.ok(partDomainService.listParts(modelId));
    }

    /**
     * 查询某机型下的结构部件树。
     */
    @PreAuthorize("hasAuthority('part:query')")
    @GetMapping("/parts/tree")
    public ApiResponse<List<PartTreeNode>> listPartTree(@RequestParam("modelId") String modelId) {
        return ApiResponse.ok(partDomainService.listPartTree(modelId));
    }

    /**
     * 按 ID 查询结构部件。
     */
    @PreAuthorize("hasAuthority('part:query')")
    @GetMapping("/parts/{id}")
    public ApiResponse<AircraftModelPartEntity> getPart(@PathVariable("id") String id) {
        return ApiResponse.ok(partDomainService.getPart(id));
    }

    /**
     * 新建结构部件。
     */
    @PreAuthorize("hasAuthority('part:add')")
    @PostMapping("/parts")
    public ApiResponse<AircraftModelPartEntity> createPart(@RequestBody AircraftModelPartEntity part) {
        try {
            return ApiResponse.ok(partDomainService.createPart(part));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 更新结构部件。
     */
    @PreAuthorize("hasAuthority('part:update')")
    @PutMapping("/parts/{id}")
    public ApiResponse<AircraftModelPartEntity> updatePart(@PathVariable("id") String id,
                                                           @RequestBody AircraftModelPartEntity part) {
        try {
            return ApiResponse.ok(partDomainService.updatePart(id, part));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 删除结构部件；存在子部件时拒绝删除并在 message 中返回原因。
     */
    @PreAuthorize("hasAuthority('part:delete')")
    @DeleteMapping("/parts/{id}")
    public ApiResponse<Void> deletePart(@PathVariable("id") String id) {
        try {
            partDomainService.deletePart(id);
            return ApiResponse.ok(null);
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 裁剪机型结构树：以提交的结构树为主要结构落库，剔除原结构中不存在的节点；
     * 提交树中新增的节点忽略，提交树不允许为空。返回裁剪后的结构树。
     */
    @PreAuthorize("hasAuthority('part:trim')")
    @PostMapping("/parts/trim")
    public ApiResponse<List<PartTreeNode>> trimPartTree(@RequestBody PartTreeTrimRequest request) {
        try {
            return ApiResponse.ok(partDomainService.trimPartTree(request));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 同步机型结构：按机型编号调用第三方（当前为内部模拟数据）获取结构树，
     * 整体替换本系统结构；第三方返回多个结构实体时不执行同步。返回同步后的结构树。
     */
    @PreAuthorize("hasAuthority('part:sync')")
    @PostMapping("/parts/sync")
    public ApiResponse<List<PartTreeNode>> syncPartStructure(@RequestBody PartSyncRequest request) {
        try {
            return ApiResponse.ok(partDomainService.syncPartStructure(request));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }
}
