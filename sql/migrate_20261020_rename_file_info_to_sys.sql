-- ============================================================
-- 迁移脚本：文件元数据表前缀修正 aircraft_file_info → sys_file_info
-- 生成日期：2026-10-20
--
-- 背景：文件能力归属 base-service（基础模块），按《数据库表清单》
-- 「模块前缀_业务名」规范（基础/系统模块用 sys_*，aircraft_* 限机型模块），
-- 将表名由 aircraft_file_info 修正为 sys_file_info。
--
-- 说明：
--   1) RENAME TABLE 原子执行，保留表结构与数据；无物理外键依赖
--   2) 仅适用于已按 migrate_20261020_add_fun_item_constraint.sql 早期版本
--      建过 aircraft_file_info 的存量库；新库直接使用更新后的 schema 脚本即可
--   3) 执行前需同步升级 base-service / aircraft-service 代码（@TableName 已指向 sys_file_info）
--
-- 执行方式：连接 aeronautical_experimental_design_db 库后执行本文件
-- ============================================================

USE aeronautical_experimental_design_db;

RENAME TABLE aircraft_file_info TO sys_file_info;
