-- ============================================================
-- 迁移脚本：新增「功能项约束条件（试验要求）」三表与文件权限点
-- 生成日期：2026-10-20
--
-- 内容：
--   1) aircraft_fun_item_constraint      —— 约束条件主表（功能项/功能点共用，fun_item_type 区分）
--   2) aircraft_fun_item_constraint_file —— 约束条件文件子表（多图片、多附件）
--   3) sys_file_info                —— 文件元数据表（最小公共文件能力，写操作由 base-service 文件域负责）
--   4) 文件权限点 file:query/file:upload/file:delete 及角色授权
--
-- 说明：
--   1) MySQL 8.x；主键为 CHAR(36) 无横杠 UUID（DEFAULT REPLACE(UUID(), '-', '')）
--   2) 幂等：CREATE TABLE IF NOT EXISTS / INSERT IGNORE，可重复执行
--   3) rel_obj_table / table_source 字段本期不写入（旧系统检入复制流程未迁移，TODO 需人工确认）
--
-- 执行方式：连接 aeronautical_experimental_design_db 库后执行本文件
-- ============================================================

USE aeronautical_experimental_design_db;

SET NAMES utf8mb4;

-- 1) 功能项约束条件表：挂在功能项/功能点下（fun_item_type=fun_item/fun_point）
CREATE TABLE IF NOT EXISTS aircraft_fun_item_constraint (
  id CHAR(36) NOT NULL DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '主键ID(UUID)',
  fun_item_id CHAR(36) NULL COMMENT '关联功能项/功能点ID(UUID)',
  fun_item_type VARCHAR(20) NULL COMMENT '关联对象类型：fun_item=功能项，fun_point=功能点',
  sort_no INT NULL COMMENT '序号(同一关联对象下列表内排序，升序)',
  picture_name VARCHAR(400) NULL COMMENT '图名',
  picture_code VARCHAR(100) NULL COMMENT '编号',
  declaration VARCHAR(2000) NULL COMMENT '试验要求描述(≤1500字)',
  condition_text VARCHAR(2000) NULL COMMENT '约束条件',
  important_degree VARCHAR(2) NULL COMMENT '重要程度 1/2/3',
  rel_obj_table VARCHAR(50) NULL COMMENT '来源受控表标识(检入复制流程使用，本期不写入)',
  table_source VARCHAR(50) NULL COMMENT '来源表标识(本期不写入)',
  created_by CHAR(36) NULL COMMENT '创建人用户ID(UUID)',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_by CHAR(36) NULL COMMENT '更新人用户ID(UUID)',
  updated_at DATETIME NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  KEY idx_aircraft_fun_item_constraint_fun_item (fun_item_id, fun_item_type, sort_no) COMMENT '关联对象与排序索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='功能项约束条件表';

-- 2) 功能项约束条件文件表：图片/附件独立子表（file_type=image/attachment）
CREATE TABLE IF NOT EXISTS aircraft_fun_item_constraint_file (
  id CHAR(36) NOT NULL DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '主键ID(UUID)',
  constraint_id CHAR(36) NOT NULL COMMENT '关联aircraft_fun_item_constraint.id',
  file_id CHAR(36) NOT NULL COMMENT '关联sys_file_info.id',
  file_type VARCHAR(20) NULL COMMENT 'image=图片，attachment=附件',
  sort_no INT NULL COMMENT '展示顺序(按数组下标写入)',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  KEY idx_aircraft_fun_item_constraint_file_constraint (constraint_id) COMMENT '所属约束条件索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='功能项约束条件文件表';

-- 3) 文件元数据表：最小公共文件能力，id 即对外 fileId
CREATE TABLE IF NOT EXISTS sys_file_info (
  id CHAR(36) NOT NULL DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '主键ID(UUID)，即对外fileId',
  original_name VARCHAR(400) NULL COMMENT '原始文件名',
  stored_name VARCHAR(200) NULL COMMENT '磁盘存储名(uuid)',
  storage_path VARCHAR(1000) NULL COMMENT '相对存储路径(bizCode子目录+存储名)',
  content_type VARCHAR(100) NULL COMMENT 'MIME类型',
  file_size BIGINT NULL COMMENT '字节数',
  biz_code VARCHAR(50) NULL COMMENT '业务标识，本业务fun_item_constraint',
  created_by CHAR(36) NULL COMMENT '创建人用户ID(UUID)',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='文件元数据表';

-- ---------------- 种子：文件权限点 ----------------

INSERT IGNORE INTO sys_permission (id, code, name, module, remark) VALUES
('55555555555555555555555555555036', 'file:query',   '文件查询/预览', 'base', '文件元数据查询与预览'),
('55555555555555555555555555555037', 'file:upload',  '文件上传',     'base', '多文件上传'),
('55555555555555555555555555555038', 'file:delete',  '文件删除',     'base', '删除文件元数据与物理文件');

-- ---------------- 种子：角色-权限映射（文件权限点） ----------------

-- 系统管理员：全部权限（重跑一次以覆盖新增权限点）
INSERT IGNORE INTO role_permission (role_id, permission_id)
SELECT r.id, p.id FROM sys_role r, sys_permission p WHERE r.code = 'admin';

-- 工程师：文件上传/查询/删除（约束条件编辑覆盖删除文件需要 file:delete）
-- + testplan:delete（2026-10-20 测试联调补授：约束条件删除）
INSERT IGNORE INTO role_permission (role_id, permission_id)
SELECT r.id, p.id FROM sys_role r JOIN sys_permission p ON p.code IN (
  'file:query', 'file:upload', 'file:delete', 'testplan:delete'
) WHERE r.code = 'engineer';

-- 项目经理：文件操作与试验规划维护（2026-10-20 测试联调补授：file:upload/delete、testplan:add/update）
INSERT IGNORE INTO role_permission (role_id, permission_id)
SELECT r.id, p.id FROM sys_role r JOIN sys_permission p ON p.code IN (
  'file:query', 'file:upload', 'file:delete', 'testplan:add', 'testplan:update'
) WHERE r.code = 'manager';

-- 检查员/操作员：文件查询
INSERT IGNORE INTO role_permission (role_id, permission_id)
SELECT r.id, p.id FROM sys_role r JOIN sys_permission p ON p.code IN ('file:query')
WHERE r.code IN ('inspector', 'operator');
