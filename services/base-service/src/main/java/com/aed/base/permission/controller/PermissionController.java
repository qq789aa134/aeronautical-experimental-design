package com.aed.base.permission.controller;

import com.aed.base.permission.entity.PermissionEntity;
import com.aed.base.permission.service.PermissionDomainService;
import com.aed.common.web.ApiResponse;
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

/**
 * 权限点接口，对应表 {@code sys_permission}。
 *
 * <p>类级路径为 {@code /api/v1/base/Permission}：第三段是模块接口名，第四段是类接口名。
 * 方法路径一层。业务失败返回 HTTP 200，响应体为 {@code ApiResponse.fail}。
 * 未认证 401、无权限 403 由安全过滤器处理。
 */
@RestController
@RequestMapping("/api/v1/base/Permission")
public class PermissionController {

    private final PermissionDomainService permissionDomainService;

    public PermissionController(PermissionDomainService permissionDomainService) {
        this.permissionDomainService = permissionDomainService;
    }

    /**
     * 查询权限点列表（permission:query）。可按编码、名称包含匹配，按模块精确匹配，不分页。
     *
     * @param code   权限编码，可空
     * @param name   权限名称，可空
     * @param module 所属模块，可空
     * @return 权限点列表
     */
    @PreAuthorize("hasAuthority('permission:query')")
    @GetMapping
    public ApiResponse<List<PermissionEntity>> listPermissions(
            @RequestParam(value = "code", required = false) String code,
            @RequestParam(value = "name", required = false) String name,
            @RequestParam(value = "module", required = false) String module) {
        return ApiResponse.ok(permissionDomainService.listPermissions(code, name, module));
    }

    /**
     * 按 ID 查询权限点详情（permission:query）。
     *
     * @param id 权限点 ID
     * @return 权限点实体
     */
    @PreAuthorize("hasAuthority('permission:query')")
    @GetMapping("/{id}")
    public ApiResponse<PermissionEntity> getPermission(@PathVariable("id") String id) {
        try {
            return ApiResponse.ok(permissionDomainService.getPermission(id));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 新增权限点（permission:add）。
     *
     * @param permission 权限点实体
     * @return 入库后的权限点实体
     */
    @PreAuthorize("hasAuthority('permission:add')")
    @PostMapping
    public ApiResponse<PermissionEntity> createPermission(@RequestBody PermissionEntity permission) {
        try {
            return ApiResponse.ok(permissionDomainService.createPermission(permission));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 修改权限点（permission:update）。
     *
     * @param id         权限点 ID
     * @param permission 权限点实体（可只含需更新的字段）
     * @return 更新后的权限点实体
     */
    @PreAuthorize("hasAuthority('permission:update')")
    @PutMapping("/{id}")
    public ApiResponse<PermissionEntity> updatePermission(@PathVariable("id") String id,
                                                          @RequestBody PermissionEntity permission) {
        try {
            return ApiResponse.ok(permissionDomainService.updatePermission(id, permission));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 删除权限点（permission:delete）。不存在或仍被角色引用时失败。
     *
     * @param id 权限点 ID
     * @return 无数据
     */
    @PreAuthorize("hasAuthority('permission:delete')")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> deletePermission(@PathVariable("id") String id) {
        try {
            permissionDomainService.deletePermission(id);
            return ApiResponse.ok(null);
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }
}
