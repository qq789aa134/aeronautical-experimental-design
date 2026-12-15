package com.aed.base.role.service;

import com.aed.base.role.entity.RoleEntity;
import com.aed.base.role.mapper.RoleMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 角色领域服务，维护 {@code sys_role}。
 * 不处理用户-角色、角色-权限的绑定写入；删除时只按关联表行数拒绝仍被引用的角色。
 */
@Service
public class RoleDomainService {

    private static final int CODE_MAX = 64;
    private static final int NAME_MAX = 64;
    private static final int REMARK_MAX = 255;

    private final RoleMapper roleMapper;

    public RoleDomainService(RoleMapper roleMapper) {
        this.roleMapper = roleMapper;
    }

    /**
     * 查询角色列表。不分页，按创建时间、编码升序。
     * code、name 为包含匹配；空白条件忽略。表上没有状态列。
     *
     * @param code 角色编码，可空
     * @param name 角色名称，可空
     * @return 角色列表
     */
    public List<RoleEntity> listRoles(String code, String name) {
        LambdaQueryWrapper<RoleEntity> wrapper = new LambdaQueryWrapper<RoleEntity>()
                .orderByAsc(RoleEntity::getCreatedAt)
                .orderByAsc(RoleEntity::getCode);
        if (isNotBlank(code)) {
            wrapper.like(RoleEntity::getCode, code.trim());
        }
        if (isNotBlank(name)) {
            wrapper.like(RoleEntity::getName, name.trim());
        }
        return roleMapper.selectList(wrapper);
    }

    /**
     * 按 ID 查询角色。
     *
     * @param id 角色 ID
     * @return 角色实体
     */
    public RoleEntity getRole(String id) {
        return requireRole(id);
    }

    /**
     * 新增角色。code、name 必填，code 在表内唯一。
     *
     * @param role 角色实体
     * @return 入库后的角色实体
     */
    public RoleEntity createRole(RoleEntity role) {
        if (role == null) {
            throw new IllegalArgumentException("角色不能为空");
        }
        role.setCode(requireText(role.getCode(), "角色编码", CODE_MAX));
        role.setName(requireText(role.getName(), "角色名称", NAME_MAX));
        role.setRemark(optionalText(role.getRemark(), "角色说明", REMARK_MAX));
        assertCodeUnique(role.getCode(), null);
        role.setId(null);
        role.setCreatedAt(null);
        role.setUpdatedAt(null);
        roleMapper.insert(role);
        return roleMapper.selectById(role.getId());
    }

    /**
     * 修改角色。路径指定 id；body 中非空字段覆盖，空字符串的说明会写成空串。
     *
     * @param id   角色 ID
     * @param role 角色实体（可只含需更新的字段）
     * @return 更新后的角色实体
     */
    public RoleEntity updateRole(String id, RoleEntity role) {
        requireRole(id);
        if (role == null) {
            throw new IllegalArgumentException("角色不能为空");
        }
        role.setId(id);
        if (role.getCode() != null) {
            role.setCode(requireText(role.getCode(), "角色编码", CODE_MAX));
            assertCodeUnique(role.getCode(), id);
        }
        if (role.getName() != null) {
            role.setName(requireText(role.getName(), "角色名称", NAME_MAX));
        }
        if (role.getRemark() != null) {
            String remark = role.getRemark().trim();
            if (remark.length() > REMARK_MAX) {
                throw new IllegalArgumentException("角色说明长度不能超过" + REMARK_MAX);
            }
            role.setRemark(remark);
        }
        if (role.getCode() == null && role.getName() == null && role.getRemark() == null) {
            return roleMapper.selectById(id);
        }
        role.setCreatedAt(null);
        role.setUpdatedAt(null);
        roleMapper.updateById(role);
        return roleMapper.selectById(id);
    }

    /**
     * 删除角色。记录不存在、仍被用户或权限关系引用时拒绝。
     *
     * @param id 角色 ID
     */
    public void deleteRole(String id) {
        requireRole(id);
        Long userRefs = roleMapper.countUserRoles(id);
        if (userRefs != null && userRefs > 0) {
            throw new IllegalArgumentException("该角色已分配给用户，无法删除");
        }
        Long permissionRefs = roleMapper.countRolePermissions(id);
        if (permissionRefs != null && permissionRefs > 0) {
            throw new IllegalArgumentException("该角色已绑定权限，无法删除");
        }
        roleMapper.deleteById(id);
    }

    private RoleEntity requireRole(String id) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("角色ID不能为空");
        }
        RoleEntity existing = roleMapper.selectById(id);
        if (existing == null) {
            throw new IllegalArgumentException("角色不存在: " + id);
        }
        return existing;
    }

    private void assertCodeUnique(String code, String excludeId) {
        LambdaQueryWrapper<RoleEntity> wrapper = new LambdaQueryWrapper<RoleEntity>()
                .eq(RoleEntity::getCode, code);
        if (excludeId != null) {
            wrapper.ne(RoleEntity::getId, excludeId);
        }
        Long count = roleMapper.selectCount(wrapper);
        if (count != null && count > 0) {
            throw new IllegalArgumentException("角色编码已存在: " + code);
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
