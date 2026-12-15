package com.aed.aircraft.service;

import com.aed.aircraft.client.AirStatusSyncClient;
import com.aed.aircraft.client.AoRecordClient;
import com.aed.aircraft.client.AoRecordClient.AoRecord;
import com.aed.aircraft.dto.AddLineRequest;
import com.aed.aircraft.dto.AirStatusSyncRecord;
import com.aed.aircraft.dto.DiagramGraphData;
import com.aed.aircraft.dto.DiagramLineItem;
import com.aed.aircraft.dto.DiagramNodeItem;
import com.aed.aircraft.dto.DiagramSortieSummary;
import com.aed.aircraft.dto.FunTestItemPickerItem;
import com.aed.aircraft.dto.SaveNodeLayoutRequest;
import com.aed.aircraft.dto.StartupConditionCalculateRequest;
import com.aed.aircraft.entity.AirStatusSyncEntity;
import com.aed.aircraft.entity.AirStatusTemplateEntity;
import com.aed.aircraft.entity.AircraftFunTestItemEntity;
import com.aed.aircraft.entity.AircraftModelEntity;
import com.aed.aircraft.entity.AircraftTestItemEntity;
import com.aed.aircraft.entity.DiagramGroupEntity;
import com.aed.aircraft.entity.DiagramLineEntity;
import com.aed.aircraft.entity.DiagramNodeEntity;
import com.aed.aircraft.entity.FunItemAirStatusEntity;
import com.aed.aircraft.mapper.AirStatusSyncMapper;
import com.aed.aircraft.mapper.AirStatusTemplateMapper;
import com.aed.aircraft.mapper.AircraftFunTestItemMapper;
import com.aed.aircraft.mapper.AircraftMapper;
import com.aed.aircraft.mapper.AircraftTestItemMapper;
import com.aed.aircraft.mapper.DiagramGroupMapper;
import com.aed.aircraft.mapper.DiagramLineMapper;
import com.aed.aircraft.mapper.DiagramNodeMapper;
import com.aed.aircraft.mapper.FunItemAirStatusMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;

/**
 * 时序图领域服务：全局图列表、查图、功能项选择、加前置关系、删线、飞机状态总表/同步、开工条件计算。
 * 业务错误统一抛出 {@link IllegalArgumentException}，消息即返回给前端的失败原因。
 */
@Service
public class DiagramDomainService {

    /** 新系统功能项发布状态为 released（对应旧系统 RELEASESTATE='1' 的语义） */
    private static final String RELEASED_STATE = "released";

    /** 有效飞机状态需求标记 */
    private static final String AIR_STATUS_EFFECTIVE = "F";

    private final DiagramGroupMapper diagramGroupMapper;
    private final DiagramNodeMapper diagramNodeMapper;
    private final DiagramLineMapper diagramLineMapper;
    private final AirStatusTemplateMapper airStatusTemplateMapper;
    private final FunItemAirStatusMapper funItemAirStatusMapper;
    private final AirStatusSyncMapper airStatusSyncMapper;
    private final AircraftFunTestItemMapper funTestItemMapper;
    private final AircraftTestItemMapper testItemMapper;
    private final AircraftMapper aircraftMapper;
    private final AircraftFunTestItemDomainService funTestItemDomainService;
    private final AirStatusSyncClient airStatusSyncClient;
    private final AoRecordClient aoRecordClient;

    public DiagramDomainService(DiagramGroupMapper diagramGroupMapper,
                                DiagramNodeMapper diagramNodeMapper,
                                DiagramLineMapper diagramLineMapper,
                                AirStatusTemplateMapper airStatusTemplateMapper,
                                FunItemAirStatusMapper funItemAirStatusMapper,
                                AirStatusSyncMapper airStatusSyncMapper,
                                AircraftFunTestItemMapper funTestItemMapper,
                                AircraftTestItemMapper testItemMapper,
                                AircraftMapper aircraftMapper,
                                AircraftFunTestItemDomainService funTestItemDomainService,
                                AirStatusSyncClient airStatusSyncClient,
                                AoRecordClient aoRecordClient) {
        this.diagramGroupMapper = diagramGroupMapper;
        this.diagramNodeMapper = diagramNodeMapper;
        this.diagramLineMapper = diagramLineMapper;
        this.airStatusTemplateMapper = airStatusTemplateMapper;
        this.funItemAirStatusMapper = funItemAirStatusMapper;
        this.airStatusSyncMapper = airStatusSyncMapper;
        this.funTestItemMapper = funTestItemMapper;
        this.testItemMapper = testItemMapper;
        this.aircraftMapper = aircraftMapper;
        this.funTestItemDomainService = funTestItemDomainService;
        this.airStatusSyncClient = airStatusSyncClient;
        this.aoRecordClient = aoRecordClient;
    }

