-- 航空管理系统测试数据（基于 schema_mysql.sql）
USE aeronautical_experimental_design_db;

-- 可选：先清理历史测试数据
DELETE FROM wf_process_model_version;
DELETE FROM wf_process_model;
DELETE FROM task_approval_steps;
DELETE FROM tasks;
DELETE FROM flight_sorties;
DELETE FROM sub_structures;
-- 时序图域按子级优先顺序清理（连线 → 节点 → 组；状态需求 → 总装同步 → 状态模板）
DELETE FROM aircraft_diagram_line;
DELETE FROM aircraft_diagram_node;
DELETE FROM aircraft_diagram_group;
DELETE FROM aircraft_fun_item_air_status;
DELETE FROM aircraft_air_status_sync;
DELETE FROM aircraft_air_status_template;
-- 试验视图规划三表按子级优先顺序清理（功能点 → 功能项 → 试验项）
DELETE FROM aircraft_fun_test_points;
DELETE FROM aircraft_fun_test_items;
DELETE FROM aircraft_test_items;
-- 功能项约束条件按子级优先顺序清理（文件子表 → 主表 → 文件元数据）
DELETE FROM aircraft_fun_item_constraint_file;
DELETE FROM aircraft_fun_item_constraint;
DELETE FROM sys_file_info;
DELETE FROM aircraft_models_part;
DELETE FROM sys_dict;
DELETE FROM aircraft_specifications;
DELETE FROM aircraft_model_users;
DELETE FROM aircraft_models;
DELETE FROM users;

-- 用户
-- 密码暂为明文（BCrypt 运行时校验异常排查中，待修复后改回哈希）：admin01/admin123，其余均为 123456
INSERT INTO users (id, username, password_hash, display_name, role, department, avatar_url)
VALUES
('11111111111111111111111111111001', 'admin01', 'admin123', '系统管理员', 'admin', '信息中心', 'https://example.com/avatar/admin01.png'),
('11111111111111111111111111111002', 'eng_zhang', '123456', '张工', 'engineer', '总体设计部', 'https://example.com/avatar/eng_zhang.png'),
('11111111111111111111111111111003', 'mgr_wang', '123456', '王经理', 'manager', '项目管理部', 'https://example.com/avatar/mgr_wang.png'),
('11111111111111111111111111111004', 'insp_liu', '123456', '刘检验', 'inspector', '质量保证部', 'https://example.com/avatar/insp_liu.png'),
('11111111111111111111111111111005', 'op_chen', '123456', '陈操作员', 'operator', '试飞中心', 'https://example.com/avatar/op_chen.png');

-- 机型
INSERT INTO aircraft_models (id, model_uid, name, code, manufacturer, type, status, description)
VALUES
('22222222222222222222222222222001', 'MODEL-UID-001', '苍穹-10', 'SKY-10', '航空工业集团A', 'fighter', 'prototype', '单座中型战斗机原型机'),
('22222222222222222222222222222002', 'MODEL-UID-002', '远航-20', 'VOY-20', '航空工业集团B', 'transport', 'production', '中大型运输机量产型号');

-- 机型授权（机型-用户映射）
INSERT INTO aircraft_model_users (id, model_id, user_id)
VALUES
('88888888888888888888888888888001', '22222222222222222222222222222001', '11111111111111111111111111111002'),
('88888888888888888888888888888002', '22222222222222222222222222222001', '11111111111111111111111111111003'),
('88888888888888888888888888888003', '22222222222222222222222222222002', '11111111111111111111111111111005');

-- 机型规格（每个机型唯一一条）
INSERT INTO aircraft_specifications (
  id, model_id, length_value, wingspan_value, height_value, max_speed_value, range_value, ceiling_value, crew_count
)
VALUES
('33333333333333333333333333333001', '22222222222222222222222222222001', '15.2m', '11.8m', '4.9m', '2.0Mach', '1800km', '18000m', 1),
('33333333333333333333333333333002', '22222222222222222222222222222002', '47.0m', '45.0m', '15.6m', '920km/h', '7800km', '12500m', 4);

