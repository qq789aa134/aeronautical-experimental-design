CREATE TABLE IF NOT EXISTS `sys_menu` (
  `id` VARCHAR(64) NOT NULL COMMENT '主键ID',
  `menu_key` VARCHAR(64) NOT NULL COMMENT '菜单唯一编码',
  `title` VARCHAR(64) NOT NULL COMMENT '菜单名称',
  `path` VARCHAR(255) DEFAULT NULL COMMENT '路由路径',
  `icon` VARCHAR(64) NOT NULL COMMENT '图标名称(lucide)',
  `parent_id` VARCHAR(64) DEFAULT NULL COMMENT '父菜单ID',
  `sort_order` INT NOT NULL DEFAULT 0 COMMENT '排序号(从小到大)',
  `is_visible` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否可见:1是0否',
  `status` TINYINT(1) NOT NULL DEFAULT 1 COMMENT '状态:1启用0禁用',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_menu_menu_key` (`menu_key`),
  KEY `idx_sys_menu_parent_id` (`parent_id`),
  KEY `idx_sys_menu_sort_order` (`sort_order`),
  CONSTRAINT `fk_sys_menu_parent` FOREIGN KEY (`parent_id`) REFERENCES `sys_menu` (`id`) ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='系统菜单表';