    /**
     * 全局时序图列表：按图组的 sortie 分组统计组数、节点数与连线数（无图数据的架次不出现）。
     * 返回按架次升序。
     */
    public List<DiagramSortieSummary> listSortieSummaries(String modelId) {
        if (isBlank(modelId)) {
            throw new IllegalArgumentException("机型ID不能为空");
        }
        List<DiagramGroupEntity> groups = diagramGroupMapper.selectList(
                new LambdaQueryWrapper<DiagramGroupEntity>()
                        .eq(DiagramGroupEntity::getModelId, modelId)
                        .orderByAsc(DiagramGroupEntity::getSortie)
                        .orderByAsc(DiagramGroupEntity::getId));
        if (groups.isEmpty()) {
            return new ArrayList<>();
        }

        Map<String, Integer> sortieByGroup = new HashMap<>();
        Map<Integer, DiagramSortieSummary> summaryBySortie = new TreeMap<>();
        for (DiagramGroupEntity group : groups) {
            Integer sortie = group.getSortie();
            DiagramSortieSummary summary = summaryBySortie.get(sortie);
            if (summary == null) {
                summary = new DiagramSortieSummary();
                summary.setSortie(sortie);
                summary.setGroupCount(0);
                summary.setNodeCount(0);
                summary.setLineCount(0);
                summaryBySortie.put(sortie, summary);
            }
            summary.setGroupCount(summary.getGroupCount() + 1);
            sortieByGroup.put(group.getId(), sortie);
        }

        List<String> groupIds = new ArrayList<>(sortieByGroup.keySet());
        List<DiagramNodeEntity> nodes = diagramNodeMapper.selectList(
                new LambdaQueryWrapper<DiagramNodeEntity>()
                        .in(DiagramNodeEntity::getDiagramGroupId, groupIds));
        for (DiagramNodeEntity node : nodes) {
            DiagramSortieSummary summary = summaryBySortie.get(sortieByGroup.get(node.getDiagramGroupId()));
            if (summary != null) {
                summary.setNodeCount(summary.getNodeCount() + 1);
            }
        }

        List<DiagramLineEntity> lines = diagramLineMapper.selectList(
                new LambdaQueryWrapper<DiagramLineEntity>()
                        .in(DiagramLineEntity::getDiagramGroupId, groupIds));
        for (DiagramLineEntity line : lines) {
            DiagramSortieSummary summary = summaryBySortie.get(sortieByGroup.get(line.getDiagramGroupId()));
            if (summary != null) {
                summary.setLineCount(summary.getLineCount() + 1);
            }
        }
        return new ArrayList<>(summaryBySortie.values());
    }

    /**
     * 查图：返回该（机型,架次）下全部图组的节点与连线并集。
     * withStartupStatus=true 时返回已落库的 startup_satisfied（null=未计算），不重新计算。
     */
    public DiagramGraphData getGraph(String modelId, String sortieValue, boolean withStartupStatus) {
        if (isBlank(modelId)) {
            throw new IllegalArgumentException("机型ID不能为空");
        }
        int sortie = parseSortie(sortieValue, "架次必须是数字");

        DiagramGraphData data = new DiagramGraphData();
        List<DiagramGroupEntity> groups = listGroups(modelId, sortie);
        if (groups.isEmpty()) {
            return data;
        }
        List<String> groupIds = groups.stream().map(DiagramGroupEntity::getId).toList();

        List<DiagramNodeEntity> nodes = diagramNodeMapper.selectList(
                new LambdaQueryWrapper<DiagramNodeEntity>()
                        .in(DiagramNodeEntity::getDiagramGroupId, groupIds)
                        .orderByAsc(DiagramNodeEntity::getCreatedAt)
                        .orderByAsc(DiagramNodeEntity::getId));
        Map<String, AircraftFunTestItemEntity> funItemMap = loadFunItems(nodes);
        for (DiagramNodeEntity node : nodes) {
            DiagramNodeItem item = new DiagramNodeItem();
            item.setNodeId(node.getId());
            item.setFunTestItemId(node.getFunTestItemId());
            item.setGroupId(node.getDiagramGroupId());
            item.setX(node.getX());
            item.setY(node.getY());
            AircraftFunTestItemEntity funItem = funItemMap.get(node.getFunTestItemId());
            if (funItem != null) {
                item.setName(funItem.getName());
                item.setCode(funItem.getCode());
                item.setVersion(funItem.getVersion());
            }
            if (withStartupStatus) {
                Integer satisfied = node.getStartupSatisfied();
                item.setSatisfied(satisfied == null ? null : satisfied == 1);
            }
            data.getNodes().add(item);
        }

        List<DiagramLineEntity> lines = diagramLineMapper.selectList(
                new LambdaQueryWrapper<DiagramLineEntity>()
                        .in(DiagramLineEntity::getDiagramGroupId, groupIds)
                        .orderByAsc(DiagramLineEntity::getCreatedAt)
                        .orderByAsc(DiagramLineEntity::getId));
        for (DiagramLineEntity line : lines) {
            DiagramLineItem item = new DiagramLineItem();
            item.setLineId(line.getId());
            item.setFromNodeId(line.getFromNodeId());
            item.setToNodeId(line.getToNodeId());
            item.setFromFunTestItemId(line.getFromFunTestItemId());
            item.setToFunTestItemId(line.getToFunTestItemId());
            item.setGroupId(line.getDiagramGroupId());
            data.getLines().add(item);
        }
        return data;
    }

