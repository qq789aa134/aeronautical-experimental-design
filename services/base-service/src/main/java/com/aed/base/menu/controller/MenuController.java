package com.aed.base.menu.controller;

import com.aed.common.web.ApiResponse;
import com.aed.base.menu.dto.MenuTreeNode;
import com.aed.base.menu.entity.SysMenuEntity;
import com.aed.base.menu.service.MenuDomainService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/base/menu")
public class MenuController {

    private final MenuDomainService menuDomainService;

    public MenuController(MenuDomainService menuDomainService) {
        this.menuDomainService = menuDomainService;
    }

    /**
     * 获取当前可见且启用的菜单树, 默认给前台导航使用。
     */
    @PreAuthorize("hasAuthority('menu:query')")
    @GetMapping("/tree")
    public ApiResponse<List<MenuTreeNode>> tree() {
        return ApiResponse.ok(menuDomainService.listVisibleMenuTree());
    }

    /**
     * 获取菜单树, includeDisabled=true 时返回全部菜单, 便于后台管理。
     */
    @PreAuthorize("hasAuthority('menu:query')")
    @GetMapping
    public ApiResponse<List<MenuTreeNode>> list(@RequestParam(defaultValue = "false") boolean includeDisabled) {
        if (includeDisabled) {
            return ApiResponse.ok(menuDomainService.listAllMenuTree());
        }
        return ApiResponse.ok(menuDomainService.listVisibleMenuTree());
    }

    /**
     * 按菜单编码查询菜单原始信息。
     */
    @PreAuthorize("hasAuthority('menu:query')")
    @GetMapping("/{menuKey}")
    public ApiResponse<SysMenuEntity> detail(@PathVariable String menuKey) {
        SysMenuEntity menu = menuDomainService.getByMenuKey(menuKey);
        if (menu == null) {
            return ApiResponse.fail("未找到对应菜单: " + menuKey);
        }
        return ApiResponse.ok(menu);
    }
}
