-- Agent 权限点迁移脚本（2026-11-09）
-- 说明：
-- 1) 新增 agent:invoke 权限点（智能体调用，agent-service 对外接口）；
--    固定 ID 用 5555...5046。5036 已是 file:query，不能复用。
-- 2) 该权限开放给全部角色（admin/engineer/manager/inspector/operator）；
--    admin 的“全部权限”映射在 migrate_20261019_add_rbac.sql 中一次性执行，
--    后续新增权限点必须在此显式补齐，否则 admin 也不会自动拥有。
-- 幂等性：全部使用 INSERT IGNORE，可重复执行。
USE aeronautical_experimental_design_db;

-- ---------------- 种子：权限点 ----------------

INSERT IGNORE INTO sys_permission (id, code, name, module, remark) VALUES
('55555555555555555555555555555046', 'agent:invoke', '智能体调用', 'agent', '调用 Python Agent 对话接口');

-- ---------------- 种子：角色-权限映射（全部角色） ----------------

INSERT IGNORE INTO role_permission (role_id, permission_id)
SELECT r.id, p.id FROM sys_role r JOIN sys_permission p ON p.code = 'agent:invoke';
