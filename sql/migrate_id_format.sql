-- 迁移脚本：创建机型授权表 + 统一业务表主键为无横杠 32 位 UUID
-- 说明：
--   1) 将带横杠的 36 位 UUID 统一为无横杠 32 位，与 sql/schema_mysql.sql、sql/test_data.sql
--      及 Java 侧 IdType.ASSIGN_UUID（生成 32 位无横杠 UUID）保持一致
--   2) 幂等：REPLACE 去横杠对已是无横杠的值无影响，可重复执行
USE aeronautical_experimental_design_db;

-- 1) 机型授权表
CREATE TABLE IF NOT EXISTS aircraft_model_users (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '机型授权关系主键ID(UUID)',
  model_id CHAR(36) NOT NULL COMMENT '关联机型ID(UUID)',
  user_id CHAR(36) NOT NULL COMMENT '授权用户ID(UUID)',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  UNIQUE KEY uk_aircraft_model_users_model_user (model_id, user_id)
);

-- 2) 统一去横杠（临时关闭外键检查，避免 sys_menu 自引用外键的瞬时不一致）
SET FOREIGN_KEY_CHECKS = 0;

UPDATE users SET id = REPLACE(id, '-', '');
UPDATE aircraft_models SET id = REPLACE(id, '-', '');
UPDATE aircraft_specifications SET id = REPLACE(id, '-', ''), model_id = REPLACE(model_id, '-', '');
UPDATE sub_structures SET id = REPLACE(id, '-', ''), model_id = REPLACE(model_id, '-', ''), parent_id = REPLACE(parent_id, '-', '');
UPDATE flight_sorties SET id = REPLACE(id, '-', ''), model_id = REPLACE(model_id, '-', '');
UPDATE tasks SET id = REPLACE(id, '-', ''), model_id = REPLACE(model_id, '-', ''), sortie_id = REPLACE(sortie_id, '-', ''), created_by = REPLACE(created_by, '-', '');
UPDATE task_approval_steps SET id = REPLACE(id, '-', ''), task_id = REPLACE(task_id, '-', ''), approver_user_id = REPLACE(approver_user_id, '-', '');
UPDATE sys_menu SET id = REPLACE(id, '-', ''), parent_id = REPLACE(parent_id, '-', '');

SET FOREIGN_KEY_CHECKS = 1;
