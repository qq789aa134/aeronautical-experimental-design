package com.aed.aircraft.service;

import com.aed.aircraft.dto.AircraftTestPlanningTreeNode;
import com.aed.aircraft.entity.AircraftFunTestItemEntity;
import com.aed.aircraft.entity.AircraftModelEntity;
import com.aed.aircraft.entity.AircraftModelPartEntity;
import com.aed.aircraft.entity.AircraftTestItemEntity;
import com.aed.aircraft.mapper.AircraftFunTestItemMapper;
import com.aed.aircraft.mapper.AircraftMapper;
import com.aed.aircraft.mapper.AircraftModelPartMapper;
import com.aed.aircraft.mapper.AircraftTestItemMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class AircraftTestPlanningTreeDomainService {

    private final AircraftMapper aircraftMapper;
    private final AircraftModelPartMapper partMapper;
    private final AircraftTestItemMapper testItemMapper;
    private final AircraftFunTestItemMapper funTestItemMapper;

    public AircraftTestPlanningTreeDomainService(AircraftMapper aircraftMapper, AircraftModelPartMapper partMapper,
                                                 AircraftTestItemMapper testItemMapper, AircraftFunTestItemMapper funTestItemMapper) {
        this.aircraftMapper = aircraftMapper;
        this.partMapper = partMapper;
        this.testItemMapper = testItemMapper;
        this.funTestItemMapper = funTestItemMapper;
    }

    /**
     * 查询某机型下的试验视图规划树：机型（根节点）→ 结构部件 → 试验项 → 功能项。
     * 组装规则：
     * 1. 根节点取机型（aircraft_models），机型 ID 为空或机型不存在时抛出 IllegalArgumentException；
     * 2. 结构部件按 model_id 过滤、code 升序，并按 parent_id 自关联组装多叉树；
     * 3. 试验项按 part_id 挂到结构部件节点，sindex 升序（空值在前）、created_at 升序；
     * 4. 功能项按 test_item_id 挂到试验项节点，排序同上；
     * 5. 单机型数据量小，一次性返回整树。
     *
     * @param modelId 机型 ID
     * @return 单机型根节点数组
     */
    public List<AircraftTestPlanningTreeNode> listTree(String modelId) {
        if (modelId == null || modelId.isBlank()) {
            throw new IllegalArgumentException("机型 ID 不能为空");
        }
        AircraftModelEntity model = aircraftMapper.selectById(modelId);
        if (model == null) {
            throw new IllegalArgumentException("机型不存在");
        }

        AircraftTestPlanningTreeNode modelNode = new AircraftTestPlanningTreeNode();
        modelNode.setId(model.getId());
        modelNode.setNodeType("model");
        modelNode.setCode(model.getCode());
        modelNode.setName(model.getName());

        // 结构部件：按 code 升序查询，按 parent_id 自关联组装
        List<AircraftModelPartEntity> parts = partMapper.selectList(new LambdaQueryWrapper<AircraftModelPartEntity>()
                .eq(AircraftModelPartEntity::getModelId, modelId)
                .orderByAsc(AircraftModelPartEntity::getCode));
        if (parts.isEmpty()) {
            return List.of(modelNode);
        }

        Map<String, AircraftTestPlanningTreeNode> partNodeMap = new LinkedHashMap<>();
        for (AircraftModelPartEntity part : parts) {
            AircraftTestPlanningTreeNode node = new AircraftTestPlanningTreeNode();
            node.setId(part.getId());
            node.setNodeType("part");
            node.setCode(part.getCode());
            node.setName(part.getName());
            node.setParentId(part.getParentId());
            partNodeMap.put(part.getId(), node);
        }
        for (AircraftTestPlanningTreeNode node : partNodeMap.values()) {
            AircraftTestPlanningTreeNode parent = node.getParentId() == null ? null : partNodeMap.get(node.getParentId());
            if (parent == null) {
                modelNode.getChildren().add(node);
            } else {
                parent.getChildren().add(node);
            }
        }

        // 试验项：挂到所属结构部件节点，按 sindex 升序（空值在前）、created_at 升序
        List<AircraftTestItemEntity> testItems = testItemMapper.selectList(new LambdaQueryWrapper<AircraftTestItemEntity>()
                .in(AircraftTestItemEntity::getPartId, partNodeMap.keySet())
                .orderByAsc(AircraftTestItemEntity::getSindex)
                .orderByAsc(AircraftTestItemEntity::getCreatedAt));
        Map<String, AircraftTestPlanningTreeNode> testItemNodeMap = new LinkedHashMap<>();
        for (AircraftTestItemEntity item : testItems) {
            AircraftTestPlanningTreeNode parent = partNodeMap.get(item.getPartId());
            if (parent == null) {
                continue;
            }
            AircraftTestPlanningTreeNode node = new AircraftTestPlanningTreeNode();
            node.setId(item.getId());
            node.setNodeType("testItem");
            node.setCode(item.getCode());
            node.setName(item.getName());
            node.setParentId(item.getPartId());
            node.setReleaseState(item.getReleaseState());
            node.setSindex(item.getSindex());
            parent.getChildren().add(node);
            testItemNodeMap.put(item.getId(), node);
        }

        // 功能项：挂到所属试验项节点，排序同上
        if (!testItemNodeMap.isEmpty()) {
            List<AircraftFunTestItemEntity> funItems = funTestItemMapper.selectList(new LambdaQueryWrapper<AircraftFunTestItemEntity>()
                    .in(AircraftFunTestItemEntity::getTestItemId, testItemNodeMap.keySet())
                    .orderByAsc(AircraftFunTestItemEntity::getSindex)
                    .orderByAsc(AircraftFunTestItemEntity::getCreatedAt));
            for (AircraftFunTestItemEntity item : funItems) {
                AircraftTestPlanningTreeNode parent = testItemNodeMap.get(item.getTestItemId());
                if (parent == null) {
                    continue;
                }
                AircraftTestPlanningTreeNode node = new AircraftTestPlanningTreeNode();
                node.setId(item.getId());
                node.setNodeType("funTestItem");
                node.setCode(item.getCode());
                node.setName(item.getName());
                node.setParentId(item.getTestItemId());
                node.setReleaseState(item.getReleaseState());
                node.setSindex(item.getSindex());
                parent.getChildren().add(node);
            }
        }

        return List.of(modelNode);
    }
}