    /**
     * 功能项选择列表：已发布 + validity 非空 + 架次范围匹配，按 all_sort 升序；name 关键词按名称/编号模糊过滤。
     * validity 为纯数字时按相等匹配，含 '-' 时按区间匹配（修复旧代码多位数单值 split 崩溃问题）。
     */
    public List<FunTestItemPickerItem> listFunTestItems(String modelId, String sortieValue, String name) {
        if (isBlank(modelId)) {
            throw new IllegalArgumentException("机型ID不能为空");
        }
        int sortie = parseSortie(sortieValue, "输入的架次不是数字！");

        // 名称/编号模糊过滤在本域内存完成（共享查询仅按名称过滤，避免改变其他域语义）
        String keyword = name == null ? null : name.trim();
        List<AircraftFunTestItemEntity> funItems = funTestItemDomainService.listFunTestItems(
                null, modelId, null, RELEASED_STATE);
        List<AircraftFunTestItemEntity> matched = new ArrayList<>();
        for (AircraftFunTestItemEntity funItem : funItems) {
            if (keyword != null && !keyword.isEmpty()
                    && !contains(funItem.getName(), keyword) && !contains(funItem.getCode(), keyword)) {
                continue;
            }
            String validity = funItem.getValidity();
            if (validity == null || validity.isBlank()) {
                continue;
            }
            if (matchesSortie(validity, sortie)) {
                matched.add(funItem);
            }
        }
        matched.sort((a, b) -> Integer.compare(
                a.getAllSort() == null ? 0 : a.getAllSort(),
                b.getAllSort() == null ? 0 : b.getAllSort()));

        Map<String, String> testItemNames = loadTestItemNames(matched);
        List<FunTestItemPickerItem> result = new ArrayList<>();
        for (AircraftFunTestItemEntity funItem : matched) {
            FunTestItemPickerItem item = new FunTestItemPickerItem();
            item.setFunTestItemId(funItem.getId());
            item.setName(funItem.getName());
            item.setCode(funItem.getCode());
            item.setVersion(funItem.getVersion());
            item.setSortieRange(funItem.getValidity());
            item.setItemName(testItemNames.get(funItem.getTestItemId()));
            result.add(item);
        }
        return result;
    }