-- 分层结构（含父子关系）
INSERT INTO sub_structures (
  id, structure_uid, model_id, parent_id, name, code, type, material, weight_value, status
)
VALUES
('44444444444444444444444444444001', 'STRU-UID-001', '22222222222222222222222222222001', NULL, '机身总成', 'FUS-ASM', 'assembly', '铝锂合金', '3200kg', 'approved'),
('44444444444444444444444444444002', 'STRU-UID-002', '22222222222222222222222222222001', '44444444444444444444444444444001', '前机身段', 'FUS-FRONT', 'component', '复合材料', '980kg', 'review'),
('44444444444444444444444444444003', 'STRU-UID-003', '22222222222222222222222222222002', NULL, '机翼总成', 'WING-ASM', 'assembly', '碳纤维', '5400kg', 'production');

-- 架次
INSERT INTO flight_sorties (
  id, sortie_uid, model_id, sortie_number, tail_number, status, total_flight_hours,
  last_flight_date, next_maintenance_date, location, pilot_name, notes
)
VALUES
('55555555555555555555555555555001', 'SORTIE-UID-001', '22222222222222222222222222222001', 'SRT-2026-0001', 'CN-FT-001', 'ready', 126, '2026-04-25', '2026-05-10', '西北试飞基地', '李飞', '状态良好，可执行高速科目'),
('55555555555555555555555555555002', 'SORTIE-UID-002', '22222222222222222222222222222002', 'SRT-2026-0038', 'CN-TR-038', 'maintenance', 982, '2026-04-12', '2026-05-02', '华东保障基地', '周航', '例行大修进行中');

-- 任务
INSERT INTO tasks (
  id, task_uid, title, description, type, priority, status, model_id, sortie_id, created_by, current_step, deadline
)
VALUES
('66666666666666666666666666666001', 'TASK-UID-001', '苍穹-10机翼载荷优化', '针对高过载机动场景优化机翼根部结构与材料布局。', 'design', 'high', 'in-review', '22222222222222222222222222222001', '55555555555555555555555555555001', '11111111111111111111111111111002', 2, '2026-05-20'),
('66666666666666666666666666666002', 'TASK-UID-002', '远航-20液压系统例检', '执行批次38架次维护前液压回路专项检查。', 'maintenance', 'medium', 'pending', '22222222222222222222222222222002', '55555555555555555555555555555002', '11111111111111111111111111111005', 0, '2026-05-06'),
('66666666666666666666666666666003', 'TASK-UID-003', '试飞数据一致性复核', '复核近三个月试飞数据采集规范与存档一致性。', 'inspection', 'urgent', 'draft', NULL, NULL, '11111111111111111111111111111003', 0, '2026-05-15');

-- 任务审批步骤（同一任务 step_order 唯一）
INSERT INTO task_approval_steps (
  id, step_uid, task_id, step_order, step_name, role, approver_user_id, status, comment_text, approved_at
)
VALUES
('77777777777777777777777777777001', 'STEP-UID-001', '66666666666666666666666666666001', 1, '工程师初审', 'engineer', '11111111111111111111111111111002', 'approved', '技术方案完整，进入管理评审。', '2026-04-28 09:30:00'),
('77777777777777777777777777777002', 'STEP-UID-002', '66666666666666666666666666666001', 2, '管理评审', 'manager', '11111111111111111111111111111003', 'pending', NULL, NULL),
('77777777777777777777777777777003', 'STEP-UID-003', '66666666666666666666666666666002', 1, '检验确认', 'inspector', '11111111111111111111111111111004', 'pending', NULL, NULL),
('77777777777777777777777777777004', 'STEP-UID-004', '66666666666666666666666666666003', 1, '管理员分派', 'admin', '11111111111111111111111111111001', 'skipped', '草稿阶段暂不流转审批。', NULL);

-- 字典（部件类型）
INSERT INTO sys_dict (id, code, name, sort_order, remark, created_by)
VALUES
('99999999999999999999999999999001', 'PART_TYPE_FUSELAGE', '机身', 1, '机身结构部件', '11111111111111111111111111111001'),
('99999999999999999999999999999002', 'PART_TYPE_WING', '机翼', 2, '机翼结构部件', '11111111111111111111111111111001'),
('99999999999999999999999999999003', 'PART_TYPE_TAIL', '尾翼', 3, '尾翼结构部件', '11111111111111111111111111111001'),
('99999999999999999999999999999004', 'PART_TYPE_LANDING_GEAR', '起落架', 4, '起落架结构部件', '11111111111111111111111111111001');

