-- 角色、权限管理权限点迁移脚本（2026-12-02）
-- 说明：
-- 1) 新增 role:*、permission:* 共 8 个权限点（base-service 角色/权限 CRUD）；
--    固定 ID 从 5555...5047 起，5046 已是 agent:invoke。
-- 2) 仅授给系统管理员（admin）。
--    admin 的“全部权限”映射在 migrate_20261019_add_rbac.sql 中一次性执行，
--    后续新增权限点必须在此显式补齐，否则 admin 也不会自动拥有。
-- 幂等性：全部使用 INSERT IGNORE，可重复执行。
USE aeronautical_experimental_design_db;

-- ---------------- 种子：权限点 ----------------

INSERT IGNORE INTO sys_permission (id, code, name, module, remark) VALUES
('55555555555555555555555555555047', 'role:query',       '角色查询', 'base', '角色列表/详情查询'),
('55555555555555555555555555555048', 'role:add',         '角色新增', 'base', '新建角色'),
('55555555555555555555555555555049', 'role:update',      '角色修改', 'base', '修改角色'),
('55555555555555555555555555555050', 'role:delete',      '角色删除', 'base', '删除角色'),
('55555555555555555555555555555051', 'permission:query', '权限查询', 'base', '权限列表/详情查询'),
('55555555555555555555555555555052', 'permission:add',   '权限新增', 'base', '新建权限点'),
('55555555555555555555555555555053', 'permission:update', '权限修改', 'base', '修改权限点'),
('55555555555555555555555555555054', 'permission:delete', '权限删除', 'base', '删除权限点');

-- ---------------- 种子：系统管理员 ----------------

INSERT IGNORE INTO role_permission (role_id, permission_id)
SELECT r.id, p.id
FROM sys_role r
JOIN sys_permission p ON p.code IN (
  'role:query', 'role:add', 'role:update', 'role:delete',
  'permission:query', 'permission:add', 'permission:update', 'permission:delete'
)
WHERE r.code = 'admin';