    /**
     * 加前置关系（旧 beforeFunTest）。
     * 校验顺序：四参数非空 → 架次数字 → 自连 → 功能项存在/机型匹配 → 重复边。
     * 业务分支：A 新建组+两节点+线；B 同组仅插线；C 前置组并入当前组；D 一方入组后插线。
     * 成功后重置该（机型,架次）全部节点的 startup_satisfied，并返回图快照。
     */
    @Transactional
    public DiagramGraphData addLine(AddLineRequest request) {
        String modelId = request == null ? null : request.modelId();
        String sortieValue = request == null ? null : request.sortie();
        String funItemId = request == null ? null : request.funItemId();
        String beforeFunItemId = request == null ? null : request.beforeFunItemId();
        if (isBlank(modelId) || isBlank(sortieValue) || isBlank(funItemId) || isBlank(beforeFunItemId)) {
            throw new IllegalArgumentException("机型/架次/功能项/前置功能项不能为空");
        }
        int sortie = parseSortie(sortieValue, "架次必须是数字");
        if (funItemId.equals(beforeFunItemId)) {
            throw new IllegalArgumentException("前置功能项不能是当前功能项！");
        }
        AircraftFunTestItemEntity currentFunItem = funTestItemMapper.selectById(funItemId);
        AircraftFunTestItemEntity beforeFunItem = funTestItemMapper.selectById(beforeFunItemId);
        if (currentFunItem == null || beforeFunItem == null) {
            throw new IllegalArgumentException("功能项不存在！");
        }
        if (!modelId.equals(currentFunItem.getModelId()) || !modelId.equals(beforeFunItem.getModelId())) {
            throw new IllegalArgumentException("功能项与机型不匹配！");
        }

        List<String> groupIds = listGroupIds(modelId, sortie);
        if (lineExists(groupIds, funItemId, beforeFunItemId)) {
            throw new IllegalArgumentException("该前置关系已存在！");
        }
        DiagramNodeEntity currentNode = findNode(groupIds, funItemId);
        DiagramNodeEntity beforeNode = findNode(groupIds, beforeFunItemId);

        try {
            String groupId;
            if (currentNode == null && beforeNode == null) {
                // 分支 A：两节点均不在任何组 → 新建组 + 两个节点 + 一条线
                DiagramGroupEntity group = new DiagramGroupEntity();
                group.setModelId(modelId);
                group.setSortie(sortie);
                diagramGroupMapper.insert(group);
                groupId = group.getId();
                currentNode = insertNode(groupId, funItemId);
                beforeNode = insertNode(groupId, beforeFunItemId);
            } else if (currentNode != null && beforeNode != null) {
                if (Objects.equals(currentNode.getDiagramGroupId(), beforeNode.getDiagramGroupId())) {
                    // 分支 B：同组 → 仅插线
                    groupId = currentNode.getDiagramGroupId();
                } else {
                    // 分支 C：分属不同组 → 前置组并入当前组（节点/边改指当前组，删除前置组）
                    String currentGroupId = currentNode.getDiagramGroupId();
                    String beforeGroupId = beforeNode.getDiagramGroupId();
                    diagramNodeMapper.update(null, new LambdaUpdateWrapper<DiagramNodeEntity>()
                            .eq(DiagramNodeEntity::getDiagramGroupId, beforeGroupId)
                            .set(DiagramNodeEntity::getDiagramGroupId, currentGroupId));
                    diagramLineMapper.update(null, new LambdaUpdateWrapper<DiagramLineEntity>()
                            .eq(DiagramLineEntity::getDiagramGroupId, beforeGroupId)
                            .set(DiagramLineEntity::getDiagramGroupId, currentGroupId));
                    diagramGroupMapper.deleteById(beforeGroupId);
                    groupId = currentGroupId;
                }
            } else {
                // 分支 D：仅一方在组 → 为另一方建节点入该组
                groupId = currentNode != null ? currentNode.getDiagramGroupId() : beforeNode.getDiagramGroupId();
                if (currentNode == null) {
                    currentNode = insertNode(groupId, funItemId);
                }
                if (beforeNode == null) {
                    beforeNode = insertNode(groupId, beforeFunItemId);
                }
            }
            insertLine(groupId, currentNode.getId(), beforeNode.getId(), funItemId, beforeFunItemId);
            resetStartupSatisfied(modelId, sortie);
            return getGraph(modelId, String.valueOf(sortie), false);
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("操作失败！", ex);
        }
    }

    /**
     * 保存节点布局：更新该（机型,架次）下指定功能项节点的画布左上角坐标（像素）。
     * 校验顺序：机型非空 → 架次数字 → 节点至少 1 条 → 功能项ID/坐标非空且功能项ID不重复 → 节点已存在于该（机型,架次）。
     * 仅更新 x/y：不修改连线、不重置 startup_satisfied。
     */
    @Transactional
    public void saveNodeLayout(SaveNodeLayoutRequest request) {
        String modelId = request == null ? null : request.modelId();
        String sortieValue = request == null ? null : request.sortie();
        List<SaveNodeLayoutRequest.NodePosition> positions = request == null ? null : request.nodes();
        if (isBlank(modelId)) {
            throw new IllegalArgumentException("机型ID不能为空");
        }
        int sortie = parseSortie(sortieValue, "架次必须是数字");
        if (positions == null || positions.isEmpty()) {
            throw new IllegalArgumentException("节点不能为空");
        }

        List<String> groupIds = listGroupIds(modelId, sortie);
        List<DiagramNodeEntity> nodes = groupIds.isEmpty() ? new ArrayList<>()
                : diagramNodeMapper.selectList(new LambdaQueryWrapper<DiagramNodeEntity>()
                .in(DiagramNodeEntity::getDiagramGroupId, groupIds));
        Map<String, DiagramNodeEntity> nodeByFunItem = new HashMap<>();
        for (DiagramNodeEntity node : nodes) {
            nodeByFunItem.put(node.getFunTestItemId(), node);
        }

        Set<String> seenFunItemIds = new HashSet<>();
        for (SaveNodeLayoutRequest.NodePosition position : positions) {
            String funItemId = position == null ? null : position.funTestItemId();
            if (isBlank(funItemId)) {
                throw new IllegalArgumentException("功能项ID不能为空");
            }
            if (position.x() == null || position.y() == null) {
                throw new IllegalArgumentException("节点坐标不能为空");
            }
            if (!seenFunItemIds.add(funItemId)) {
                throw new IllegalArgumentException("功能项ID不能重复");
            }
            DiagramNodeEntity node = nodeByFunItem.get(funItemId);
            if (node == null) {
                throw new IllegalArgumentException("功能项节点不存在！");
            }
            node.setX(position.x());
            node.setY(position.y());
            diagramNodeMapper.updateById(node);
        }
    }

