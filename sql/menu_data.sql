INSERT INTO `sys_menu` (`id`, `menu_key`, `title`, `path`, `icon`, `parent_id`, `sort_order`, `is_visible`, `status`) VALUES
('11111111-1111-1111-1111-111111111111', 'menu-home', '首页', '/', 'LayoutGrid', NULL, 1, 1, 1),
('22222222-2222-2222-2222-222222222222', 'menu-models', '机型管理', '/models', 'Plane', NULL, 2, 1, 1),
('33333333-3333-3333-3333-333333333333', 'menu-structures', '结构编辑', '/structures', 'Layers', NULL, 3, 1, 1),
('44444444-4444-4444-4444-444444444444', 'menu-sorties', '架次管理', '/sorties', 'ClipboardList', NULL, 4, 1, 1),
('55555555-5555-5555-5555-555555555555', 'menu-tasks', '任务审批', '/tasks', 'FileCheck', NULL, 5, 1, 1),
('10101010-1010-1010-1010-101010101010', 'menu-test-planning', '试验视图规划1', '/test-planning', 'ListTree', NULL, 6, 1, 1),
('66666666-6666-6666-6666-666666666666', 'menu-test-hub', '测试中心', NULL, 'FlaskConical', NULL, 7, 1, 1),
('77777777-7777-7777-7777-777777777777', 'menu-test-page-one', '测试页面一', '/test-hub/page-one', 'FileCheck', '66666666-6666-6666-6666-666666666666', 1, 1, 1),
('88888888-8888-8888-8888-888888888888', 'menu-test-page-two', '测试页面二', '/test-hub/page-two', 'FileCheck', '66666666-6666-6666-6666-666666666666', 2, 1, 1),
('99999999-9999-9999-9999-999999999999', 'menu-settings', '系统设置', '/settings', 'Settings', NULL, 99, 1, 1);
