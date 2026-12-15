package com.aed.aircraft.service;

import com.aed.aircraft.client.ModelStructureSyncClient;
import com.aed.aircraft.dto.PartSyncRequest;
import com.aed.aircraft.dto.PartTreeNode;
import com.aed.aircraft.dto.PartTreeTrimRequest;
import com.aed.aircraft.entity.AircraftModelEntity;
import com.aed.aircraft.entity.AircraftModelPartEntity;
import com.aed.aircraft.mapper.AircraftMapper;
import com.aed.aircraft.mapper.AircraftModelPartMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
public class AircraftModelPartDomainService {

    private final AircraftModelPartMapper partMapper;
    private final AircraftMapper aircraftMapper;
    private final ModelStructureSyncClient structureSyncClient;

    public AircraftModelPartDomainService(AircraftModelPartMapper partMapper, AircraftMapper aircraftMapper,
                                          ModelStructureSyncClient structureSyncClient) {
        this.partMapper = partMapper;
        this.aircraftMapper = aircraftMapper;
        this.structureSyncClient = structureSyncClient;
    }

    /**
     * 查询结构部件列表，可按机型过滤。
     *
     * @param modelId 机型 ID（可为空，为空返回全部）
     */
    public List<AircraftModelPartEntity> listParts(String modelId) {
        LambdaQueryWrapper<AircraftModelPartEntity> wrapper = new LambdaQueryWrapper<>();
        if (modelId != null && !modelId.isBlank()) {
            wrapper.eq(AircraftModelPartEntity::getModelId, modelId);
        }
        wrapper.orderByAsc(AircraftModelPartEntity::getCode);
        return partMapper.selectList(wrapper);
    }

    /**
     * 按 ID 查询结构部件。
     */
    public AircraftModelPartEntity getPart(String id) {
        return partMapper.selectById(id);
    }

    /**
     * 新建结构部件，校验所属机型存在。
     */
    public AircraftModelPartEntity createPart(AircraftModelPartEntity part) {
        requireModelExists(part.getModelId());
        partMapper.insert(part);
        return partMapper.selectById(part.getId());
    }

    /**
     * 按 ID 更新结构部件。
     */
    public AircraftModelPartEntity updatePart(String id, AircraftModelPartEntity part) {
        requirePartExists(id);
        if (part.getModelId() != null && !part.getModelId().isBlank()) {
            requireModelExists(part.getModelId());
        }
        part.setId(id);
        partMapper.updateById(part);
        return partMapper.selectById(id);
    }

    /**
     * 删除结构部件；存在子部件时拒绝删除并返回原因。
     */
    public void deletePart(String id) {
        requirePartExists(id);
        Long childCount = partMapper.selectCount(new LambdaQueryWrapper<AircraftModelPartEntity>()
                .eq(AircraftModelPartEntity::getParentId, id));
        if (childCount != null && childCount > 0) {
            throw new IllegalArgumentException("该部件存在子部件，无法删除，请先删除子部件");
        }
        partMapper.deleteById(id);
    }

    /**
     * 查询某机型下的结构部件树。
     *
     * @param modelId 机型 ID
     */
    public List<PartTreeNode> listPartTree(String modelId) {
        List<AircraftModelPartEntity> parts = partMapper.selectList(new LambdaQueryWrapper<AircraftModelPartEntity>()
                .eq(AircraftModelPartEntity::getModelId, modelId)
                .orderByAsc(AircraftModelPartEntity::getCode));
        return buildTree(parts);
    }