    /**
     * 删线（旧 removeFunItem）：删除后按无向邻接表 DFS 判定连通性，处理四种情形：
     * a 删除孤立节点；b 删除整组；c 仍连通无额外操作；d 拆图并迁移 startSet 到新组。
     * 成功后重置该（机型,架次）全部节点的 startup_satisfied，并返回图快照。
     */
    @Transactional
    public DiagramGraphData deleteLine(String lineId) {
        DiagramLineEntity line = isBlank(lineId) ? null : diagramLineMapper.selectById(lineId);
        if (line == null) {
            throw new IllegalArgumentException("连线不存在！");
        }
        DiagramGroupEntity group = diagramGroupMapper.selectById(line.getDiagramGroupId());
        if (group == null) {
            throw new IllegalArgumentException("操作失败！");
        }
        String modelId = group.getModelId();
        Integer sortieValue = group.getSortie();
        if (isBlank(modelId) || sortieValue == null) {
            throw new IllegalArgumentException("操作失败！");
        }
        String groupId = line.getDiagramGroupId();
        String startNodeId = line.getFromNodeId();
        String endNodeId = line.getToNodeId();

        try {
            diagramLineMapper.deleteById(lineId);

            List<DiagramNodeEntity> groupNodes = diagramNodeMapper.selectList(
                    new LambdaQueryWrapper<DiagramNodeEntity>()
                            .eq(DiagramNodeEntity::getDiagramGroupId, groupId));
            List<DiagramLineEntity> groupLines = diagramLineMapper.selectList(
                    new LambdaQueryWrapper<DiagramLineEntity>()
                            .eq(DiagramLineEntity::getDiagramGroupId, groupId));

            // 构建无向邻接表
            Map<String, List<String>> graph = new HashMap<>();
            for (DiagramNodeEntity node : groupNodes) {
                graph.put(node.getId(), new ArrayList<>());
            }
            for (DiagramLineEntity groupLine : groupLines) {
                graph.computeIfAbsent(groupLine.getFromNodeId(), key -> new ArrayList<>())
                        .add(groupLine.getToNodeId());
                graph.computeIfAbsent(groupLine.getToNodeId(), key -> new ArrayList<>())
                        .add(groupLine.getFromNodeId());
            }

            Set<String> startSet = dfs(graph, startNodeId);
            List<String> remainingNodeIds = new ArrayList<>();
            for (DiagramNodeEntity node : groupNodes) {
                if (!startSet.contains(node.getId())) {
                    remainingNodeIds.add(node.getId());
                }
            }
            Set<String> endSet = remainingNodeIds.isEmpty()
                    ? Collections.emptySet() : dfs(graph, endNodeId);

            if (!remainingNodeIds.isEmpty()
                    && (startSet.size() == 1 || endSet.size() == 1)
                    && (startSet.size() > 1 || endSet.size() > 1)) {
                // 情形 a：一边仅剩 1 个节点且另一边 >1 → 删除孤立节点
                String removeNodeId = startSet.size() == 1
                        ? startSet.iterator().next() : endSet.iterator().next();
                diagramNodeMapper.deleteById(removeNodeId);
            } else if (startSet.size() == 1 && endSet.size() == 1) {
                // 情形 b：两边都仅剩 1 个节点 → 删除整组
                diagramGroupMapper.deleteById(groupId);
                diagramNodeMapper.delete(new LambdaQueryWrapper<DiagramNodeEntity>()
                        .eq(DiagramNodeEntity::getDiagramGroupId, groupId));
                diagramLineMapper.delete(new LambdaQueryWrapper<DiagramLineEntity>()
                        .eq(DiagramLineEntity::getDiagramGroupId, groupId));
            } else if (remainingNodeIds.isEmpty()) {
                // 情形 c：删线后仍连通 → 无额外操作
            } else {
                // 情形 d：图被拆分为两个子集 → startSet 的节点及其连线迁入新组
                DiagramGroupEntity newGroup = new DiagramGroupEntity();
                newGroup.setModelId(modelId);
                newGroup.setSortie(sortieValue);
                diagramGroupMapper.insert(newGroup);
                String newGroupId = newGroup.getId();
                for (DiagramNodeEntity node : groupNodes) {
                    if (startSet.contains(node.getId())) {
                        node.setDiagramGroupId(newGroupId);
                        diagramNodeMapper.updateById(node);
                    }
                }
                for (DiagramLineEntity groupLine : groupLines) {
                    if (startSet.contains(groupLine.getFromNodeId())
                            || startSet.contains(groupLine.getToNodeId())) {
                        groupLine.setDiagramGroupId(newGroupId);
                        diagramLineMapper.updateById(groupLine);
                    }
                }
            }

            resetStartupSatisfied(modelId, sortieValue);
            return getGraph(modelId, String.valueOf(sortieValue), false);
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalArgumentException("操作失败！", ex);
        }
    }

