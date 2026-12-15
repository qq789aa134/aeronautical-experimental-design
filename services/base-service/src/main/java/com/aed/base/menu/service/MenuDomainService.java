package com.aed.base.menu.service;

import com.aed.base.menu.dto.MenuTreeNode;
import com.aed.base.menu.entity.SysMenuEntity;
import com.aed.base.menu.mapper.SysMenuMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class MenuDomainService {

    private final SysMenuMapper sysMenuMapper;

    public MenuDomainService(SysMenuMapper sysMenuMapper) {
        this.sysMenuMapper = sysMenuMapper;
    }

    /**
     * 查询启用且可见的菜单并构建树, 用于前端动态菜单渲染。
     */
    public List<MenuTreeNode> listVisibleMenuTree() {
        List<SysMenuEntity> menuList = sysMenuMapper.selectList(new LambdaQueryWrapper<SysMenuEntity>()
                .eq(SysMenuEntity::getStatus, 1)
                .eq(SysMenuEntity::getIsVisible, 1)
                .orderByAsc(SysMenuEntity::getSortOrder)
                .orderByAsc(SysMenuEntity::getCreatedAt));
        return buildTree(menuList);
    }

    /**
     * 查询所有菜单(包含禁用或隐藏), 用于后台管理场景。
     */
    public List<MenuTreeNode> listAllMenuTree() {
        List<SysMenuEntity> menuList = sysMenuMapper.selectList(new LambdaQueryWrapper<SysMenuEntity>()
                .orderByAsc(SysMenuEntity::getSortOrder)
                .orderByAsc(SysMenuEntity::getCreatedAt));
        return buildTree(menuList);
    }

    public SysMenuEntity getByMenuKey(String menuKey) {
        return sysMenuMapper.selectOne(new LambdaQueryWrapper<SysMenuEntity>()
                .eq(SysMenuEntity::getMenuKey, menuKey));
    }

    private List<MenuTreeNode> buildTree(List<SysMenuEntity> menuList) {
        Map<String, MenuTreeNode> nodeMap = new LinkedHashMap<>();
        for (SysMenuEntity entity : menuList) {
            MenuTreeNode node = toNode(entity);
            nodeMap.put(node.getId(), node);
        }

        List<MenuTreeNode> roots = new ArrayList<>();
        for (MenuTreeNode node : nodeMap.values()) {
            String parentId = node.getParentId();
            if (parentId == null || parentId.isBlank()) {
                roots.add(node);
                continue;
            }
            MenuTreeNode parent = nodeMap.get(parentId);
            if (parent == null) {
                // 父节点丢失时回挂到根节点, 避免前端菜单不可见。
                roots.add(node);
                continue;
            }
            parent.getChildren().add(node);
        }

        sortNodesRecursively(roots);
        return roots;
    }

    private void sortNodesRecursively(List<MenuTreeNode> nodes) {
        nodes.sort(Comparator.comparing(MenuTreeNode::getSortOrder, Comparator.nullsLast(Integer::compareTo)));
        for (MenuTreeNode node : nodes) {
            if (!node.getChildren().isEmpty()) {
                sortNodesRecursively(node.getChildren());
            }
        }
    }

    private MenuTreeNode toNode(SysMenuEntity entity) {
        MenuTreeNode node = new MenuTreeNode();
        node.setId(entity.getId());
        node.setMenuKey(entity.getMenuKey());
        node.setTitle(entity.getTitle());
        node.setPath(entity.getPath());
        node.setIcon(entity.getIcon());
        node.setParentId(entity.getParentId());
        node.setSortOrder(entity.getSortOrder());
        node.setVisible(entity.getIsVisible() != null && entity.getIsVisible() == 1);
        node.setEnabled(entity.getStatus() != null && entity.getStatus() == 1);
        return node;
    }
}
