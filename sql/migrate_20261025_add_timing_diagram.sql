-- ============================================================
-- 迁移脚本：新增「时序图」域六张表与 diagram:* 权限点
-- 生成日期：2026-10-25
--
-- 内容（DDL 依据 docs/design/timing-diagram-design.md 第二章）：
--   1) aircraft_diagram_group       —— 时序图组表（一个连通分量为一个组）
--   2) aircraft_diagram_node        —— 时序图节点表（含 startup_satisfied 开工条件落库列）
--   3) aircraft_diagram_line        —— 时序图连线表（边方向：to=前置 → from=当前）
--   4) aircraft_air_status_template —— 飞机状态模板表（旧 TPRD_T_FUNTESTITEM_AST）
--   5) aircraft_fun_item_air_status —— 功能项飞机状态关联表（旧 TPRD_T_FUNTESTITEM_ASD；无 is_using/is_loading）
--   6) aircraft_air_status_sync     —— 飞机状态总装同步表（旧 TPRD_T_FUNTESTITEM_ASD_SYNC）
--   7) 权限点 diagram:query / diagram:add / diagram:delete / diagram:calculate 及角色授权
--
-- 说明：
--   1) MySQL 8.x；主键为 CHAR(36) 无横杠 UUID（DEFAULT REPLACE(UUID(), '-', '')）；时间统一 DATETIME；
--      引擎 InnoDB，字符集 utf8mb4 / utf8mb4_unicode_ci；字段、索引与表级注释均为中文
--   2) 幂等：CREATE TABLE IF NOT EXISTS / INSERT IGNORE，可重复执行
--   3) 表间关联列仅建普通索引，不建物理外键；节点/连线约束由 service 层保证
--   4) 权限点 id 接续既有 RBAC 与 file:* 编号，从 ...555039 起（555036-555038 已被 file:* 占用）
--
-- 执行方式：连接 aeronautical_experimental_design_db 库后执行本文件
-- ============================================================

USE aeronautical_experimental_design_db;

SET NAMES utf8mb4;

