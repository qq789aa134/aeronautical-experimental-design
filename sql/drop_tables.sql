-- 清理本地数据：删除航空管理系统业务表
USE aeronautical_experimental_design_db;

DROP TABLE IF EXISTS task_approval_steps;
DROP TABLE IF EXISTS tasks;
DROP TABLE IF EXISTS flight_sorties;
DROP TABLE IF EXISTS sub_structures;
DROP TABLE IF EXISTS aircraft_specifications;
DROP TABLE IF EXISTS aircraft_model_users;
DROP TABLE IF EXISTS aircraft_models;
DROP TABLE IF EXISTS users;