-- 机型结构部件（含父子关系）
INSERT INTO aircraft_models_part (id, code, name, model_id, parent_id, part_type, validity, created_by)
VALUES
('aaaaaaaaaaaaaaaaaaaaaaaaaaaa0001', 'FUS-FRONT', '前机身段', '22222222222222222222222222222001', NULL, '99999999999999999999999999999001', '1', '11111111111111111111111111111002'),
('aaaaaaaaaaaaaaaaaaaaaaaaaaaa0002', 'FUS-FRONT-SKIN', '前机身蒙皮', '22222222222222222222222222222001', 'aaaaaaaaaaaaaaaaaaaaaaaaaaaa0001', '99999999999999999999999999999001', '1', '11111111111111111111111111111002'),
('aaaaaaaaaaaaaaaaaaaaaaaaaaaa0003', 'WING-MAIN', '主翼', '22222222222222222222222222222001', NULL, '99999999999999999999999999999002', '1', '11111111111111111111111111111002');

-- 试验视图规划：试验项（released 态；业务规则要求「上一级未发布不能新增」功能项，故种子置为已发布）
INSERT INTO aircraft_test_items (
  id, model_id, part_id, template_id, code, name, description, type_id, test_type,
  test_method, test_environment, validity, secret_level, release_state,
  created_by, released_by, released_at
)
VALUES
('bbbbbbbbbbbbbbbbbbbbbbbbbbbb0001', '22222222222222222222222222222001', 'aaaaaaaaaaaaaaaaaaaaaaaaaaaa0001', NULL, 'TI-001', '前机身静力试验', '前机身段静力逐级加载验证', NULL, 'STATIC', '逐级加载', '结构试验室', '1', '内部', 'released', '11111111111111111111111111111002', '11111111111111111111111111111002', '2026-10-17 11:00:00');

-- 试验视图规划：功能项（draft 态，含实施单位，可直接演示发布并级联其下功能点）
INSERT INTO aircraft_fun_test_items (
  id, test_item_id, model_id, template_id, stage_id, code, name, description, test_type,
  safety_precautions, test_model, distribution_unit, validity, secret_level, test_environment,
  test_duration, experimental_resources, personnel_requirements, preconditions, release_state,
  sindex, all_sort, created_by
)
VALUES
('cccccccccccccccccccccccccccc0001', 'bbbbbbbbbbbbbbbbbbbbbbbbbbbb0001', '22222222222222222222222222222001', NULL, NULL, 'FI-001', '前机身承压功能验证', '验证前机身承压功能', 'FUNCTION', '加载前检查防护', '地面试验', 'eeeeeeeeeeeeeeeeeeeeeeeeeeee0001', '1', '内部', '结构试验室', '8h', '液压加载系统', '试验工程师 2 人', '结构部件安装完毕', 'draft', 1, 1, '11111111111111111111111111111002');

-- 试验视图规划：功能点（draft 态，随所属功能项发布级联）
INSERT INTO aircraft_fun_test_points (
  id, fun_test_item_id, test_item_id, point_id, code, name, target, content, note, bind_valid,
  sequences, description, demand_id, validity, secret_level, release_state, sindex, created_by
)
VALUES
('dddddddddddddddddddddddddddd0001', 'cccccccccccccccccccccccccccc0001', 'bbbbbbbbbbbbbbbbbbbbbbbbbbbb0001', NULL, 'FP-001', '承压上限验证点', '验证承压上限', '分级加压至上限', '记录应变数据', NULL, '1', '承压功能点', NULL, '1', '内部', 'draft', 1, '11111111111111111111111111111002');