-- 1) 时序图组表：一个连通分量为一个组，(model_id, sortie) 定位某机型某架次的全部图
CREATE TABLE IF NOT EXISTS aircraft_diagram_group (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '时序图组ID(UUID)',
  model_id CHAR(36) NOT NULL COMMENT '机型ID',
  sortie INT NOT NULL COMMENT '架次',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  created_by CHAR(36) NULL COMMENT '创建人ID',
  KEY idx_diagram_group_model_sortie (model_id, sortie) COMMENT '机型与架次索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='时序图组表（一个连通分量为一个组）';

-- 2) 时序图节点表：功能项在时序图中的节点；同一功能项在同一（机型,架次）下仅一个节点（service 层保证）
CREATE TABLE IF NOT EXISTS aircraft_diagram_node (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '时序图节点ID(UUID)',
  diagram_group_id CHAR(36) NOT NULL COMMENT '时序图组ID',
  fun_test_item_id CHAR(36) NOT NULL COMMENT '功能项ID（aircraft_fun_test_items.id）',
  startup_satisfied TINYINT NULL COMMENT '开工条件是否满足（1=满足/0=不满足/NULL=未计算；计算后落库，图变更时重置为 NULL）',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  created_by CHAR(36) NULL COMMENT '创建人ID',
  KEY idx_diagram_node_group (diagram_group_id) COMMENT '所属时序图组索引',
  KEY idx_diagram_node_fun_item (fun_test_item_id) COMMENT '功能项索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='时序图节点表（功能项在时序图中的节点）';

-- 3) 时序图连线表：边方向 to=前置 → from=当前；from/to 功能项 ID 冗余存储便于前置列表查询
CREATE TABLE IF NOT EXISTS aircraft_diagram_line (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '时序图连线ID(UUID)',
  diagram_group_id CHAR(36) NOT NULL COMMENT '时序图组ID',
  from_node_id CHAR(36) NOT NULL COMMENT '当前功能项节点ID',
  to_node_id CHAR(36) NOT NULL COMMENT '前置功能项节点ID',
  from_fun_test_item_id CHAR(36) NOT NULL COMMENT '当前功能项ID（冗余，便于前置列表查询）',
  to_fun_test_item_id CHAR(36) NOT NULL COMMENT '前置功能项ID（冗余，便于前置列表查询）',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  created_by CHAR(36) NULL COMMENT '创建人ID',
  KEY idx_diagram_line_group (diagram_group_id) COMMENT '所属时序图组索引',
  KEY idx_diagram_line_from (from_node_id) COMMENT '当前节点索引',
  KEY idx_diagram_line_to (to_node_id) COMMENT '前置节点索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='时序图连线表（边方向：to=前置 → from=当前）';

-- 4) 飞机状态模板表：旧 TPRD_T_FUNTESTITEM_AST；code 计算时与总装同步表 xh 匹配
CREATE TABLE IF NOT EXISTS aircraft_air_status_template (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '状态模板ID(UUID)',
  name VARCHAR(100) NULL COMMENT '状态名称',
  code VARCHAR(100) NULL COMMENT '状态编码（计算时与总装表 XH 匹配）',
  sort INT NULL COMMENT '排序',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  created_by CHAR(36) NULL COMMENT '创建人ID'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='飞机状态模板表';

-- 5) 功能项飞机状态关联表：旧 TPRD_T_FUNTESTITEM_ASD，表达功能项的状态需求（计算时只取 status='F'）
--    旧 ISUSERING/ISLOADING 语义不明，经用户确认取消，不迁移
CREATE TABLE IF NOT EXISTS aircraft_fun_item_air_status (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '关联ID(UUID)',
  template_id CHAR(36) NULL COMMENT '状态模板ID（aircraft_air_status_template.id）',
  fun_test_item_id CHAR(36) NULL COMMENT '功能项ID',
  status VARCHAR(10) NULL COMMENT '状态（计算时只取 status=''F'' 的有效需求）',
  air_number INT NULL COMMENT '装机数量（需求装机数，计算时与总装表 AJSL 消减）',
  remark VARCHAR(200) NULL COMMENT '备注',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  created_by CHAR(36) NULL COMMENT '创建人ID',
  KEY idx_fun_item_air_status_fun_item (fun_test_item_id) COMMENT '功能项索引',
  KEY idx_fun_item_air_status_template (template_id) COMMENT '状态模板索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='功能项飞机状态关联表';

-- 6) 飞机状态总装同步表：旧 TPRD_T_FUNTESTITEM_ASD_SYNC，第三方装机清单落地（按 jxbm+jxjc 全量刷新）
CREATE TABLE IF NOT EXISTS aircraft_air_status_sync (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '同步记录ID(UUID)',
  jxbm VARCHAR(10) NULL COMMENT '机型编码（=机型 code，旧 TPR_M_PRODUCTMODEL.CODE1）',
  mc VARCHAR(50) NULL COMMENT '名称',
  xh VARCHAR(40) NULL COMMENT '序号（飞机状态编号，计算时与状态模板 code 匹配）',
  th VARCHAR(40) NULL COMMENT '图号',
  llsl VARCHAR(20) NULL COMMENT '理论数量',
  ajsl VARCHAR(20) NULL COMMENT '实际数量（计算时 parse 为 int）',
  jxjc VARCHAR(20) NULL COMMENT '机型架次',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  KEY idx_air_status_sync_jxbm_jxjc (jxbm, jxjc) COMMENT '机型编码与机型架次索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='飞机状态总装同步表';

-- ---------------- 种子：时序图权限点 ----------------

INSERT IGNORE INTO sys_permission (id, code, name, module, remark) VALUES
('55555555555555555555555555555039', 'diagram:query',     '时序图查询',         'aircraft', '全局时序图列表、查图、功能项选择、飞机状态总表查询'),
('55555555555555555555555555555040', 'diagram:add',       '时序图加前置关系',   'aircraft', '新增功能项前置关系（加线/并图）'),
('55555555555555555555555555555041', 'diagram:delete',    '时序图删线',         'aircraft', '删除前置关系（含拆图与孤立节点清理）'),
('55555555555555555555555555555042', 'diagram:calculate', '时序图同步与开工计算', 'aircraft', '第三方飞机状态同步与开工条件计算');

-- ---------------- 种子：角色-权限映射（时序图权限点） ----------------

-- 系统管理员：全部权限（重跑一次以覆盖新增权限点）
INSERT IGNORE INTO role_permission (role_id, permission_id)
SELECT r.id, p.id FROM sys_role r, sys_permission p WHERE r.code = 'admin';

-- 工程师：时序图查询、加线、删线、同步与计算（设计维护主体）
INSERT IGNORE INTO role_permission (role_id, permission_id)
SELECT r.id, p.id FROM sys_role r JOIN sys_permission p ON p.code IN (
  'diagram:query', 'diagram:add', 'diagram:delete', 'diagram:calculate'
) WHERE r.code = 'engineer';

-- 项目经理：时序图查询与开工计算
INSERT IGNORE INTO role_permission (role_id, permission_id)
SELECT r.id, p.id FROM sys_role r JOIN sys_permission p ON p.code IN (
  'diagram:query', 'diagram:calculate'
) WHERE r.code = 'manager';

-- 检查员：时序图查询
INSERT IGNORE INTO role_permission (role_id, permission_id)
SELECT r.id, p.id FROM sys_role r JOIN sys_permission p ON p.code IN ('diagram:query')
WHERE r.code = 'inspector';

-- 操作员：时序图查询与开工计算（现场执行需要触发同步/计算）
INSERT IGNORE INTO role_permission (role_id, permission_id)
SELECT r.id, p.id FROM sys_role r JOIN sys_permission p ON p.code IN (
  'diagram:query', 'diagram:calculate'
) WHERE r.code = 'operator';