    /**
     * 裁剪机型结构树：以提交的结构树为主要结构落库。
     * 规则：
     * 1. 删除原结构中提交树里不存在的节点；
     * 2. 提交树中新增（原结构不存在）的节点忽略不落库；
     * 3. 保留节点的父级关系以提交树为准，提交的父节点被剔除时该节点置为根节点。
     *
     * @param request 机型 ID 与提交的结构树
     * @return 裁剪后的结构部件树
     */
    @Transactional
    public List<PartTreeNode> trimPartTree(PartTreeTrimRequest request) {
        if (request == null || request.modelId() == null || request.modelId().isBlank()) {
            throw new IllegalArgumentException("机型 ID 不能为空");
        }
        if (request.tree() == null || request.tree().isEmpty()) {
            throw new IllegalArgumentException("结构树不能为空");
        }
        requireModelExists(request.modelId());

        List<AircraftModelPartEntity> originalParts = partMapper.selectList(new LambdaQueryWrapper<AircraftModelPartEntity>()
                .eq(AircraftModelPartEntity::getModelId, request.modelId()));
        Map<String, AircraftModelPartEntity> originalMap = new LinkedHashMap<>();
        for (AircraftModelPartEntity part : originalParts) {
            originalMap.put(part.getId(), part);
        }

        // 展平提交树：节点 ID -> 提交的父节点 ID（空 ID 节点忽略，视为新增节点不落库）
        Map<String, String> submittedParentMap = new LinkedHashMap<>();
        collectSubmittedNodes(request.tree(), submittedParentMap);
        if (submittedParentMap.isEmpty()) {
            // 提交树未包含任何有效节点，拒绝执行，避免清空整个结构
            throw new IllegalArgumentException("结构树不能为空");
        }

        // 保留节点 = 提交树与原结构的交集
        Set<String> keptIds = new HashSet<>();
        for (String id : submittedParentMap.keySet()) {
            if (originalMap.containsKey(id)) {
                keptIds.add(id);
            }
        }

        // 删除原结构中提交树里不存在的节点
        List<String> toDelete = new ArrayList<>();
        for (String id : originalMap.keySet()) {
            if (!keptIds.contains(id)) {
                toDelete.add(id);
            }
        }
        if (!toDelete.isEmpty()) {
            partMapper.deleteByIds(toDelete);
        }

        // 保留节点的父级关系以提交树为准；提交的父节点未保留时置为根节点
        for (String id : keptIds) {
            AircraftModelPartEntity part = originalMap.get(id);
            String submittedParentId = submittedParentMap.get(id);
            if (submittedParentId != null && !keptIds.contains(submittedParentId)) {
                submittedParentId = null;
            }
            if (!Objects.equals(part.getParentId(), submittedParentId)) {
                partMapper.update(null, new LambdaUpdateWrapper<AircraftModelPartEntity>()
                        .eq(AircraftModelPartEntity::getId, id)
                        .set(AircraftModelPartEntity::getParentId, submittedParentId));
            }
        }

        return listPartTree(request.modelId());
    }

    /**
     * 递归展平提交的结构树，收集节点 ID 与其提交的父节点 ID；空 ID 节点忽略但仍继续遍历其子节点。
     */
    private void collectSubmittedNodes(List<PartTreeNode> nodes, Map<String, String> submittedParentMap) {
        if (nodes == null) {
            return;
        }
        for (PartTreeNode node : nodes) {
            if (node == null) {
                continue;
            }
            String id = node.getId();
            if (id != null && !id.isBlank()) {
                String parentId = (node.getParentId() == null || node.getParentId().isBlank()) ? null : node.getParentId();
                submittedParentMap.put(id, parentId);
            }
            collectSubmittedNodes(node.getChildren(), submittedParentMap);
        }
    }