    /**
     * 飞机状态总表：查询指定机型编码与架次的同步记录。
     */
    public List<AirStatusSyncRecord> getAirStatus(String modelCode, String sortie) {
        if (isBlank(modelCode)) {
            throw new IllegalArgumentException("机型编号不能为空");
        }
        String sortieText = String.valueOf(parseSortie(sortie, "架次必须是数字"));
        List<AirStatusSyncEntity> entities = airStatusSyncMapper.selectList(
                new LambdaQueryWrapper<AirStatusSyncEntity>()
                        .eq(AirStatusSyncEntity::getJxbm, modelCode)
                        .eq(AirStatusSyncEntity::getJxjc, sortieText)
                        .orderByAsc(AirStatusSyncEntity::getId));
        List<AirStatusSyncRecord> records = new ArrayList<>();
        for (AirStatusSyncEntity entity : entities) {
            AirStatusSyncRecord record = new AirStatusSyncRecord();
            record.setId(entity.getId());
            record.setJxbm(entity.getJxbm());
            record.setMc(entity.getMc());
            record.setXh(entity.getXh());
            record.setTh(entity.getTh());
            record.setLlsl(entity.getLlsl());
            record.setAjsl(entity.getAjsl());
            record.setJxjc(entity.getJxjc());
            records.add(record);
        }
        return records;
    }

    /**
     * 第三方同步飞机状态（Mock）：按（jxbm,jxjc）全量 delete+insert。
     *
     * @return 成功提示消息
     */
    @Transactional
    public String syncAirStatus(String modelCode, String sortie) {
        if (isBlank(modelCode)) {
            throw new IllegalArgumentException("机型编号不能为空");
        }
        String sortieText = String.valueOf(parseSortie(sortie, "架次必须是数字"));
        List<AirStatusSyncEntity> records = airStatusSyncClient.fetchAirStatusList(modelCode, sortieText);
        airStatusSyncMapper.delete(new LambdaQueryWrapper<AirStatusSyncEntity>()
                .eq(AirStatusSyncEntity::getJxbm, modelCode)
                .eq(AirStatusSyncEntity::getJxjc, sortieText));
        if (records != null) {
            for (AirStatusSyncEntity record : records) {
                if (record == null) {
                    continue;
                }
                record.setId(null);
                airStatusSyncMapper.insert(record);
            }
        }
        return "操作成功！飞机状态数据同步成功！";
    }

    /**
     * 开工条件计算（旧 countDirgram）：计算结果落库到 node.startup_satisfied，再返回带 satisfied 的图快照。
     * 判定规则：只取 status='F' 的有效需求；每条需求按状态模板 code 匹配总装表 xh，
     * n3=ajsl-air_number，n3<=0 合格、n3>0 不合格；全部合格后再按 funCode==功能项.code 匹配 AO 记录。
     * 消耗语义（设计 3.9 定稿）：每功能项独立对照总装表初始快照、AO 仅匹配不消耗。
     */
    @Transactional
    public DiagramGraphData calculate(StartupConditionCalculateRequest request) {
        String modelId = request == null ? null : request.modelId();
        String sortieValue = request == null ? null : request.sortie();
        String isNew = request == null ? null : request.isNew();
        if (isBlank(modelId)) {
            throw new IllegalArgumentException("机型ID不能为空");
        }
        int sortie = parseSortie(sortieValue, "架次必须是数字");
        AircraftModelEntity model = aircraftMapper.selectById(modelId);
        if (model == null) {
            throw new IllegalArgumentException("机型不存在！");
        }
        String modelCode = model.getCode();
        String sortieText = String.valueOf(sortie);

        if ("1".equals(isNew)) {
            syncAirStatus(modelCode, sortieText);
        }

        List<AoRecord> aoRecords = aoRecordClient.fetchAoRecords(modelCode, sortieText);
        if (aoRecords == null || aoRecords.isEmpty()) {
            throw new IllegalArgumentException("当前架次的机型中，AO记录为0，无法进行图计算");
        }
        List<AirStatusSyncEntity> airStatusList = airStatusSyncMapper.selectList(
                new LambdaQueryWrapper<AirStatusSyncEntity>()
                        .eq(AirStatusSyncEntity::getJxbm, modelCode)
                        .eq(AirStatusSyncEntity::getJxjc, sortieText));
        if (airStatusList.isEmpty()) {
            throw new IllegalArgumentException("当前架次的机型中，飞机状态总装信息为0，无法进行图计算");
        }

        // 总装表初始快照（按 xh 建索引，重复编号取首条，与旧逻辑一致）
        Map<String, AirStatusSyncEntity> airStatusByXh = new HashMap<>();
        for (AirStatusSyncEntity airStatus : airStatusList) {
            if (airStatus.getXh() != null) {
                airStatusByXh.putIfAbsent(airStatus.getXh(), airStatus);
            }
        }

        List<String> groupIds = listGroupIds(modelId, sortie);
        List<DiagramNodeEntity> nodes = groupIds.isEmpty() ? new ArrayList<>()
                : diagramNodeMapper.selectList(new LambdaQueryWrapper<DiagramNodeEntity>()
                .in(DiagramNodeEntity::getDiagramGroupId, groupIds));
        for (DiagramNodeEntity node : nodes) {
            boolean satisfied = judgeStartupCondition(node.getFunTestItemId(), airStatusByXh, aoRecords);
            node.setStartupSatisfied(satisfied ? 1 : 0);
            diagramNodeMapper.updateById(node);
        }
        return getGraph(modelId, sortieText, true);
    }

