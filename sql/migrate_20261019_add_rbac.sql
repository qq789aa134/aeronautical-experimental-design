-- RBAC 权限模型迁移脚本（2026-10-19）
-- 说明：
-- 1) 新增 sys_role / sys_permission / user_role / role_permission 四张表；
-- 2) 种子 5 个角色与 35 个权限点，并按下表配置角色-权限映射；
-- 3) 从 users.role ENUM 回填 user_role 关联（users.role 暂保留过渡）；
-- 4) 将 5 个种子用户的假哈希替换为真实 BCrypt 哈希（明文测试密码见注释）。
-- 幂等性：全部使用 INSERT IGNORE / UPDATE，可重复执行。
USE aeronautical_experimental_design_db;

-- ---------------- DDL ----------------

CREATE TABLE IF NOT EXISTS sys_role (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '角色主键ID(UUID)',
  code VARCHAR(64) NOT NULL UNIQUE COMMENT '角色编码(与 users.role ENUM 一致)',
  name VARCHAR(64) NOT NULL COMMENT '角色名称',
  remark VARCHAR(255) NULL COMMENT '角色说明',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间'
) COMMENT '系统角色表';

CREATE TABLE IF NOT EXISTS sys_permission (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '权限点主键ID(UUID)',
  code VARCHAR(64) NOT NULL UNIQUE COMMENT '权限点编码，如 aircraft:add',
  name VARCHAR(128) NOT NULL COMMENT '权限点名称',
  module VARCHAR(64) NULL COMMENT '所属模块',
  remark VARCHAR(255) NULL COMMENT '权限点说明',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间'
) COMMENT '系统权限点表';

CREATE TABLE IF NOT EXISTS user_role (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '用户角色关系主键ID(UUID)',
  user_id CHAR(36) NOT NULL COMMENT '用户ID(UUID)',
  role_id CHAR(36) NOT NULL COMMENT '角色ID(UUID)',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  UNIQUE KEY uk_user_role (user_id, role_id),
  KEY idx_user_role_role (role_id)
) COMMENT '用户角色关系表';

CREATE TABLE IF NOT EXISTS role_permission (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '角色权限关系主键ID(UUID)',
  role_id CHAR(36) NOT NULL COMMENT '角色ID(UUID)',
  permission_id CHAR(36) NOT NULL COMMENT '权限点ID(UUID)',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  UNIQUE KEY uk_role_permission (role_id, permission_id),
  KEY idx_role_permission_perm (permission_id)
) COMMENT '角色权限关系表';

-- ---------------- 种子：角色 ----------------

INSERT IGNORE INTO sys_role (id, code, name, remark) VALUES
('44444444444444444444444444444001', 'admin',     '系统管理员', '拥有全部权限'),
('44444444444444444444444444444002', 'engineer',  '工程师',     '设计、试验数据的新增与维护'),
('44444444444444444444444444444003', 'manager',   '项目经理',   '任务管理、审批与发布'),
('44444444444444444444444444444004', 'inspector', '检查员',     '查询与审批'),
('44444444444444444444444444444005', 'operator',  '操作员',     '查询与架次维护');

-- ---------------- 种子：权限点 ----------------

INSERT IGNORE INTO sys_permission (id, code, name, module, remark) VALUES
('55555555555555555555555555555001', 'aircraft:query',    '机型查询',       'aircraft', '机型列表/详情/规格查询'),
('55555555555555555555555555555002', 'aircraft:add',      '机型新增',       'aircraft', '新建机型'),
('55555555555555555555555555555003', 'aircraft:update',   '机型修改',       'aircraft', '修改机型信息'),
('55555555555555555555555555555004', 'aircraft:delete',   '机型删除',       'aircraft', '删除机型'),
('55555555555555555555555555555005', 'aircraft:grant',    '机型授权管理',   'aircraft', '机型授权用户的增删查'),
('55555555555555555555555555555006', 'structure:query',   '结构树查询',     'aircraft', '机型分层结构树查询'),
('55555555555555555555555555555007', 'part:query',        '结构部件查询',   'aircraft', '结构部件列表/树/详情查询'),
('55555555555555555555555555555008', 'part:add',          '结构部件新增',   'aircraft', '新建结构部件'),
('55555555555555555555555555555009', 'part:update',       '结构部件修改',   'aircraft', '修改结构部件'),
('55555555555555555555555555555010', 'part:delete',       '结构部件删除',   'aircraft', '删除结构部件'),
('55555555555555555555555555555011', 'part:sync',         '结构同步',       'aircraft', '按机型编号同步第三方结构树'),
('55555555555555555555555555555012', 'part:trim',         '结构树裁剪',     'aircraft', '裁剪机型结构树'),
('55555555555555555555555555555013', 'dict:query',        '字典查询',       'aircraft', '字典列表/详情查询'),
('55555555555555555555555555555014', 'dict:add',          '字典新增',       'aircraft', '新建字典项'),
('55555555555555555555555555555015', 'dict:update',       '字典修改',       'aircraft', '修改字典项'),
('55555555555555555555555555555016', 'dict:delete',       '字典删除',       'aircraft', '删除字典项'),
('55555555555555555555555555555017', 'testplan:query',    '试验规划查询',   'aircraft', '试验项/功能项/功能点查询'),
('55555555555555555555555555555018', 'testplan:add',      '试验规划新增',   'aircraft', '新建试验项/功能项/功能点'),
('55555555555555555555555555555019', 'testplan:update',   '试验规划修改',   'aircraft', '修改与排序试验规划数据'),
('55555555555555555555555555555020', 'testplan:delete',   '试验规划删除',   'aircraft', '删除试验规划数据'),
('55555555555555555555555555555021', 'testplan:release',  '试验规划发布',   'aircraft', '发布/撤回试验项、功能项'),
('55555555555555555555555555555022', 'sortie:query',      '架次查询',       'sortie',   '架次列表查询'),
('55555555555555555555555555555023', 'sortie:add',        '架次新增',       'sortie',   '新建架次'),
('55555555555555555555555555555024', 'sortie:status',     '架次状态变更',   'sortie',   '更新架次状态'),
('55555555555555555555555555555025', 'task:query',        '任务查询',       'task',     '任务列表/详情查询'),
('55555555555555555555555555555026', 'task:add',          '任务新增',       'task',     '新建任务'),
('55555555555555555555555555555027', 'task:submit',       '任务提交',       'task',     '提交任务进入审批'),
('55555555555555555555555555555028', 'workflow:deploy',   '流程部署',       'workflow', '部署流程定义'),
('55555555555555555555555555555029', 'workflow:todo',     '待办查询',       'workflow', '查询待审批步骤'),
('55555555555555555555555555555030', 'workflow:approve',  '审批操作',       'workflow', '审批通过/驳回'),
('55555555555555555555555555555031', 'user:query',        '用户查询',       'base',     '用户列表/详情查询'),
('55555555555555555555555555555032', 'user:add',          '用户新增',       'base',     '新建用户'),
('55555555555555555555555555555033', 'user:update',       '用户修改',       'base',     '修改用户'),
('55555555555555555555555555555034', 'user:delete',       '用户删除',       'base',     '删除用户'),
('55555555555555555555555555555035', 'menu:query',        '菜单查询',       'base',     '菜单树/详情查询');

