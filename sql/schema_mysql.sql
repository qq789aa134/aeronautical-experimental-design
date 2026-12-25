-- 航空管理系统示例数据库（MySQL 8.x）
-- 说明：
-- 1) 用于承接当前前端页面中的机型、结构、架次、任务、审批流程
-- 2) 所有时间统一用 DATETIME；业务状态使用 ENUM 便于前后端对齐

CREATE DATABASE IF NOT EXISTS aeronautical_experimental_design_db
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_unicode_ci;

USE aeronautical_experimental_design_db;

CREATE TABLE IF NOT EXISTS users (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '用户主键ID(UUID)',
  username VARCHAR(64) NOT NULL UNIQUE COMMENT '登录用户名',
  password_hash VARCHAR(255) NOT NULL COMMENT '密码哈希',
  display_name VARCHAR(64) NOT NULL COMMENT '显示名称',
  role ENUM('admin', 'engineer', 'manager', 'inspector', 'operator') NOT NULL COMMENT '角色',
  department VARCHAR(128) NULL COMMENT '所属部门',
  phone VARCHAR(20) NULL COMMENT '联系电话',
  avatar_url VARCHAR(255) NULL COMMENT '头像URL',
  last_login_at DATETIME NULL COMMENT '最后登录时间',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间'
);

CREATE TABLE IF NOT EXISTS aircraft_models (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '机型主键ID(UUID)',
  model_uid VARCHAR(64) NOT NULL UNIQUE COMMENT '机型业务唯一编号',
  name VARCHAR(128) NOT NULL COMMENT '机型名称',
  code VARCHAR(64) NOT NULL UNIQUE COMMENT '机型编码',
  manufacturer VARCHAR(128) NOT NULL COMMENT '制造商',
  type ENUM('fighter', 'bomber', 'transport', 'reconnaissance', 'trainer') NOT NULL COMMENT '机型类别',
  status ENUM('design', 'prototype', 'production', 'retired') NOT NULL COMMENT '机型状态',
  description TEXT NULL COMMENT '机型描述',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间'
);

CREATE TABLE IF NOT EXISTS aircraft_model_users (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '机型授权关系主键ID(UUID)',
  model_id CHAR(36) NOT NULL COMMENT '关联机型ID(UUID)',
  user_id CHAR(36) NOT NULL COMMENT '授权用户ID(UUID)',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  UNIQUE KEY uk_aircraft_model_users_model_user (model_id, user_id)
);

CREATE TABLE IF NOT EXISTS aircraft_specifications (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '规格主键ID(UUID)',
  model_id CHAR(36) NOT NULL COMMENT '关联机型ID(UUID)',
  length_value VARCHAR(32) NULL COMMENT '机长',
  wingspan_value VARCHAR(32) NULL COMMENT '翼展',
  height_value VARCHAR(32) NULL COMMENT '机高',
  max_speed_value VARCHAR(32) NULL COMMENT '最大速度',
  range_value VARCHAR(32) NULL COMMENT '最大航程',
  ceiling_value VARCHAR(32) NULL COMMENT '实用升限',
  crew_count INT NULL COMMENT '机组人数',
  UNIQUE KEY uk_specs_model (model_id)
);

CREATE TABLE IF NOT EXISTS sub_structures (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '结构主键ID(UUID)',
  structure_uid VARCHAR(64) NOT NULL UNIQUE COMMENT '结构业务唯一编号',
  model_id CHAR(36) NOT NULL COMMENT '关联机型ID(UUID)',
  parent_id CHAR(36) NULL COMMENT '父级结构ID(UUID)',
  name VARCHAR(128) NOT NULL COMMENT '结构名称',
  code VARCHAR(64) NOT NULL COMMENT '结构编码',
  type ENUM('assembly', 'component', 'part') NOT NULL COMMENT '结构类型',
  material VARCHAR(128) NULL COMMENT '材料',
  weight_value VARCHAR(32) NULL COMMENT '重量',
  status ENUM('design', 'review', 'approved', 'production') NOT NULL COMMENT '结构状态',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  KEY idx_sub_structure_model (model_id),
  KEY idx_sub_structure_parent (parent_id)
);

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

