-- ============================================================
-- 迁移脚本：新增「试验视图规划」三张表（试验项 / 功能项 / 功能点）
-- 生成日期：2026-10-17
--
-- 内容（DDL 依据 docs/design/test-planning-design.md 第 2.2-2.4 节）：
--   1) aircraft_test_items      —— 试验项表，挂在结构部件下（part_id 为树挂接键，旧系统 PRODUCTID）
--   2) aircraft_fun_test_items  —— 功能项表，挂在试验项下（test_item_id 为树挂接键，旧系统 ITEMID）
--   3) aircraft_fun_test_points —— 功能点表，挂在功能项下（fun_test_item_id 为挂接键，旧系统 FUNCTIONID；不在树上，列表展示）
--
-- 说明：
--   1) MySQL 8.x；主键为 CHAR(36) 无横杠 UUID（DEFAULT REPLACE(UUID(), '-', '')）；时间列统一 DATETIME；
--      引擎 InnoDB，字符集 utf8mb4 / utf8mb4_unicode_ci；字段、索引与表级注释均为中文
--   2) 幂等：CREATE TABLE IF NOT EXISTS，可重复执行
--   3) 发布状态 release_state 统一收敛为 ENUM('draft','released')，旧系统流程中间态不迁移
--   4) 表间关联列（model_id / part_id / test_item_id 等）仅建普通索引，不建物理外键
--
-- 执行方式：连接 aeronautical_experimental_design_db 库后执行本文件
-- 种子数据：本脚本仅建表，不含种子数据（测试数据按需在 test_data.sql 补充）
-- ============================================================

USE aeronautical_experimental_design_db;

SET NAMES utf8mb4;

