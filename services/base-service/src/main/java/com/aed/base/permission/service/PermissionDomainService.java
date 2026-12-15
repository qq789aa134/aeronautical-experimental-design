package com.aed.base.permission.service;

import com.aed.base.permission.entity.PermissionEntity;
import com.aed.base.permission.mapper.PermissionMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 权限点领域服务，维护 {@code sys_permission}。
 * 不处理角色-权限绑定写入；删除时只按关联表行数拒绝仍被引用的权限点。
 */
@Service
public class PermissionDomainService {

    private static final int CODE_MAX = 64;
    private static final int NAME_MAX = 128;
    private static final int MODULE_MAX = 64;
    private static final int REMARK_MAX = 255;

    private final PermissionMapper permissionMapper;

    public PermissionDomainService(PermissionMapper permissionMapper) {
        this.permissionMapper = permissionMapper;
    }

    /**
     * 查询权限点列表。不分页，按创建时间、编码升序。
     * code、name 为包含匹配，module 为精确匹配；空白条件忽略。表上没有状态列。
     *
     * @param code   权限编码，可空
     * @param name   权限名称，可空
     * @param module 所属模块，可空
     * @return 权限点列表
     */
    public List<PermissionEntity> listPermissions(String code, String name, String module) {
        LambdaQueryWrapper<PermissionEntity> wrapper = new LambdaQueryWrapper<PermissionEntity>()
                .orderByAsc(PermissionEntity::getCreatedAt)
                .orderByAsc(PermissionEntity::getCode);
        if (isNotBlank(code)) {
            wrapper.like(PermissionEntity::getCode, code.trim());
        }
        if (isNotBlank(name)) {
            wrapper.like(PermissionEntity::getName, name.trim());
        }
        if (isNotBlank(module)) {
            wrapper.eq(PermissionEntity::getModule, module.trim());
        }
        return permissionMapper.selectList(wrapper);
    }

    /**
     * 按 ID 查询权限点。
     *
     * @param id 权限点 ID
     * @return 权限点实体
     */
    public PermissionEntity getPermission(String id) {
        return requirePermission(id);
    }

    /**
     * 新增权限点。code、name 必填，code 在表内唯一。
     *
     * @param permission 权限点实体
     * @return 入库后的权限点实体
     */
    public PermissionEntity createPermission(PermissionEntity permission) {
        if (permission == null) {
            throw new IllegalArgumentException("权限不能为空");
        }
        permission.setCode(requireText(permission.getCode(), "权限编码", CODE_MAX));
        permission.setName(requireText(permission.getName(), "权限名称", NAME_MAX));
        permission.setModule(optionalText(permission.getModule(), "所属模块", MODULE_MAX));
        permission.setRemark(optionalText(permission.getRemark(), "权限说明", REMARK_MAX));
        assertCodeUnique(permission.getCode(), null);
        permission.setId(null);
        permission.setCreatedAt(null);
        permission.setUpdatedAt(null);
        permissionMapper.insert(permission);
        return permissionMapper.selectById(permission.getId());
    }

    /**
     * 修改权限点。路径指定 id；body 中非空字段覆盖，空字符串的模块或说明会写成空串。
     *
     * @param id         权限点 ID
     * @param permission 权限点实体（可只含需更新的字段）
     * @return 更新后的权限点实体
     */
    public PermissionEntity updatePermission(String id, PermissionEntity permission) {
        requirePermission(id);
        if (permission == null) {
            throw new IllegalArgumentException("权限不能为空");
        }
        permission.setId(id);
        if (permission.getCode() != null) {
            permission.setCode(requireText(permission.getCode(), "权限编码", CODE_MAX));
            assertCodeUnique(permission.getCode(), id);
        }
        if (permission.getName() != null) {
            permission.setName(requireText(permission.getName(), "权限名称", NAME_MAX));
        }
        if (permission.getModule() != null) {
            String module = permission.getModule().trim();
            if (module.length() > MODULE_MAX) {
                throw new IllegalArgumentException("所属模块长度不能超过" + MODULE_MAX);
            }
            permission.setModule(module);
        }
        if (permission.getRemark() != null) {
            String remark = permission.getRemark().trim();
            if (remark.length() > REMARK_MAX) {
                throw new IllegalArgumentException("权限说明长度不能超过" + REMARK_MAX);
            }
            permission.setRemark(remark);
        }
        if (permission.getCode() == null && permission.getName() == null
                && permission.getModule() == null && permission.getRemark() == null) {
            return permissionMapper.selectById(id);
        }
        permission.setCreatedAt(null);
        permission.setUpdatedAt(null);
        permissionMapper.updateById(permission);
        return permissionMapper.selectById(id);
    }

    /**
     * 删除权限点。记录不存在、仍被角色权限关系引用时拒绝。
     *
     * @param id 权限点 ID
     */
    public void deletePermission(String id) {
        requirePermission(id);
        Long refs = permissionMapper.countRolePermissions(id);
        if (refs != null && refs > 0) {
            throw new IllegalArgumentException("该权限已分配给角色，无法删除");
        }
        permissionMapper.deleteById(id);
    }

    private PermissionEntity requirePermission(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("权限ID不能为空");
        }
        PermissionEntity existing = permissionMapper.selectById(id);
        if (existing == null) {
            throw new IllegalArgumentException("权限不存在: " + id);
        }
        return existing;
    }

    private void assertCodeUnique(String code, String excludeId) {
        LambdaQueryWrapper<PermissionEntity> wrapper = new LambdaQueryWrapper<PermissionEntity>()
                .eq(PermissionEntity::getCode, code);
        if (excludeId != null) {
            wrapper.ne(PermissionEntity::getId, excludeId);
        }
        Long count = permissionMapper.selectCount(wrapper);
        if (count != null && count > 0) {
            throw new IllegalArgumentException("权限编码已存在: " + code);
        }
    }

    private String requireText(String value, String label, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(label + "不能为空");
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new IllegalArgumentException(label + "长度不能超过" + maxLength);
        }
        return trimmed;
    }

    private String optionalText(String value, String label, int maxLength) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new IllegalArgumentException(label + "长度不能超过" + maxLength);
        }
        return trimmed;
    }

    private boolean isNotBlank(String value) {
        return value != null && !value.isBlank();
    }
}