CREATE TABLE IF NOT EXISTS flight_sorties (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '架次主键ID(UUID)',
  sortie_uid VARCHAR(64) NOT NULL UNIQUE COMMENT '架次业务唯一编号',
  model_id CHAR(36) NOT NULL COMMENT '关联机型ID(UUID)',
  sortie_number VARCHAR(64) NOT NULL UNIQUE COMMENT '架次编号',
  tail_number VARCHAR(64) NOT NULL UNIQUE COMMENT '机尾号',
  status ENUM('ready', 'in-flight', 'maintenance', 'grounded') NOT NULL COMMENT '架次状态',
  total_flight_hours INT NOT NULL DEFAULT 0 COMMENT '累计飞行小时',
  last_flight_date DATE NULL COMMENT '最近飞行日期',
  next_maintenance_date DATE NULL COMMENT '下次维护日期',
  location VARCHAR(128) NOT NULL COMMENT '当前位置',
  pilot_name VARCHAR(64) NULL COMMENT '飞行员',
  notes TEXT NULL COMMENT '备注',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  KEY idx_sortie_model (model_id)
);

CREATE TABLE IF NOT EXISTS tasks (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '任务主键ID(UUID)',
  task_uid VARCHAR(64) NOT NULL UNIQUE COMMENT '任务业务唯一编号',
  title VARCHAR(200) NOT NULL COMMENT '任务标题',
  description TEXT NOT NULL COMMENT '任务描述',
  type ENUM('design', 'modification', 'maintenance', 'inspection', 'test') NOT NULL COMMENT '任务类型',
  priority ENUM('low', 'medium', 'high', 'urgent') NOT NULL COMMENT '优先级',
  status ENUM('draft', 'pending', 'in-review', 'approved', 'rejected', 'completed') NOT NULL COMMENT '任务状态',
  model_id CHAR(36) NULL COMMENT '关联机型ID(UUID)',
  sortie_id CHAR(36) NULL COMMENT '关联架次ID(UUID)',
  created_by CHAR(36) NOT NULL COMMENT '创建人ID(UUID)',
  current_step INT NOT NULL DEFAULT 0 COMMENT '当前审批步骤',
  deadline DATE NULL COMMENT '截止日期',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  KEY idx_task_model (model_id),
  KEY idx_task_sortie (sortie_id),
  KEY idx_task_creator (created_by)
);

CREATE TABLE IF NOT EXISTS task_approval_steps (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '审批步骤主键ID(UUID)',
  step_uid VARCHAR(64) NOT NULL UNIQUE COMMENT '审批步骤业务唯一编号',
  task_id CHAR(36) NOT NULL COMMENT '关联任务ID(UUID)',
  step_order INT NOT NULL COMMENT '步骤顺序',
  step_name VARCHAR(128) NOT NULL COMMENT '步骤名称',
  role ENUM('admin', 'engineer', 'manager', 'inspector', 'operator') NOT NULL COMMENT '审批角色',
  approver_user_id CHAR(36) NULL COMMENT '审批人用户ID(UUID)',
  status ENUM('pending', 'approved', 'rejected', 'skipped') NOT NULL DEFAULT 'pending' COMMENT '步骤状态',
  comment_text TEXT NULL COMMENT '审批意见',
  approved_at DATETIME NULL COMMENT '审批时间',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  UNIQUE KEY uk_task_step_order (task_id, step_order),
  KEY idx_task_step_approver (approver_user_id)
);



ALTER TABLE `users`
    ADD COLUMN IF NOT EXISTS `phone` VARCHAR(32) NULL COMMENT '手机号' AFTER `department`,
    ADD COLUMN IF NOT EXISTS `last_login_at` DATETIME NULL COMMENT '最后登录时间' AFTER `avatar_url`;

-- ============================================================
-- 试验视图规划（2026-10-17 追加，依据 docs/design/test-planning-design.md 第 2.2-2.4 节）
-- 与 sql/migrate_20261017_add_test_planning.sql 保持一致：
--   1) aircraft_test_items      —— 试验项表，挂在结构部件下（part_id 为树挂接键，旧系统 PRODUCTID）
--   2) aircraft_fun_test_items  —— 功能项表，挂在试验项下（test_item_id 为树挂接键，旧系统 ITEMID）
--   3) aircraft_fun_test_points —— 功能点表，挂在功能项下（fun_test_item_id 为挂接键，旧系统 FUNCTIONID；不在树上，列表展示）
-- ============================================================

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
  approval_status VARCHAR(32) NOT NULL DEFAULT 'none' COMMENT '审批状态：none未进入审批/pending审批中/approved已通过/rejected已拒绝/cancelled已取消',
  workflow_instance_id VARCHAR(64) NULL COMMENT '当前关联的流程实例ID（Flowable 生成）',
  sindex INT NULL COMMENT '排序号(同一结构部件下列表内排序，升序，空值在前)',
  created_by CHAR(36) NULL COMMENT '创建人用户ID(UUID)',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  released_by CHAR(36) NULL COMMENT '发布人用户ID(UUID)',
  released_at DATETIME NULL COMMENT '发布时间',
  KEY idx_aircraft_test_items_model (model_id) COMMENT '所属机型索引',
  KEY idx_aircraft_test_items_part (part_id) COMMENT '所属结构部件索引(树挂接键)',
  KEY idx_aircraft_test_items_release_state (release_state) COMMENT '发布状态索引',
  KEY idx_aircraft_test_items_approval_status (approval_status) COMMENT '审批状态索引'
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


