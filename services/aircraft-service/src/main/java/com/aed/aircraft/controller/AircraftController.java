package com.aed.aircraft.controller;

import com.aed.aircraft.dto.AuthorizeModelUserRequest;
import com.aed.aircraft.entity.AircraftModelEntity;
import com.aed.aircraft.entity.AircraftModelUserEntity;
import com.aed.aircraft.entity.AircraftSpecificationEntity;
import com.aed.aircraft.entity.SubStructureEntity;
import com.aed.aircraft.service.AircraftDomainService;
import com.aed.common.web.ApiResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class AircraftController {

    private final AircraftDomainService aircraftDomainService;

    public AircraftController(AircraftDomainService aircraftDomainService) {
        this.aircraftDomainService = aircraftDomainService;
    }

    /** 查询机型列表（aircraft:query）。 */
    @PreAuthorize("hasAuthority('aircraft:query')")
    @GetMapping("/models")
    public ApiResponse<List<AircraftModelEntity>> listModels() {
        return ApiResponse.ok(aircraftDomainService.listModels());
    }

    /** 新建机型（aircraft:add）。 */
    @PreAuthorize("hasAuthority('aircraft:add')")
    @PostMapping("/models")
    public ApiResponse<AircraftModelEntity> createModel(@RequestBody AircraftModelEntity model) {
        return ApiResponse.ok(aircraftDomainService.createModel(model));
    }

    /** 修改机型信息（aircraft:update）。 */
    @PreAuthorize("hasAuthority('aircraft:update')")
    @PutMapping("/models/{id}")
    public ApiResponse<AircraftModelEntity> updateModel(@PathVariable("id") String id,
                                                        @RequestBody AircraftModelEntity model) {
        return ApiResponse.ok(aircraftDomainService.updateModel(id, model));
    }

    /**
     * 删除机型。若机型与用户存在授权关系，则拒绝删除并在 message 中返回原因。
     *
     * @param id 机型 ID
     */
    @PreAuthorize("hasAuthority('aircraft:delete')")
    @DeleteMapping("/models/{id}")
    public ApiResponse<Void> deleteModel(@PathVariable("id") String id) {
        try {
            aircraftDomainService.deleteModel(id);
            return ApiResponse.ok(null);
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /** 查询机型规格（aircraft:query）。 */
    @PreAuthorize("hasAuthority('aircraft:query')")
    @GetMapping("/models/{id}/specification")
    public ApiResponse<AircraftSpecificationEntity> getSpecification(@PathVariable("id") String id) {
        return ApiResponse.ok(aircraftDomainService.getSpecificationByModelId(id));
    }

    /** 查询机型分层结构树（structure:query）。 */
    @PreAuthorize("hasAuthority('structure:query')")
    @GetMapping("/structures/tree")
    public ApiResponse<List<SubStructureEntity>> getStructureTree(@RequestParam("modelId") String modelId) {
        return ApiResponse.ok(aircraftDomainService.listStructuresByModelId(modelId));
    }

    /**
     * 查询某机型已授权的用户列表。
     *
     * @param modelId 机型 ID
     * @return 授权关系列表
     */
    @PreAuthorize("hasAuthority('aircraft:grant')")
    @GetMapping("/models/{modelId}/users")
    public ApiResponse<List<AircraftModelUserEntity>> listAuthorizedUsers(@PathVariable("modelId") String modelId) {
        try {
            return ApiResponse.ok(aircraftDomainService.listAuthorizedUsers(modelId));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 批量给某机型添加授权用户。
     *
     * @param modelId 机型 ID
     * @param request 请求体，格式 {@code {"userIds":["...","..."]}}
     * @return 本次新增（或已存在）的授权关系列表
     */
    @PreAuthorize("hasAuthority('aircraft:grant')")
    @PostMapping("/models/{modelId}/users")
    public ApiResponse<List<AircraftModelUserEntity>> addAuthorizedUsers(@PathVariable("modelId") String modelId,
                                                                         @RequestBody AuthorizeModelUserRequest request) {
        try {
            return ApiResponse.ok(aircraftDomainService.addAuthorizedUsers(modelId, request.userIds()));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 批量移除某机型的授权用户。
     *
     * @param modelId 机型 ID
     * @param request 请求体，格式 {@code {"userIds":["...","..."]}}
     */
    @PreAuthorize("hasAuthority('aircraft:grant')")
    @DeleteMapping("/models/{modelId}/users")
    public ApiResponse<Void> removeAuthorizedUsers(@PathVariable("modelId") String modelId,
                                                   @RequestBody AuthorizeModelUserRequest request) {
        try {
            aircraftDomainService.removeAuthorizedUsers(modelId, request.userIds());
            return ApiResponse.ok(null);
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }
}
