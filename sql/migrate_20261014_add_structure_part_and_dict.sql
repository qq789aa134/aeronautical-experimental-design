-- ============================================================
-- 迁移脚本：新增「结构部件」表与「字典」表
-- 生成日期：2026-10-14
--
-- 内容：
--   1) aircraft_models_part —— 机型结构部件表
--      parent_id 自关联表达父子层级；part_type 关联字典表 sys_dict
--   2) sys_dict —— 字典表（如：结构部件类型）
--
-- 执行方式：连接 aeronautical_experimental_design_db 库后执行本文件
-- 种子数据：见同目录 test_data.sql（含字典「部件类型」与结构部件示例）
-- ============================================================

USE aeronautical_experimental_design_db;

CREATE TABLE IF NOT EXISTS aircraft_models_part (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '结构部件主键ID(UUID)',
  code VARCHAR(64) NOT NULL COMMENT '部件编号',
  name VARCHAR(128) NOT NULL COMMENT '部件名称',
  model_id CHAR(36) NOT NULL COMMENT '所属机型ID(UUID)',
  parent_id CHAR(36) NULL COMMENT '父部件ID(UUID)',
  part_type CHAR(36) NULL COMMENT '部件类型(字典表sys_dict主键ID)',
  validity VARCHAR(50) NULL COMMENT '有效性',
  created_by CHAR(36) NULL COMMENT '创建人用户ID(UUID)',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  KEY idx_aircraft_models_part_model (model_id),
  KEY idx_aircraft_models_part_parent (parent_id),
  KEY idx_aircraft_models_part_type (part_type)
);

CREATE TABLE IF NOT EXISTS sys_dict (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '字典主键ID(UUID)',
  code VARCHAR(64) NOT NULL UNIQUE COMMENT '字典编号',
  name VARCHAR(128) NOT NULL COMMENT '字典名称',
  sort_order INT NOT NULL DEFAULT 0 COMMENT '排序号(从小到大)',
  remark VARCHAR(255) NULL COMMENT '备注信息',
  created_by CHAR(36) NULL COMMENT '创建人用户ID(UUID)',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  KEY idx_sys_dict_sort_order (sort_order)
);
