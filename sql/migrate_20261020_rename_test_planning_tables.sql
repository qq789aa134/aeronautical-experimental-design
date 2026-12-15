-- ============================================================
-- 迁移脚本：试验视图规划三表统一为 aircraft_* 前缀命名
-- 生成日期：2026-10-20
--
-- 内容：将 2026-10-17 迁移新增的三张表重命名为 aircraft_* 统一前缀，
--       与 aircraft-service 现有表（aircraft_models / aircraft_models_part 等）保持一致：
--   1) test_items      → aircraft_test_items
--   2) fun_test_items  → aircraft_fun_test_items
--   3) fun_test_points → aircraft_fun_test_points
-- 同时重命名相关普通索引（MySQL 8.0 RENAME INDEX）
--
-- 说明：
--   1) RENAME TABLE 原子执行，保留表结构与数据
--   2) 仅适用于已执行过 migrate_20261017_add_test_planning.sql 的存量库；
--      新库直接使用更新后的 schema_mysql.sql 建表即可，无需执行本脚本
--   3) 执行前需同步升级 aircraft-service 代码（实体 @TableName 已指向新表名）
--
-- 执行方式：连接 aeronautical_experimental_design_db 库后执行本文件
-- ============================================================

USE aeronautical_experimental_design_db;

SET NAMES utf8mb4;

-- 1) 试验项表
RENAME TABLE test_items TO aircraft_test_items;
ALTER TABLE aircraft_test_items
  RENAME INDEX idx_test_items_model TO idx_aircraft_test_items_model,
  RENAME INDEX idx_test_items_part TO idx_aircraft_test_items_part,
  RENAME INDEX idx_test_items_release_state TO idx_aircraft_test_items_release_state;

-- 2) 功能项表
RENAME TABLE fun_test_items TO aircraft_fun_test_items;
ALTER TABLE aircraft_fun_test_items
  RENAME INDEX idx_fun_test_items_test_item TO idx_aircraft_fun_test_items_test_item,
  RENAME INDEX idx_fun_test_items_model TO idx_aircraft_fun_test_items_model,
  RENAME INDEX idx_fun_test_items_release_state TO idx_aircraft_fun_test_items_release_state;

-- 3) 功能点表
RENAME TABLE fun_test_points TO aircraft_fun_test_points;
ALTER TABLE aircraft_fun_test_points
  RENAME INDEX idx_fun_test_points_fun_test_item TO idx_aircraft_fun_test_points_fun_test_item,
  RENAME INDEX idx_fun_test_points_test_item TO idx_aircraft_fun_test_points_test_item,
  RENAME INDEX idx_fun_test_points_release_state TO idx_aircraft_fun_test_points_release_state;
