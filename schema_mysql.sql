-- 航空管理系统示例数据库（MySQL 8.x）
-- 说明：
-- 1) 用于承接当前前端页面中的机型、结构、架次、任务、审批流程
-- 2) 所有时间统一用 DATETIME；业务状态使用 ENUM 便于前后端对齐

CREATE DATABASE IF NOT EXISTS aeronautical_experimental_design_db
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_unicode_ci;

USE aeronautical_experimental_design_db;

CREATE TABLE IF NOT EXISTS users (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  username VARCHAR(64) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  display_name VARCHAR(64) NOT NULL,
  role ENUM('admin', 'engineer', 'manager', 'inspector', 'operator') NOT NULL,
  department VARCHAR(128) NULL,
  avatar_url VARCHAR(255) NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS aircraft_models (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  model_uid VARCHAR(64) NOT NULL UNIQUE,
  name VARCHAR(128) NOT NULL,
  code VARCHAR(64) NOT NULL UNIQUE,
  manufacturer VARCHAR(128) NOT NULL,
  type ENUM('fighter', 'bomber', 'transport', 'reconnaissance', 'trainer') NOT NULL,
  status ENUM('design', 'prototype', 'production', 'retired') NOT NULL,
  description TEXT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS aircraft_specifications (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  model_id BIGINT NOT NULL,
  length_value VARCHAR(32) NULL,
  wingspan_value VARCHAR(32) NULL,
  height_value VARCHAR(32) NULL,
  max_speed_value VARCHAR(32) NULL,
  range_value VARCHAR(32) NULL,
  ceiling_value VARCHAR(32) NULL,
  crew_count INT NULL,
  UNIQUE KEY uk_specs_model (model_id),
  CONSTRAINT fk_specs_model
    FOREIGN KEY (model_id) REFERENCES aircraft_models(id)
    ON DELETE CASCADE ON UPDATE CASCADE
);

CREATE TABLE IF NOT EXISTS sub_structures (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  structure_uid VARCHAR(64) NOT NULL UNIQUE,
  model_id BIGINT NOT NULL,
  parent_id BIGINT NULL,
  name VARCHAR(128) NOT NULL,
  code VARCHAR(64) NOT NULL,
  type ENUM('assembly', 'component', 'part') NOT NULL,
  material VARCHAR(128) NULL,
  weight_value VARCHAR(32) NULL,
  status ENUM('design', 'review', 'approved', 'production') NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_sub_structure_model (model_id),
  KEY idx_sub_structure_parent (parent_id),
  CONSTRAINT fk_sub_structure_model
    FOREIGN KEY (model_id) REFERENCES aircraft_models(id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_sub_structure_parent
    FOREIGN KEY (parent_id) REFERENCES sub_structures(id)
    ON DELETE SET NULL ON UPDATE CASCADE
);

CREATE TABLE IF NOT EXISTS flight_sorties (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  sortie_uid VARCHAR(64) NOT NULL UNIQUE,
  model_id BIGINT NOT NULL,
  sortie_number VARCHAR(64) NOT NULL UNIQUE,
  tail_number VARCHAR(64) NOT NULL UNIQUE,
  status ENUM('ready', 'in-flight', 'maintenance', 'grounded') NOT NULL,
  total_flight_hours INT NOT NULL DEFAULT 0,
  last_flight_date DATE NULL,
  next_maintenance_date DATE NULL,
  location VARCHAR(128) NOT NULL,
  pilot_name VARCHAR(64) NULL,
  notes TEXT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_sortie_model (model_id),
  CONSTRAINT fk_sortie_model
    FOREIGN KEY (model_id) REFERENCES aircraft_models(id)
    ON DELETE RESTRICT ON UPDATE CASCADE
);

CREATE TABLE IF NOT EXISTS tasks (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  task_uid VARCHAR(64) NOT NULL UNIQUE,
  title VARCHAR(200) NOT NULL,
  description TEXT NOT NULL,
  type ENUM('design', 'modification', 'maintenance', 'inspection', 'test') NOT NULL,
  priority ENUM('low', 'medium', 'high', 'urgent') NOT NULL,
  status ENUM('draft', 'pending', 'in-review', 'approved', 'rejected', 'completed') NOT NULL,
  model_id BIGINT NULL,
  sortie_id BIGINT NULL,
  created_by BIGINT NOT NULL,	
  current_step INT NOT NULL DEFAULT 0,
  deadline DATE NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_task_model (model_id),
  KEY idx_task_sortie (sortie_id),
  KEY idx_task_creator (created_by),
  CONSTRAINT fk_task_model
    FOREIGN KEY (model_id) REFERENCES aircraft_models(id)
    ON DELETE SET NULL ON UPDATE CASCADE,
  CONSTRAINT fk_task_sortie
    FOREIGN KEY (sortie_id) REFERENCES flight_sorties(id)
    ON DELETE SET NULL ON UPDATE CASCADE,
  CONSTRAINT fk_task_creator
    FOREIGN KEY (created_by) REFERENCES users(id)
    ON DELETE RESTRICT ON UPDATE CASCADE
);

CREATE TABLE IF NOT EXISTS task_approval_steps (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  step_uid VARCHAR(64) NOT NULL UNIQUE,
  task_id BIGINT NOT NULL,
  step_order INT NOT NULL,
  step_name VARCHAR(128) NOT NULL,
  role ENUM('admin', 'engineer', 'manager', 'inspector', 'operator') NOT NULL,
  approver_user_id BIGINT NULL,
  status ENUM('pending', 'approved', 'rejected', 'skipped') NOT NULL DEFAULT 'pending',
  comment_text TEXT NULL,
  approved_at DATETIME NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_task_step_order (task_id, step_order),
  KEY idx_task_step_approver (approver_user_id),
  CONSTRAINT fk_task_step_task
    FOREIGN KEY (task_id) REFERENCES tasks(id)
    ON DELETE CASCADE ON UPDATE CASCADE,
  CONSTRAINT fk_task_step_approver
    FOREIGN KEY (approver_user_id) REFERENCES users(id)
    ON DELETE SET NULL ON UPDATE CASCADE
);