-- 时序图演示：功能项（GN-001~GN-008，released；复用既有试验项/机型 UUID，对应测试页 MOCK_INIT 的 f1~f8）
-- 说明：既有 FI-001 为 draft 且 validity='1'（已具备有效性，无需补 UPDATE），不进入时序图选择列表的
--       released 过滤结果，保留原试验规划用途；时序图连通组与 GN-005 孤立组引用下列已发布功能项，
--       另 1 个孤立组复用既有 FI-001（无状态需求，计算不合格样例）。
INSERT INTO aircraft_fun_test_items (
  id, test_item_id, model_id, template_id, stage_id, code, name, description, test_type,
  safety_precautions, test_model, distribution_unit, validity, secret_level, test_environment,
  test_duration, experimental_resources, personnel_requirements, preconditions, release_state,
  sindex, all_sort, created_by, released_by, released_at
)
VALUES
('cccccccccccccccccccccccccccc0011', 'bbbbbbbbbbbbbbbbbbbbbbbbbbbb0001', '22222222222222222222222222222001', NULL, NULL, 'GN-001', '全机地面试验', '时序图演示：全机地面试验', 'FUNCTION', '试验前检查防护措施', '地面试验', 'eeeeeeeeeeeeeeeeeeeeeeeeeeee0001', '1-2', '内部', '结构试验室', '8h', '液压加载系统', '试验工程师 2 人', '结构部件安装完毕', 'released', 1, 1, '11111111111111111111111111111002', '11111111111111111111111111111002', '2026-10-25 10:00:00'),
('cccccccccccccccccccccccccccc0012', 'bbbbbbbbbbbbbbbbbbbbbbbbbbbb0001', '22222222222222222222222222222001', NULL, NULL, 'GN-002', '动力装置检查', '时序图演示：动力装置检查', 'FUNCTION', '试验前检查防护措施', '地面试验', 'eeeeeeeeeeeeeeeeeeeeeeeeeeee0001', '1-2', '内部', '结构试验室', '8h', '液压加载系统', '试验工程师 2 人', '结构部件安装完毕', 'released', 2, 2, '11111111111111111111111111111002', '11111111111111111111111111111002', '2026-10-25 10:00:00'),
('cccccccccccccccccccccccccccc0013', 'bbbbbbbbbbbbbbbbbbbbbbbbbbbb0001', '22222222222222222222222222222001', NULL, NULL, 'GN-003', '飞控系统试验', '时序图演示：飞控系统试验', 'FUNCTION', '试验前检查防护措施', '地面试验', 'eeeeeeeeeeeeeeeeeeeeeeeeeeee0001', '1-2', '内部', '结构试验室', '8h', '液压加载系统', '试验工程师 2 人', '结构部件安装完毕', 'released', 3, 3, '11111111111111111111111111111002', '11111111111111111111111111111002', '2026-10-25 10:00:00'),
('cccccccccccccccccccccccccccc0014', 'bbbbbbbbbbbbbbbbbbbbbbbbbbbb0001', '22222222222222222222222222222001', NULL, NULL, 'GN-004', '航电系统试验', '时序图演示：航电系统试验', 'FUNCTION', '试验前检查防护措施', '地面试验', 'eeeeeeeeeeeeeeeeeeeeeeeeeeee0001', '1', '内部', '结构试验室', '8h', '液压加载系统', '试验工程师 2 人', '结构部件安装完毕', 'released', 4, 4, '11111111111111111111111111111002', '11111111111111111111111111111002', '2026-10-25 10:00:00'),
('cccccccccccccccccccccccccccc0015', 'bbbbbbbbbbbbbbbbbbbbbbbbbbbb0001', '22222222222222222222222222222001', NULL, NULL, 'GN-005', '燃油系统试验', '时序图演示：燃油系统试验', 'FUNCTION', '试验前检查防护措施', '地面试验', 'eeeeeeeeeeeeeeeeeeeeeeeeeeee0001', '1-2', '内部', '结构试验室', '8h', '液压加载系统', '试验工程师 2 人', '结构部件安装完毕', 'released', 5, 5, '11111111111111111111111111111002', '11111111111111111111111111111002', '2026-10-25 10:00:00'),
('cccccccccccccccccccccccccccc0016', 'bbbbbbbbbbbbbbbbbbbbbbbbbbbb0001', '22222222222222222222222222222001', NULL, NULL, 'GN-006', '液压系统试验', '时序图演示：液压系统试验', 'FUNCTION', '试验前检查防护措施', '地面试验', 'eeeeeeeeeeeeeeeeeeeeeeeeeeee0001', '1', '内部', '结构试验室', '8h', '液压加载系统', '试验工程师 2 人', '结构部件安装完毕', 'released', 6, 6, '11111111111111111111111111111002', '11111111111111111111111111111002', '2026-10-25 10:00:00'),
('cccccccccccccccccccccccccccc0017', 'bbbbbbbbbbbbbbbbbbbbbbbbbbbb0001', '22222222222222222222222222222001', NULL, NULL, 'GN-007', '环控系统试验', '时序图演示：环控系统试验', 'FUNCTION', '试验前检查防护措施', '地面试验', 'eeeeeeeeeeeeeeeeeeeeeeeeeeee0001', '1-2', '内部', '结构试验室', '8h', '液压加载系统', '试验工程师 2 人', '结构部件安装完毕', 'released', 7, 7, '11111111111111111111111111111002', '11111111111111111111111111111002', '2026-10-25 10:00:00'),
('cccccccccccccccccccccccccccc0018', 'bbbbbbbbbbbbbbbbbbbbbbbbbbbb0001', '22222222222222222222222222222001', NULL, NULL, 'GN-008', '交付前检查', '时序图演示：交付前检查（架次2）', 'FUNCTION', '试验前检查防护措施', '地面试验', 'eeeeeeeeeeeeeeeeeeeeeeeeeeee0001', '2', '内部', '结构试验室', '8h', '液压加载系统', '试验工程师 2 人', '结构部件安装完毕', 'released', 8, 8, '11111111111111111111111111111002', '11111111111111111111111111111002', '2026-10-25 10:00:00');

