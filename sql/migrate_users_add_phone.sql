-- 迁移脚本：users 表补充 phone、last_login_at 列
-- 说明：
--   1) 与 UserEntity（phone、lastLoginAt）及 sql/schema_mysql.sql 保持一致
--   2) 幂等：通过 information_schema 判断列是否存在，可重复执行
USE aeronautical_experimental_design_db;

SET @col_exists = (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = 'aeronautical_experimental_design_db'
    AND TABLE_NAME = 'users'
    AND COLUMN_NAME = 'phone'
);
SET @ddl = IF(@col_exists = 0,
  'ALTER TABLE users ADD COLUMN phone VARCHAR(20) NULL COMMENT ''联系电话'' AFTER department',
  'SELECT ''column phone already exists'' AS msg');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

SET @col_exists = (
  SELECT COUNT(*) FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = 'aeronautical_experimental_design_db'
    AND TABLE_NAME = 'users'
    AND COLUMN_NAME = 'last_login_at'
);
SET @ddl = IF(@col_exists = 0,
  'ALTER TABLE users ADD COLUMN last_login_at DATETIME NULL COMMENT ''最后登录时间'' AFTER avatar_url',
  'SELECT ''column last_login_at already exists'' AS msg');
PREPARE stmt FROM @ddl;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