-- 1) 试验项表：挂在结构部件下（part_id 为树挂接键）
CREATE TABLE IF NOT EXISTS aircraft_test_items (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '试验项主键ID(UUID)',
  model_id CHAR(36) NOT NULL COMMENT '所属机型ID(UUID)，由所属结构部件自动带出',
  part_id CHAR(36) NOT NULL COMMENT '所属结构部件ID(UUID)，树挂接键(旧PRODUCTID)',
  template_id CHAR(36) NULL COMMENT '来源试验项模板ID(UUID)，可空(模板库是否纳入需人工确认)',
  code VARCHAR(64) NULL COMMENT '试验项编号',
  name VARCHAR(128) NOT NULL COMMENT '试验项名称',
  description TEXT NULL COMMENT '试验项描述',
  type_id CHAR(36) NULL COMMENT '试验类型(字典表sys_dict主键ID，旧TYPEID口径需人工确认)',
  test_type VARCHAR(64) NULL COMMENT '试验类型编码(旧TESTTYPE)',
  test_method VARCHAR(255) NULL COMMENT '试验方法',
  test_environment VARCHAR(255) NULL COMMENT '试验环境',
  validity VARCHAR(50) NULL COMMENT '有效性',
  secret_level VARCHAR(20) NULL COMMENT '密级',
  version VARCHAR(20) NOT NULL DEFAULT '1.0' COMMENT '版本号(本期固定1.0，不提供升版)',
  release_state ENUM('draft', 'released') NOT NULL DEFAULT 'draft' COMMENT '发布状态：draft未发布/released已发布',
  sindex INT NULL COMMENT '排序号(同一结构部件下列表内排序，升序，空值在前)',
  created_by CHAR(36) NULL COMMENT '创建人用户ID(UUID)',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  released_by CHAR(36) NULL COMMENT '发布人用户ID(UUID)',
  released_at DATETIME NULL COMMENT '发布时间',
  KEY idx_aircraft_test_items_model (model_id) COMMENT '所属机型索引',
  KEY idx_aircraft_test_items_part (part_id) COMMENT '所属结构部件索引(树挂接键)',
  KEY idx_aircraft_test_items_release_state (release_state) COMMENT '发布状态索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='试验项表';

-- 2) 功能项表：挂在试验项下（test_item_id 为树挂接键）
CREATE TABLE IF NOT EXISTS aircraft_fun_test_items (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '功能项主键ID(UUID)',
  test_item_id CHAR(36) NOT NULL COMMENT '所属试验项ID(UUID)(旧ITEMID)',
  model_id CHAR(36) NOT NULL COMMENT '所属机型ID(UUID)(旧MODEL，冗余)',
  template_id CHAR(36) NULL COMMENT '来源功能项模板ID(UUID)，可空(旧FUNCTIONID，模板库需人工确认)',
  stage_id CHAR(36) NULL COMMENT '试验阶段ID(UUID)(旧STAGEID，口径需人工确认)',
  code VARCHAR(64) NULL COMMENT '功能项编号',
  name VARCHAR(128) NOT NULL COMMENT '功能项名称',
  description TEXT NULL COMMENT '功能项描述',
  test_type VARCHAR(64) NULL COMMENT '试验类型(旧TESTTYPE)',
  safety_precautions TEXT NULL COMMENT '安全注意事项(旧SAFETYPRECAUTIONS)',
  test_model VARCHAR(64) NULL COMMENT '试验模式(旧TESTMODEL，口径需人工确认)',
  distribution_unit CHAR(36) NULL COMMENT '实施单位(旧DISTRIBUTIONUNIT，发布时必填校验，数据源需人工确认)',
  validity VARCHAR(50) NULL COMMENT '有效性',
  secret_level VARCHAR(20) NULL COMMENT '密级',
  test_environment VARCHAR(255) NULL COMMENT '试验环境(旧TESTENVIRONMENT)',
  test_duration VARCHAR(64) NULL COMMENT '试验时长(旧TESTDURATION，类型需人工确认)',
  experimental_resources VARCHAR(255) NULL COMMENT '试验资源(旧EXPERIMENTALRESOURCES)',
  personnel_requirements VARCHAR(255) NULL COMMENT '人员要求(旧PERSONNELREQUIREMENTS)',
  preconditions VARCHAR(255) NULL COMMENT '前置条件(旧PRECONDITIONS)',
  version VARCHAR(20) NOT NULL DEFAULT '1.0' COMMENT '版本号(本期固定1.0，不提供升版)',
  release_state ENUM('draft', 'released') NOT NULL DEFAULT 'draft' COMMENT '发布状态：draft未发布/released已发布',
  sindex INT NULL COMMENT '排序号(同一试验项下列表内排序，升序，空值在前)',
  all_sort INT NULL COMMENT '全局序号(旧ALL_SORT，本期无对应接口，字段保留)',
  created_by CHAR(36) NULL COMMENT '创建人用户ID(UUID)',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  released_by CHAR(36) NULL COMMENT '发布人用户ID(UUID)',
  released_at DATETIME NULL COMMENT '发布时间',
  KEY idx_aircraft_fun_test_items_test_item (test_item_id) COMMENT '所属试验项索引(树挂接键)',
  KEY idx_aircraft_fun_test_items_model (model_id) COMMENT '所属机型索引(冗余)',
  KEY idx_aircraft_fun_test_items_release_state (release_state) COMMENT '发布状态索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='功能项表';

-- 3) 功能点表：挂在功能项下（fun_test_item_id 为挂接键；不在树上，列表展示）
CREATE TABLE IF NOT EXISTS aircraft_fun_test_points (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '功能点主键ID(UUID)',
  fun_test_item_id CHAR(36) NOT NULL COMMENT '所属功能项ID(UUID)(旧FUNCTIONID)',
  test_item_id CHAR(36) NOT NULL COMMENT '所属试验项ID(UUID)(旧ITEMID，冗余)',
  point_id CHAR(36) NULL COMMENT '功能点定义ID(UUID)(旧POINTID，来源库需人工确认)',
  code VARCHAR(64) NULL COMMENT '功能点编号',
  name VARCHAR(128) NOT NULL COMMENT '功能点名称',
  target VARCHAR(500) NULL COMMENT '试验目标(旧TARGET)',
  content TEXT NULL COMMENT '试验内容(旧CONTENT)',
  note VARCHAR(255) NULL COMMENT '备注(旧NOTE)',
  bind_valid VARCHAR(50) NULL COMMENT '绑定有效性(旧BINDVALID，口径需人工确认)',
  sequences VARCHAR(64) NULL COMMENT '顺序(旧SEQUENCES，类型需人工确认)',
  description TEXT NULL COMMENT '描述(旧DESCRIPTION)',
  demand_id CHAR(36) NULL COMMENT '需求ID(UUID)(旧DEMANDID，需求域不在本期，字段保留)',
  validity VARCHAR(50) NULL COMMENT '有效性',
  secret_level VARCHAR(20) NULL COMMENT '密级',
  version VARCHAR(20) NOT NULL DEFAULT '1.0' COMMENT '版本号(本期固定1.0，不提供升版)',
  release_state ENUM('draft', 'released') NOT NULL DEFAULT 'draft' COMMENT '发布状态：draft未发布/released已发布',
  sindex INT NULL COMMENT '排序号(同一功能项下列表内排序，升序，空值在前)',
  created_by CHAR(36) NULL COMMENT '创建人用户ID(UUID)',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  released_by CHAR(36) NULL COMMENT '发布人用户ID(UUID)',
  released_at DATETIME NULL COMMENT '发布时间',
  KEY idx_aircraft_fun_test_points_fun_test_item (fun_test_item_id) COMMENT '所属功能项索引(挂接键)',
  KEY idx_aircraft_fun_test_points_test_item (test_item_id) COMMENT '所属试验项索引(冗余)',
  KEY idx_aircraft_fun_test_points_release_state (release_state) COMMENT '发布状态索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='功能点表';