-- 文件元数据（种子元数据无对应物理文件，预览将 404，联调时可经上传接口重新产生真实文件）
INSERT INTO sys_file_info (id, original_name, stored_name, storage_path, content_type, file_size, biz_code, created_by)
VALUES
('ffffffffffffffffffffffffffff0001', '承压示意图.png', 'seed-image-0001.png', 'fun_item_constraint/seed-image-0001.png', 'image/png', 20480, 'fun_item_constraint', '11111111111111111111111111111002'),
('ffffffffffffffffffffffffffff0002', '试验要求说明.pdf', 'seed-file-0002.pdf', 'fun_item_constraint/seed-file-0002.pdf', 'application/pdf', 102400, 'fun_item_constraint', '11111111111111111111111111111002');

-- 功能项约束条件：功能项模式（挂 cccc 功能项）与功能点模式（挂 dddd 功能点）各一条
INSERT INTO aircraft_fun_item_constraint (
  id, fun_item_id, fun_item_type, sort_no, picture_name, picture_code, declaration,
  condition_text, important_degree, rel_obj_table, table_source, created_by
)
VALUES
('eeeeeeeeeeeeeeeeeeeeeeeeeeee0001', 'cccccccccccccccccccccccccccc0001', 'fun_item', 1, '前机身承压示意图', 'CONST-001', '试验前需完成液压系统自检，加载过程分级记录应变数据', '环境温度 15~35℃，湿度≤60%', '1', NULL, NULL, '11111111111111111111111111111002'),
('eeeeeeeeeeeeeeeeeeeeeeeeeeee0002', 'dddddddddddddddddddddddddddd0001', 'fun_point', 1, '承压上限约束图', 'CONST-002', '分级加压至上限时不得超压', '加载速率≤5kN/min', '2', NULL, NULL, '11111111111111111111111111111002');

-- 功能项约束条件文件：图片与附件各一条，挂在第一条约束条件下
INSERT INTO aircraft_fun_item_constraint_file (id, constraint_id, file_id, file_type, sort_no)
VALUES
('ffffffffffffffffffffffffffff0003', 'eeeeeeeeeeeeeeeeeeeeeeeeeeee0001', 'ffffffffffffffffffffffffffff0001', 'image', 0),
('ffffffffffffffffffffffffffff0004', 'eeeeeeeeeeeeeeeeeeeeeeeeeeee0001', 'ffffffffffffffffffffffffffff0002', 'attachment', 0);

-- ============================================================
-- 时序图域演示数据（对应 docs/test-pages/timing-diagram.html 的 MOCK_INIT；
-- 机型 JX-001 映射为既有种子 SKY-10（222...001），功能项 GN-001~GN-007 复用既有试验项与机型）
-- 图组：g1 = GN-001/002/003/004/006 连通分量（5 节点 6 线，含一对双向线）；
--       g2 = GN-005 孤立节点；g3 = 既有功能项 FI-001 孤立节点（复用既有种子 UUID，无状态需求，计算不合格样例）。
-- 说明：MOCK 的 JX-002 演示组与架次 2 的 GN-008 组未落库；总装同步保留 SKY-10 架次 2
--       与 VOY-20 样例行，用于验证按 (jxbm, jxjc) 查询/全量刷新。
-- ============================================================