-- ============================================================
-- RBAC 权限模型（2026-10-19 新增，接口授权认证改造）
-- ============================================================

CREATE TABLE IF NOT EXISTS sys_role (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '角色主键ID(UUID)',
  code VARCHAR(64) NOT NULL UNIQUE COMMENT '角色编码(与 users.role ENUM 一致)',
  name VARCHAR(64) NOT NULL COMMENT '角色名称',
  remark VARCHAR(255) NULL COMMENT '角色说明',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统角色表';

CREATE TABLE IF NOT EXISTS sys_permission (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '权限点主键ID(UUID)',
  code VARCHAR(64) NOT NULL UNIQUE COMMENT '权限点编码，如 aircraft:add',
  name VARCHAR(128) NOT NULL COMMENT '权限点名称',
  module VARCHAR(64) NULL COMMENT '所属模块',
  remark VARCHAR(255) NULL COMMENT '权限点说明',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统权限点表';

CREATE TABLE IF NOT EXISTS user_role (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '用户角色关系主键ID(UUID)',
  user_id CHAR(36) NOT NULL COMMENT '用户ID(UUID)',
  role_id CHAR(36) NOT NULL COMMENT '角色ID(UUID)',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  UNIQUE KEY uk_user_role (user_id, role_id),
  KEY idx_user_role_role (role_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户角色关系表';

CREATE TABLE IF NOT EXISTS role_permission (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '角色权限关系主键ID(UUID)',
  role_id CHAR(36) NOT NULL COMMENT '角色ID(UUID)',
  permission_id CHAR(36) NOT NULL COMMENT '权限点ID(UUID)',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  UNIQUE KEY uk_role_permission (role_id, permission_id),
  KEY idx_role_permission_perm (permission_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='角色权限关系表';


-- ============================================================
-- 功能项约束条件（试验要求）三表（2026-10-20 新增）
--   1) aircraft_fun_item_constraint      —— 约束条件主表，挂功能项/功能点下（fun_item_id + fun_item_type 区分）
--   2) aircraft_fun_item_constraint_file —— 约束条件文件子表（多图片、多附件独立存储）
--   3) sys_file_info                —— 文件元数据表（最小公共文件能力，写操作由 base-service 文件域负责）
-- ============================================================

-- 1) 功能项约束条件表：挂在功能项/功能点下（fun_item_type=fun_item/fun_point）
CREATE TABLE IF NOT EXISTS aircraft_fun_item_constraint (
  id CHAR(36) NOT NULL DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '主键ID(UUID)',
  fun_item_id CHAR(36) NULL COMMENT '关联功能项/功能点ID(UUID)',
  fun_item_type VARCHAR(20) NULL COMMENT '关联对象类型：fun_item=功能项，fun_point=功能点',
  sort_no INT NULL COMMENT '序号(同一关联对象下列表内排序，升序)',
  picture_name VARCHAR(400) NULL COMMENT '图名',
  picture_code VARCHAR(100) NULL COMMENT '编号',
  declaration VARCHAR(2000) NULL COMMENT '试验要求描述(≤1500字)',
  condition_text VARCHAR(2000) NULL COMMENT '约束条件',
  important_degree VARCHAR(2) NULL COMMENT '重要程度 1/2/3',
  rel_obj_table VARCHAR(50) NULL COMMENT '来源受控表标识(检入复制流程使用，本期不写入)',
  table_source VARCHAR(50) NULL COMMENT '来源表标识(本期不写入)',
  created_by CHAR(36) NULL COMMENT '创建人用户ID(UUID)',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  updated_by CHAR(36) NULL COMMENT '更新人用户ID(UUID)',
  updated_at DATETIME NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  KEY idx_aircraft_fun_item_constraint_fun_item (fun_item_id, fun_item_type, sort_no) COMMENT '关联对象与排序索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='功能项约束条件表';

-- 2) 功能项约束条件文件表：图片/附件独立子表（file_type=image/attachment）
CREATE TABLE IF NOT EXISTS aircraft_fun_item_constraint_file (
  id CHAR(36) NOT NULL DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '主键ID(UUID)',
  constraint_id CHAR(36) NOT NULL COMMENT '关联aircraft_fun_item_constraint.id',
  file_id CHAR(36) NOT NULL COMMENT '关联sys_file_info.id',
  file_type VARCHAR(20) NULL COMMENT 'image=图片，attachment=附件',
  sort_no INT NULL COMMENT '展示顺序(按数组下标写入)',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  KEY idx_aircraft_fun_item_constraint_file_constraint (constraint_id) COMMENT '所属约束条件索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='功能项约束条件文件表';

-- 3) 文件元数据表：最小公共文件能力，id 即对外 fileId
CREATE TABLE IF NOT EXISTS sys_file_info (
  id CHAR(36) NOT NULL DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '主键ID(UUID)，即对外fileId',
  original_name VARCHAR(400) NULL COMMENT '原始文件名',
  stored_name VARCHAR(200) NULL COMMENT '磁盘存储名(uuid)',
  storage_path VARCHAR(1000) NULL COMMENT '相对存储路径(bizCode子目录+存储名)',
  content_type VARCHAR(100) NULL COMMENT 'MIME类型',
  file_size BIGINT NULL COMMENT '字节数',
  biz_code VARCHAR(50) NULL COMMENT '业务标识，本业务fun_item_constraint',
  created_by CHAR(36) NULL COMMENT '创建人用户ID(UUID)',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='文件元数据表';


-- ============================================================
-- 时序图域六表（2026-10-25 新增，依据 docs/design/timing-diagram-design.md 第二章）
-- 与 sql/migrate_20261025_add_timing_diagram.sql 保持一致：
--   1) aircraft_diagram_group       —— 时序图组表（一个连通分量为一个组）
--   2) aircraft_diagram_node        —— 时序图节点表（含 startup_satisfied 开工条件落库列）
--   3) aircraft_diagram_line        —— 时序图连线表（边方向：to=前置 → from=当前）
--   4) aircraft_air_status_template —— 飞机状态模板表（旧 TPRD_T_FUNTESTITEM_AST）
--   5) aircraft_fun_item_air_status —— 功能项飞机状态关联表（旧 TPRD_T_FUNTESTITEM_ASD；无 is_using/is_loading）
--   6) aircraft_air_status_sync     —— 飞机状态总装同步表（旧 TPRD_T_FUNTESTITEM_ASD_SYNC）
-- 权限点与角色映射见迁移脚本，不在本权威建表脚本内重复种子
-- ============================================================