    /**
     * 同步机型结构：按机型编号从第三方获取整个机型结构树，整体替换本系统该机型的结构部件。
     * 规则：
     * 1. 第三方返回数据只能是一个结构实体，多个实体时不执行同步并返回提示；
     * 2. 主键 id、创建人、创建时间由本系统生成，不使用第三方原始属性值；
     * 3. 父级关系按第三方结构树重映射（第三方 ID 仅作映射依据）。
     *
     * @param request 机型编号与创建人
     * @return 同步后的结构部件树
     */
    @Transactional
    public List<PartTreeNode> syncPartStructure(PartSyncRequest request) {
        if (request == null || request.modelCode() == null || request.modelCode().isBlank()) {
            throw new IllegalArgumentException("机型编号不能为空");
        }
        AircraftModelEntity model = aircraftMapper.selectOne(new LambdaQueryWrapper<AircraftModelEntity>()
                .eq(AircraftModelEntity::getCode, request.modelCode()));
        if (model == null) {
            throw new IllegalArgumentException("机型不存在");
        }

        // 调用第三方获取机型结构（预留：当前为内部模拟数据）
        List<PartTreeNode> thirdPartyEntities = structureSyncClient.fetchModelStructure(request.modelCode());
        if (thirdPartyEntities == null || thirdPartyEntities.isEmpty()) {
            throw new IllegalArgumentException("第三方未返回结构数据");
        }
        if (thirdPartyEntities.size() > 1) {
            throw new IllegalArgumentException("第三方返回多个结构实体，无法执行同步");
        }

        // 清空该机型原有结构部件，以第三方结构树为准重建
        partMapper.delete(new LambdaQueryWrapper<AircraftModelPartEntity>()
                .eq(AircraftModelPartEntity::getModelId, model.getId()));

        Map<String, String> thirdPartyIdMap = new HashMap<>();
        insertSyncNode(thirdPartyEntities.get(0), null, model.getId(), request.createdBy(), thirdPartyIdMap);

        return listPartTree(model.getId());
    }

    /**
     * 递归插入同步节点：thirdPartyParentId 为第三方父节点 ID（根为 null），
     * thirdPartyIdMap 记录第三方 ID -> 本系统生成的 ID，用于重映射父子关系。
     */
    private void insertSyncNode(PartTreeNode node, String thirdPartyParentId, String modelId,
                                String createdBy, Map<String, String> thirdPartyIdMap) {
        if (node == null) {
            return;
        }
        AircraftModelPartEntity part = new AircraftModelPartEntity();
        part.setCode(node.getCode());
        part.setName(node.getName());
        part.setModelId(modelId);
        part.setParentId(thirdPartyParentId == null ? null : thirdPartyIdMap.get(thirdPartyParentId));
        part.setPartType(node.getPartType());
        part.setValidity(node.getValidity());
        part.setCreatedBy(createdBy);
        partMapper.insert(part);
        if (node.getId() != null && !node.getId().isBlank()) {
            thirdPartyIdMap.put(node.getId(), part.getId());
        }
        if (node.getChildren() != null) {
            for (PartTreeNode child : node.getChildren()) {
                insertSyncNode(child, node.getId(), modelId, createdBy, thirdPartyIdMap);
            }
        }
    }

    private List<PartTreeNode> buildTree(List<AircraftModelPartEntity> parts) {
        Map<String, PartTreeNode> nodeMap = new LinkedHashMap<>();
        for (AircraftModelPartEntity part : parts) {
            nodeMap.put(part.getId(), toNode(part));
        }

        List<PartTreeNode> roots = new ArrayList<>();
        for (PartTreeNode node : nodeMap.values()) {
            String parentId = node.getParentId();
            if (parentId == null || parentId.isBlank()) {
                roots.add(node);
                continue;
            }
            PartTreeNode parent = nodeMap.get(parentId);
            if (parent == null) {
                roots.add(node);
                continue;
            }
            parent.getChildren().add(node);
        }
        return roots;
    }

    private PartTreeNode toNode(AircraftModelPartEntity part) {
        PartTreeNode node = new PartTreeNode();
        node.setId(part.getId());
        node.setCode(part.getCode());
        node.setName(part.getName());
        node.setModelId(part.getModelId());
        node.setParentId(part.getParentId());
        node.setPartType(part.getPartType());
        node.setValidity(part.getValidity());
        return node;
    }

    /**
     * 校验所属机型存在，不存在抛出 IllegalArgumentException。
     */
    private void requireModelExists(String modelId) {
        if (modelId == null || modelId.isBlank() || aircraftMapper.selectById(modelId) == null) {
            throw new IllegalArgumentException("所属机型不存在");
        }
    }

    /**
     * 校验结构部件存在，不存在抛出 IllegalArgumentException。
     */
    private void requirePartExists(String id) {
        if (partMapper.selectById(id) == null) {
            throw new IllegalArgumentException("结构部件不存在");
        }
    }
}