-- 时序图组（3 组：1 个连通分量组 + 2 个孤立节点组）
INSERT INTO aircraft_diagram_group (id, model_id, sortie, created_by)
VALUES
('9a9a9a9a9a9a9a9a9a9a9a9a9a9a0001', '22222222222222222222222222222001', 1, '11111111111111111111111111111002'),
('9a9a9a9a9a9a9a9a9a9a9a9a9a9a0002', '22222222222222222222222222222001', 1, '11111111111111111111111111111002'),
('9a9a9a9a9a9a9a9a9a9a9a9a9a9a0003', '22222222222222222222222222222001', 1, '11111111111111111111111111111002');

-- 时序图节点（7 个；startup_satisfied 未计算，种子保持 NULL）
INSERT INTO aircraft_diagram_node (id, diagram_group_id, fun_test_item_id, startup_satisfied, x, y, created_by)
VALUES
('9b9b9b9b9b9b9b9b9b9b9b9b9b9b0001', '9a9a9a9a9a9a9a9a9a9a9a9a9a9a0001', 'cccccccccccccccccccccccccccc0011', NULL, 168, 36, '11111111111111111111111111111002'), -- GN-001 全机地面试验
('9b9b9b9b9b9b9b9b9b9b9b9b9b9b0002', '9a9a9a9a9a9a9a9a9a9a9a9a9a9a0001', 'cccccccccccccccccccccccccccc0012', NULL, 168, 186, '11111111111111111111111111111002'), -- GN-002 动力装置检查
('9b9b9b9b9b9b9b9b9b9b9b9b9b9b0003', '9a9a9a9a9a9a9a9a9a9a9a9a9a9a0001', 'cccccccccccccccccccccccccccc0013', NULL, 168, 336, '11111111111111111111111111111002'), -- GN-003 飞控系统试验
('9b9b9b9b9b9b9b9b9b9b9b9b9b9b0004', '9a9a9a9a9a9a9a9a9a9a9a9a9a9a0001', 'cccccccccccccccccccccccccccc0014', NULL, 168, 486, '11111111111111111111111111111002'), -- GN-004 航电系统试验
('9b9b9b9b9b9b9b9b9b9b9b9b9b9b0005', '9a9a9a9a9a9a9a9a9a9a9a9a9a9a0001', 'cccccccccccccccccccccccccccc0016', NULL, 168, 636, '11111111111111111111111111111002'), -- GN-006 液压系统试验（桥节点）
('9b9b9b9b9b9b9b9b9b9b9b9b9b9b0006', '9a9a9a9a9a9a9a9a9a9a9a9a9a9a0002', 'cccccccccccccccccccccccccccc0015', NULL, 500, 36, '11111111111111111111111111111002'), -- GN-005 燃油系统试验（孤立组）
('9b9b9b9b9b9b9b9b9b9b9b9b9b9b0007', '9a9a9a9a9a9a9a9a9a9a9a9a9a9a0003', 'cccccccccccccccccccccccccccc0001', NULL, 800, 36, '11111111111111111111111111111002'); -- FI-001 前机身承压功能验证（复用既有种子；孤立组，无状态需求）

