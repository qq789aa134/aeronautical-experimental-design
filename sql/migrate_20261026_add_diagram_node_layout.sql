-- ============================================================
-- 迁移脚本：aircraft_diagram_node 表补充 x、y 列（保存节点布局）
-- 说明：
--   1) 与 DiagramNodeEntity（x、y）及 sql/schema_mysql.sql 保持一致；
--      坐标为节点左上角（像素，向右为 x 正方向、向下为 y 正方向），与前端 X6 画布一致；
--      节点宽高固定 176×72 由前端约定，不落库
--   2) 幂等：通过 information_schema 判断列是否存在，可重复执行
--   3) 保存布局不修改连线、不重置 startup_satisfied，无需动其他表
-- 执行方式：连接 aeronautical_experimental_design_db 库后执行本文件
-- ============================================================

USE aeronautical_experimental_design_db;

SET NAMES utf8mb4;

SET @col_exists = (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = 'aeronautical_experimental_design_db'
    AND TABLE_NAME = 'aircraft_diagram_node'
    AND COLUMN_NAME = 'x'
);
SET @ddl = IF(@col_exists = 0,
  'ALTER TABLE aircraft_diagram_node ADD COLUMN x INT NOT NULL DEFAULT 0 COMMENT ''节点左上角横坐标（像素，向右为正，与前端 X6 画布一致）'' AFTER startup_satisfied',
  'SELECT ''column x already exists'' AS msg');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @col_exists = (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = 'aeronautical_experimental_design_db'
    AND TABLE_NAME = 'aircraft_diagram_node'
    AND COLUMN_NAME = 'y'
);
SET @ddl = IF(@col_exists = 0,
  'ALTER TABLE aircraft_diagram_node ADD COLUMN y INT NOT NULL DEFAULT 0 COMMENT ''节点左上角纵坐标（像素，向下为正，与前端 X6 画布一致）'' AFTER x',
  'SELECT ''column y already exists'' AS msg');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
