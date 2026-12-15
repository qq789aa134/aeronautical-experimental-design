-- 工作流设计（2026-11-08）
-- 说明：
-- 1) 新增 wf_process_model / wf_process_model_version，供流程设计列表和设计器读写；
-- 2) 新增权限点 workflow:model:add / workflow:model:update / workflow:model:delete；
-- 3) workflow:deploy 已存在，不改编码，也不改它已有的角色映射；
-- 4) 幂等：CREATE TABLE IF NOT EXISTS + INSERT IGNORE，可重复执行。
-- 主键 CHAR(36) UUID（32 位无横杠）。时间列 DATETIME，精确到秒，不用 DATETIME(3)。
-- 新权限 workflow:model:add / update / delete 只授给 admin，不扩给其他角色。
-- 本脚本只写入文件，不在此执行。
USE aeronautical_experimental_design_db;

CREATE TABLE IF NOT EXISTS wf_process_model (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '流程定义主键ID(UUID)',
  process_key VARCHAR(64) NOT NULL COMMENT '流程标识，创建后不可改，且必须等于 BPMN process id',
  name VARCHAR(200) NOT NULL COMMENT '流程名称',
  description VARCHAR(500) NULL COMMENT '流程说明',
  status VARCHAR(32) NOT NULL COMMENT '状态：draft草稿/published已发布/suspended已停用',
  latest_version INT NOT NULL COMMENT '最新版本号',
  draft_version_id CHAR(36) NULL COMMENT '当前草稿版本ID，同时最多一个',
  active_version_id CHAR(36) NULL COMMENT '当前生效的已发布版本ID',
  created_by CHAR(36) NULL COMMENT '创建人用户ID(UUID)',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_by CHAR(36) NULL COMMENT '更新人用户ID(UUID)',
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  UNIQUE KEY uk_wf_process_model_process_key (process_key),
  KEY idx_wf_process_model_status (status),
  KEY idx_wf_process_model_updated_at (updated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='工作流设计-流程定义表';

CREATE TABLE IF NOT EXISTS wf_process_model_version (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '流程版本主键ID(UUID)',
  model_id CHAR(36) NOT NULL COMMENT '所属流程定义ID',
  version INT NOT NULL COMMENT '同一流程内的版本号，从1递增',
  bpmn_xml MEDIUMTEXT NOT NULL COMMENT 'BPMN XML 字符串，无图时为空字符串',
  status VARCHAR(32) NOT NULL COMMENT '状态：draft草稿/published已发布/suspended已停用/archived已归档',
  deployment_id VARCHAR(64) NULL COMMENT 'Flowable deploymentId',
  engine_definition_id VARCHAR(128) NULL COMMENT 'Flowable processDefinitionId',
  remark VARCHAR(500) NULL COMMENT '发布说明',
  published_at DATETIME NULL COMMENT '发布时间',
  created_by CHAR(36) NULL COMMENT '创建人用户ID(UUID)',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  UNIQUE KEY uk_wf_process_model_version_model_version (model_id, version),
  KEY idx_wf_process_model_version_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='工作流设计-流程版本表';

-- ---------------- 种子：工作流设计权限点 ----------------
-- workflow:deploy 已有，禁止改编码。

INSERT IGNORE INTO sys_permission (id, code, name, module, remark) VALUES
('55555555555555555555555555555043', 'workflow:model:add',    '流程设计新增', 'workflow', '新建、复制流程定义'),
('55555555555555555555555555555044', 'workflow:model:update', '流程设计修改', 'workflow', '设计、保存草稿、确保草稿'),
('55555555555555555555555555555045', 'workflow:model:delete', '流程设计删除', 'workflow', '删除流程、删除草稿');

-- 系统管理员：全部权限（重跑一次以覆盖新增权限点）
INSERT IGNORE INTO role_permission (role_id, permission_id)
SELECT r.id, p.id FROM sys_role r, sys_permission p WHERE r.code = 'admin';