-- 时序图连线（6 条；from=当前功能项节点，to=前置功能项节点）
INSERT INTO aircraft_diagram_line (
  id, diagram_group_id, from_node_id, to_node_id, from_fun_test_item_id, to_fun_test_item_id, created_by
)
VALUES
('9c9c9c9c9c9c9c9c9c9c9c9c9c9c0001', '9a9a9a9a9a9a9a9a9a9a9a9a9a9a0001', '9b9b9b9b9b9b9b9b9b9b9b9b9b9b0003', '9b9b9b9b9b9b9b9b9b9b9b9b9b9b0001', 'cccccccccccccccccccccccccccc0013', 'cccccccccccccccccccccccccccc0011', '11111111111111111111111111111002'), -- 飞控 ← 全机前置
('9c9c9c9c9c9c9c9c9c9c9c9c9c9c0002', '9a9a9a9a9a9a9a9a9a9a9a9a9a9a0001', '9b9b9b9b9b9b9b9b9b9b9b9b9b9b0003', '9b9b9b9b9b9b9b9b9b9b9b9b9b9b0002', 'cccccccccccccccccccccccccccc0013', 'cccccccccccccccccccccccccccc0012', '11111111111111111111111111111002'), -- 飞控 ← 动力前置
('9c9c9c9c9c9c9c9c9c9c9c9c9c9c0003', '9a9a9a9a9a9a9a9a9a9a9a9a9a9a0001', '9b9b9b9b9b9b9b9b9b9b9b9b9b9b0004', '9b9b9b9b9b9b9b9b9b9b9b9b9b9b0003', 'cccccccccccccccccccccccccccc0014', 'cccccccccccccccccccccccccccc0013', '11111111111111111111111111111002'), -- 航电 ← 飞控前置
('9c9c9c9c9c9c9c9c9c9c9c9c9c9c0004', '9a9a9a9a9a9a9a9a9a9a9a9a9a9a0001', '9b9b9b9b9b9b9b9b9b9b9b9b9b9b0001', '9b9b9b9b9b9b9b9b9b9b9b9b9b9b0002', 'cccccccccccccccccccccccccccc0011', 'cccccccccccccccccccccccccccc0012', '11111111111111111111111111111002'), -- 全机 ← 动力前置（双向样例）
('9c9c9c9c9c9c9c9c9c9c9c9c9c9c0005', '9a9a9a9a9a9a9a9a9a9a9a9a9a9a0001', '9b9b9b9b9b9b9b9b9b9b9b9b9b9b0002', '9b9b9b9b9b9b9b9b9b9b9b9b9b9b0001', 'cccccccccccccccccccccccccccc0012', 'cccccccccccccccccccccccccccc0011', '11111111111111111111111111111002'), -- 动力 ← 全机前置（双向样例）
('9c9c9c9c9c9c9c9c9c9c9c9c9c9c0006', '9a9a9a9a9a9a9a9a9a9a9a9a9a9a0001', '9b9b9b9b9b9b9b9b9b9b9b9b9b9b0004', '9b9b9b9b9b9b9b9b9b9b9b9b9b9b0005', 'cccccccccccccccccccccccccccc0014', 'cccccccccccccccccccccccccccc0016', '11111111111111111111111111111002'); -- 航电 ← 液压前置（桥边）

-- 飞机状态模板（4 条，对应 MOCK 的 ZT-01~ZT-04）
INSERT INTO aircraft_air_status_template (id, name, code, sort, created_by)
VALUES
('9d9d9d9d9d9d9d9d9d9d9d9d9d9d0001', '通电检查', 'ZT-01', 1, '11111111111111111111111111111002'),
('9d9d9d9d9d9d9d9d9d9d9d9d9d9d0002', '全机通电', 'ZT-02', 2, '11111111111111111111111111111002'),
('9d9d9d9d9d9d9d9d9d9d9d9d9d9d0003', '地面滑行', 'ZT-03', 3, '11111111111111111111111111111002'),
('9d9d9d9d9d9d9d9d9d9d9d9d9d9d0004', '液压源',   'ZT-04', 4, '11111111111111111111111111111002');