    /**
     * 单个功能项的开工条件判定。
     */
    private boolean judgeStartupCondition(String funItemId,
                                          Map<String, AirStatusSyncEntity> airStatusByXh,
                                          List<AoRecord> aoRecords) {
        AircraftFunTestItemEntity funItem = isBlank(funItemId) ? null : funTestItemMapper.selectById(funItemId);
        if (funItem == null) {
            return false;
        }
        List<FunItemAirStatusEntity> requirements = funItemAirStatusMapper.selectList(
                new LambdaQueryWrapper<FunItemAirStatusEntity>()
                        .eq(FunItemAirStatusEntity::getFunTestItemId, funItemId)
                        .eq(FunItemAirStatusEntity::getStatus, AIR_STATUS_EFFECTIVE)
                        .orderByAsc(FunItemAirStatusEntity::getId));
        if (requirements.isEmpty()) {
            return false;
        }
        for (FunItemAirStatusEntity requirement : requirements) {
            if (isBlank(requirement.getTemplateId()) || requirement.getAirNumber() == null) {
                return false;
            }
            AirStatusTemplateEntity template = airStatusTemplateMapper.selectById(requirement.getTemplateId());
            if (template == null || isBlank(template.getCode())) {
                return false;
            }
            AirStatusSyncEntity airStatus = airStatusByXh.get(template.getCode());
            if (airStatus == null) {
                return false;
            }
            int actualNumber;
            try {
                actualNumber = Integer.parseInt(airStatus.getAjsl());
            } catch (Exception ex) {
                return false;
            }
            if (actualNumber - requirement.getAirNumber() > 0) {
                return false;
            }
        }
        if (isBlank(funItem.getCode())) {
            return false;
        }
        for (AoRecord aoRecord : aoRecords) {
            if (funItem.getCode().equals(aoRecord.funCode())) {
                return true;
            }
        }
        return false;
    }

    /**
     * 查询指定（机型,架次）的全部图组。
     */
    private List<DiagramGroupEntity> listGroups(String modelId, int sortie) {
        return diagramGroupMapper.selectList(new LambdaQueryWrapper<DiagramGroupEntity>()
                .eq(DiagramGroupEntity::getModelId, modelId)
                .eq(DiagramGroupEntity::getSortie, sortie)
                .orderByAsc(DiagramGroupEntity::getCreatedAt)
                .orderByAsc(DiagramGroupEntity::getId));
    }

    /**
     * 查询指定（机型,架次）的全部图组 ID。
     */
    private List<String> listGroupIds(String modelId, int sortie) {
        return listGroups(modelId, sortie).stream().map(DiagramGroupEntity::getId).toList();
    }

    /**
     * 在给定组集合中按功能项查找节点（同一功能项在同一机型架次下唯一）。
     */
    private DiagramNodeEntity findNode(List<String> groupIds, String funItemId) {
        if (groupIds.isEmpty()) {
            return null;
        }
        List<DiagramNodeEntity> nodes = diagramNodeMapper.selectList(
                new LambdaQueryWrapper<DiagramNodeEntity>()
                        .in(DiagramNodeEntity::getDiagramGroupId, groupIds)
                        .eq(DiagramNodeEntity::getFunTestItemId, funItemId)
                        .orderByAsc(DiagramNodeEntity::getCreatedAt)
                        .orderByAsc(DiagramNodeEntity::getId));
        return nodes.isEmpty() ? null : nodes.get(0);
    }

    /**
     * 判断该（机型,架次）下是否已存在同向连线（from=当前功能项, to=前置功能项）。
     */
    private boolean lineExists(List<String> groupIds, String fromFunItemId, String toFunItemId) {
        if (groupIds.isEmpty()) {
            return false;
        }
        Long count = diagramLineMapper.selectCount(new LambdaQueryWrapper<DiagramLineEntity>()
                .in(DiagramLineEntity::getDiagramGroupId, groupIds)
                .eq(DiagramLineEntity::getFromFunTestItemId, fromFunItemId)
                .eq(DiagramLineEntity::getToFunTestItemId, toFunItemId));
        return count != null && count > 0;
    }