-- 1) 时序图组表：一个连通分量为一个组，(model_id, sortie) 定位某机型某架次的全部图
CREATE TABLE IF NOT EXISTS aircraft_diagram_group (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '时序图组ID(UUID)',
  model_id CHAR(36) NOT NULL COMMENT '机型ID',
  sortie INT NOT NULL COMMENT '架次',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  created_by CHAR(36) NULL COMMENT '创建人ID',
  KEY idx_diagram_group_model_sortie (model_id, sortie) COMMENT '机型与架次索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='时序图组表（一个连通分量为一个组）';

-- 2) 时序图节点表：功能项在时序图中的节点；同一功能项在同一（机型,架次）下仅一个节点（service 层保证）
CREATE TABLE IF NOT EXISTS aircraft_diagram_node (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '时序图节点ID(UUID)',
  diagram_group_id CHAR(36) NOT NULL COMMENT '时序图组ID',
  fun_test_item_id CHAR(36) NOT NULL COMMENT '功能项ID（aircraft_fun_test_items.id）',
  startup_satisfied TINYINT NULL COMMENT '开工条件是否满足（1=满足/0=不满足/NULL=未计算；计算后落库，图变更时重置为 NULL）',
  x INT NOT NULL DEFAULT 0 COMMENT '节点左上角横坐标（像素，向右为正，与前端 X6 画布一致）',
  y INT NOT NULL DEFAULT 0 COMMENT '节点左上角纵坐标（像素，向下为正，与前端 X6 画布一致）',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  created_by CHAR(36) NULL COMMENT '创建人ID',
  KEY idx_diagram_node_group (diagram_group_id) COMMENT '所属时序图组索引',
  KEY idx_diagram_node_fun_item (fun_test_item_id) COMMENT '功能项索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='时序图节点表（功能项在时序图中的节点）';

-- 3) 时序图连线表：边方向 to=前置 → from=当前；from/to 功能项 ID 冗余存储便于前置列表查询
CREATE TABLE IF NOT EXISTS aircraft_diagram_line (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '时序图连线ID(UUID)',
  diagram_group_id CHAR(36) NOT NULL COMMENT '时序图组ID',
  from_node_id CHAR(36) NOT NULL COMMENT '当前功能项节点ID',
  to_node_id CHAR(36) NOT NULL COMMENT '前置功能项节点ID',
  from_fun_test_item_id CHAR(36) NOT NULL COMMENT '当前功能项ID（冗余，便于前置列表查询）',
  to_fun_test_item_id CHAR(36) NOT NULL COMMENT '前置功能项ID（冗余，便于前置列表查询）',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  created_by CHAR(36) NULL COMMENT '创建人ID',
  KEY idx_diagram_line_group (diagram_group_id) COMMENT '所属时序图组索引',
  KEY idx_diagram_line_from (from_node_id) COMMENT '当前节点索引',
  KEY idx_diagram_line_to (to_node_id) COMMENT '前置节点索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='时序图连线表（边方向：to=前置 → from=当前）';

-- 4) 飞机状态模板表：旧 TPRD_T_FUNTESTITEM_AST；code 计算时与总装同步表 xh 匹配
CREATE TABLE IF NOT EXISTS aircraft_air_status_template (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '状态模板ID(UUID)',
  name VARCHAR(100) NULL COMMENT '状态名称',
  code VARCHAR(100) NULL COMMENT '状态编码（计算时与总装表 XH 匹配）',
  sort INT NULL COMMENT '排序',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  created_by CHAR(36) NULL COMMENT '创建人ID'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='飞机状态模板表';

-- 5) 功能项飞机状态关联表：旧 TPRD_T_FUNTESTITEM_ASD，表达功能项的状态需求（计算时只取 status='F'）
--    旧 ISUSERING/ISLOADING 语义不明，经用户确认取消，不迁移
CREATE TABLE IF NOT EXISTS aircraft_fun_item_air_status (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '关联ID(UUID)',
  template_id CHAR(36) NULL COMMENT '状态模板ID（aircraft_air_status_template.id）',
  fun_test_item_id CHAR(36) NULL COMMENT '功能项ID',
  status VARCHAR(10) NULL COMMENT '状态（计算时只取 status=''F'' 的有效需求）',
  air_number INT NULL COMMENT '装机数量（需求装机数，计算时与总装表 AJSL 消减）',
  remark VARCHAR(200) NULL COMMENT '备注',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  created_by CHAR(36) NULL COMMENT '创建人ID',
  KEY idx_fun_item_air_status_fun_item (fun_test_item_id) COMMENT '功能项索引',
  KEY idx_fun_item_air_status_template (template_id) COMMENT '状态模板索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='功能项飞机状态关联表';

-- 6) 飞机状态总装同步表：旧 TPRD_T_FUNTESTITEM_ASD_SYNC，第三方装机清单落地（按 jxbm+jxjc 全量刷新）
CREATE TABLE IF NOT EXISTS aircraft_air_status_sync (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '同步记录ID(UUID)',
  jxbm VARCHAR(10) NULL COMMENT '机型编码（=机型 code，旧 TPR_M_PRODUCTMODEL.CODE1）',
  mc VARCHAR(50) NULL COMMENT '名称',
  xh VARCHAR(40) NULL COMMENT '序号（飞机状态编号，计算时与状态模板 code 匹配）',
  th VARCHAR(40) NULL COMMENT '图号',
  llsl VARCHAR(20) NULL COMMENT '理论数量',
  ajsl VARCHAR(20) NULL COMMENT '实际数量（计算时 parse 为 int）',
  jxjc VARCHAR(20) NULL COMMENT '机型架次',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  KEY idx_air_status_sync_jxbm_jxjc (jxbm, jxjc) COMMENT '机型编码与机型架次索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='飞机状态总装同步表';

-- ============================================================
-- 工作流设计（2026-11-08）
-- 主键 CHAR(36) UUID（32 位无横杠）。时间列 DATETIME，精确到秒，不用 DATETIME(3)。
-- created_by/updated_by 存用户 ID。接口层把用户 ID 显示为 users.display_name。
-- updated_at 保留，不同于新业务表默认不加 updated_at 的惯例。
-- status 使用 VARCHAR，未改成 ENUM。
-- 不建外键，版本归属由服务层维护。
-- ============================================================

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