-- 功能项-飞机状态需求（8 条，status='F'；FI-001 无需求，计算不合格样例）
INSERT INTO aircraft_fun_item_air_status (
  id, template_id, fun_test_item_id, status, air_number, remark, created_by
)
VALUES
('9e9e9e9e9e9e9e9e9e9e9e9e9e9e0001', '9d9d9d9d9d9d9d9d9d9d9d9d9d9d0001', 'cccccccccccccccccccccccccccc0011', 'F', 2, '全机地面试验：通电检查需求2台', '11111111111111111111111111111002'),
('9e9e9e9e9e9e9e9e9e9e9e9e9e9e0002', '9d9d9d9d9d9d9d9d9d9d9d9d9d9d0002', 'cccccccccccccccccccccccccccc0011', 'F', 1, '全机地面试验：全机通电需求1台', '11111111111111111111111111111002'),
('9e9e9e9e9e9e9e9e9e9e9e9e9e9e0003', '9d9d9d9d9d9d9d9d9d9d9d9d9d9d0001', 'cccccccccccccccccccccccccccc0012', 'F', 1, '动力装置检查：通电检查需求1台（总装2台，超量不合格样例）', '11111111111111111111111111111002'),
('9e9e9e9e9e9e9e9e9e9e9e9e9e9e0004', '9d9d9d9d9d9d9d9d9d9d9d9d9d9d0003', 'cccccccccccccccccccccccccccc0013', 'F', 1, '飞控系统试验：地面滑行需求1台', '11111111111111111111111111111002'),
('9e9e9e9e9e9e9e9e9e9e9e9e9e9e0005', '9d9d9d9d9d9d9d9d9d9d9d9d9d9d0004', 'cccccccccccccccccccccccccccc0013', 'F', 1, '飞控系统试验：液压源需求1台', '11111111111111111111111111111002'),
('9e9e9e9e9e9e9e9e9e9e9e9e9e9e0006', '9d9d9d9d9d9d9d9d9d9d9d9d9d9d0002', 'cccccccccccccccccccccccccccc0014', 'F', 1, '航电系统试验：全机通电需求1台', '11111111111111111111111111111002'),
('9e9e9e9e9e9e9e9e9e9e9e9e9e9e0007', '9d9d9d9d9d9d9d9d9d9d9d9d9d9d0003', 'cccccccccccccccccccccccccccc0015', 'F', 1, '燃油系统试验：地面滑行需求1台（AO 缺失不合格样例）', '11111111111111111111111111111002'),
('9e9e9e9e9e9e9e9e9e9e9e9e9e9e0008', '9d9d9d9d9d9d9d9d9d9d9d9d9d9d0001', 'cccccccccccccccccccccccccccc0016', 'F', 1, '液压系统试验：通电检查需求1台', '11111111111111111111111111111002');

-- 飞机状态总装同步（7 条；jxbm 对应机型 code：SKY-10 / VOY-20；jxjc 对应架次）
INSERT INTO aircraft_air_status_sync (id, jxbm, mc, xh, th, llsl, ajsl, jxjc)
VALUES
('9f9f9f9f9f9f9f9f9f9f9f9f9f9f0001', 'SKY-10', '苍穹-10', 'ZT-01', 'TH-001', '2', '2', '1'),
('9f9f9f9f9f9f9f9f9f9f9f9f9f9f0002', 'SKY-10', '苍穹-10', 'ZT-02', 'TH-002', '1', '1', '1'),
('9f9f9f9f9f9f9f9f9f9f9f9f9f9f0003', 'SKY-10', '苍穹-10', 'ZT-03', 'TH-003', '1', '1', '1'),
('9f9f9f9f9f9f9f9f9f9f9f9f9f9f0004', 'SKY-10', '苍穹-10', 'ZT-04', 'TH-004', '1', '1', '1'),
('9f9f9f9f9f9f9f9f9f9f9f9f9f9f0005', 'SKY-10', '苍穹-10', 'ZT-99', 'TH-099', '5', '5', '1'),
('9f9f9f9f9f9f9f9f9f9f9f9f9f9f0006', 'SKY-10', '苍穹-10', 'ZT-01', 'TH-001', '1', '1', '2'),
('9f9f9f9f9f9f9f9f9f9f9f9f9f9f0007', 'VOY-20', '远航-20', 'ZT-01', 'TH-001', '1', '1', '1');

-- 工作流设计：一条未发布草稿。processKey 仅为测试数据，不代表已上线的审批流程。
INSERT INTO wf_process_model (
  id, process_key, name, description, status, latest_version,
  draft_version_id, active_version_id, created_by, updated_by
) VALUES (
  'wd000000000000000000000000000001',
  'sampleDesignFlow',
  '示例流程设计',
  '',
  'draft',
  1,
  'wd000000000000000000000000000002',
  NULL,
  '11111111111111111111111111111001',
  '11111111111111111111111111111001'
);

INSERT INTO wf_process_model_version (
  id, model_id, version, bpmn_xml, status, remark, created_by
) VALUES (
  'wd000000000000000000000000000002',
  'wd000000000000000000000000000001',
  1,
  '',
  'draft',
  '',
  '11111111111111111111111111111001'
);