    /**
     * 新建时序图节点。
     */
    private DiagramNodeEntity insertNode(String groupId, String funItemId) {
        DiagramNodeEntity node = new DiagramNodeEntity();
        node.setDiagramGroupId(groupId);
        node.setFunTestItemId(funItemId);
        diagramNodeMapper.insert(node);
        return node;
    }

    /**
     * 新建时序图连线（from=当前功能项节点, to=前置功能项节点）。
     */
    private void insertLine(String groupId, String fromNodeId, String toNodeId,
                            String fromFunItemId, String toFunItemId) {
        DiagramLineEntity line = new DiagramLineEntity();
        line.setDiagramGroupId(groupId);
        line.setFromNodeId(fromNodeId);
        line.setToNodeId(toNodeId);
        line.setFromFunTestItemId(fromFunItemId);
        line.setToFunTestItemId(toFunItemId);
        diagramLineMapper.insert(line);
    }

    /**
     * 图变更后重置该（机型,架次）全部节点的开工条件计算结果为 NULL（需重新计算）。
     */
    private void resetStartupSatisfied(String modelId, int sortie) {
        List<String> groupIds = listGroupIds(modelId, sortie);
        if (groupIds.isEmpty()) {
            return;
        }
        diagramNodeMapper.update(null, new LambdaUpdateWrapper<DiagramNodeEntity>()
                .in(DiagramNodeEntity::getDiagramGroupId, groupIds)
                .set(DiagramNodeEntity::getStartupSatisfied, null));
    }

    /**
     * 无向图深度优先遍历，返回从 start 可达的节点集合。
     */
    private Set<String> dfs(Map<String, List<String>> graph, String start) {
        Set<String> visited = new HashSet<>();
        Deque<String> stack = new ArrayDeque<>();
        stack.push(start);
        while (!stack.isEmpty()) {
            String current = stack.pop();
            if (!visited.add(current)) {
                continue;
            }
            for (String next : graph.getOrDefault(current, Collections.emptyList())) {
                if (!visited.contains(next)) {
                    stack.push(next);
                }
            }
        }
        return visited;
    }

    /**
     * 批量加载节点关联的功能项，返回 id → 功能项映射（功能项可能已被删除，缺失时忽略）。
     */
    private Map<String, AircraftFunTestItemEntity> loadFunItems(List<DiagramNodeEntity> nodes) {
        List<String> funItemIds = nodes.stream()
                .map(DiagramNodeEntity::getFunTestItemId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<String, AircraftFunTestItemEntity> map = new HashMap<>();
        if (funItemIds.isEmpty()) {
            return map;
        }
        for (AircraftFunTestItemEntity funItem : funTestItemMapper.selectBatchIds(funItemIds)) {
            map.put(funItem.getId(), funItem);
        }
        return map;
    }

    /**
     * 批量加载功能项所属试验项名称，返回 testItemId → 名称映射。
     */
    private Map<String, String> loadTestItemNames(List<AircraftFunTestItemEntity> funItems) {
        List<String> testItemIds = funItems.stream()
                .map(AircraftFunTestItemEntity::getTestItemId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<String, String> map = new HashMap<>();
        if (testItemIds.isEmpty()) {
            return map;
        }
        for (AircraftTestItemEntity testItem : testItemMapper.selectBatchIds(testItemIds)) {
            map.put(testItem.getId(), testItem.getName());
        }
        return map;
    }

    /**
     * 校验并解析架次；非数字统一抛出指定中文消息。
     */
    private int parseSortie(String sortie, String message) {
        if (sortie == null || !sortie.matches("\\d+")) {
            throw new IllegalArgumentException(message);
        }
        try {
            return Integer.parseInt(sortie);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(message);
        }
    }

    /**
     * validity 架次范围匹配：纯数字=相等；含 '-'=左闭右闭区间；其他格式或解析失败抛业务异常。
     */
    private boolean matchesSortie(String validity, int sortie) {
        String value = validity.trim();
        if (value.matches("\\d+")) {
            try {
                return Integer.parseInt(value) == sortie;
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("数据库中的架次范围不正确，拆分架次范围时出现异常！");
            }
        }
        if (value.contains("-")) {
            String[] parts = value.split("-", -1);
            if (parts.length == 2) {
                try {
                    int left = Integer.parseInt(parts[0].trim());
                    int right = Integer.parseInt(parts[1].trim());
                    return left <= sortie && sortie <= right;
                } catch (NumberFormatException ex) {
                    throw new IllegalArgumentException("数据库中的架次范围不正确，拆分架次范围时出现异常！");
                }
            }
        }
        throw new IllegalArgumentException("数据库中的架次范围不正确，拆分架次范围时出现异常！");
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    /** null 安全的包含判断（模糊过滤用）。 */
    private boolean contains(String value, String keyword) {
        return value != null && value.contains(keyword);
    }
}
