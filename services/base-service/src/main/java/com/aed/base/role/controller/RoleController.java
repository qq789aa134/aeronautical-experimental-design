package com.aed.base.role.controller;

import com.aed.base.role.entity.RoleEntity;
import com.aed.base.role.service.RoleDomainService;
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
 * 角色接口，对应表 {@code sys_role}。
 *
 * <p>类级路径为 {@code /api/v1/base/Role}：第三段是模块接口名，第四段是类接口名。
 * 方法路径一层。业务失败返回 HTTP 200，响应体为 {@code ApiResponse.fail}。
 * 未认证 401、无权限 403 由安全过滤器处理。
 */
@RestController
@RequestMapping("/api/v1/base/Role")
public class RoleController {

    private final RoleDomainService roleDomainService;

    public RoleController(RoleDomainService roleDomainService) {
        this.roleDomainService = roleDomainService;
    }

    /**
     * 查询角色列表（role:query）。可按编码、名称包含匹配，不分页。
     *
     * @param code 角色编码，可空
     * @param name 角色名称，可空
     * @return 角色列表
     */
    @PreAuthorize("hasAuthority('role:query')")
    @GetMapping
    public ApiResponse<List<RoleEntity>> listRoles(
            @RequestParam(value = "code", required = false) String code,
            @RequestParam(value = "name", required = false) String name) {
        return ApiResponse.ok(roleDomainService.listRoles(code, name));
    }

    /**
     * 按 ID 查询角色详情（role:query）。
     *
     * @param id 角色 ID
     * @return 角色实体
     */
    @PreAuthorize("hasAuthority('role:query')")
    @GetMapping("/{id}")
    public ApiResponse<RoleEntity> getRole(@PathVariable("id") String id) {
        try {
            return ApiResponse.ok(roleDomainService.getRole(id));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 新增角色（role:add）。
     *
     * @param role 角色实体
     * @return 入库后的角色实体
     */
    @PreAuthorize("hasAuthority('role:add')")
    @PostMapping
    public ApiResponse<RoleEntity> createRole(@RequestBody RoleEntity role) {
        try {
            return ApiResponse.ok(roleDomainService.createRole(role));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 修改角色（role:update）。
     *
     * @param id   角色 ID
     * @param role 角色实体（可只含需更新的字段）
     * @return 更新后的角色实体
     */
    @PreAuthorize("hasAuthority('role:update')")
    @PutMapping("/{id}")
    public ApiResponse<RoleEntity> updateRole(@PathVariable("id") String id,
                                              @RequestBody RoleEntity role) {
        try {
            return ApiResponse.ok(roleDomainService.updateRole(id, role));
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }

    /**
     * 删除角色（role:delete）。不存在或仍被关联表引用时失败。
     *
     * @param id 角色 ID
     * @return 无数据
     */
    @PreAuthorize("hasAuthority('role:delete')")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteRole(@PathVariable("id") String id) {
        try {
            roleDomainService.deleteRole(id);
            return ApiResponse.ok(null);
        } catch (IllegalArgumentException ex) {
            return ApiResponse.fail(ex.getMessage());
        }
    }
}