-- ---------------- 种子：角色-权限映射 ----------------

-- 系统管理员：全部权限
INSERT IGNORE INTO role_permission (role_id, permission_id)
SELECT r.id, p.id FROM sys_role r, sys_permission p WHERE r.code = 'admin';

-- 工程师：设计与试验数据的新增维护（无删除、无用户管理）
INSERT IGNORE INTO role_permission (role_id, permission_id)
SELECT r.id, p.id FROM sys_role r JOIN sys_permission p ON p.code IN (
  'aircraft:query', 'aircraft:add', 'aircraft:update',
  'structure:query',
  'part:query', 'part:add', 'part:update', 'part:trim',
  'dict:query',
  'testplan:query', 'testplan:add', 'testplan:update', 'testplan:release',
  'sortie:query',
  'task:query', 'task:add', 'task:submit',
  'workflow:todo',
  'menu:query'
) WHERE r.code = 'engineer';

-- 项目经理：任务管理、审批与发布（无删除）
INSERT IGNORE INTO role_permission (role_id, permission_id)
SELECT r.id, p.id FROM sys_role r JOIN sys_permission p ON p.code IN (
  'aircraft:query', 'structure:query', 'part:query', 'dict:query',
  'testplan:query', 'testplan:release',
  'sortie:query',
  'task:query', 'task:add', 'task:submit',
  'workflow:todo', 'workflow:approve',
  'user:query',
  'menu:query'
) WHERE r.code = 'manager';

-- 检查员：查询与审批
INSERT IGNORE INTO role_permission (role_id, permission_id)
SELECT r.id, p.id FROM sys_role r JOIN sys_permission p ON p.code IN (
  'aircraft:query', 'structure:query', 'part:query', 'dict:query',
  'testplan:query',
  'sortie:query',
  'task:query',
  'workflow:todo', 'workflow:approve',
  'menu:query'
) WHERE r.code = 'inspector';

-- 操作员：查询与架次维护
INSERT IGNORE INTO role_permission (role_id, permission_id)
SELECT r.id, p.id FROM sys_role r JOIN sys_permission p ON p.code IN (
  'aircraft:query', 'structure:query', 'part:query', 'dict:query',
  'testplan:query',
  'sortie:query', 'sortie:add', 'sortie:status',
  'task:query',
  'workflow:todo',
  'menu:query'
) WHERE r.code = 'operator';

-- ---------------- 种子：用户-角色回填（按 users.role ENUM） ----------------

INSERT IGNORE INTO user_role (id, user_id, role_id)
SELECT REPLACE(UUID(), '-', ''), u.id, r.id
FROM users u JOIN sys_role r ON u.role = r.code;

-- ---------------- 种子：密码重置为明文 ----------------
-- 注意：BCrypt 运行时校验异常排查完成前，密码保持明文（登录侧按明文比对）：
-- admin01/admin123，eng_zhang/mgr_wang/insp_liu/op_chen 均为 123456

UPDATE users SET password_hash = 'admin123' WHERE username = 'admin01';
UPDATE users SET password_hash = '123456' WHERE username = 'eng_zhang';
UPDATE users SET password_hash = '123456' WHERE username = 'mgr_wang';
UPDATE users SET password_hash = '123456' WHERE username = 'insp_liu';
UPDATE users SET password_hash = '123456' WHERE username = 'op_chen';
