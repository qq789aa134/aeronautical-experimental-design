package com.aed.aircraft.client;

import com.aed.aircraft.dto.PartTreeNode;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 第三方机型结构同步客户端。
 * 预留：真实实现需调用第三方接口，按机型编号获取机型结构树，当前为内部生成测试数据的模拟实现。
 * 模拟规则：默认返回一个结构实体；机型编号以 MULTI 结尾（不区分大小写）时返回两个实体，
 * 用于验证「多个实体不执行同步」的逻辑。
 */
@Component
public class ModelStructureSyncClient {

    /** 模拟多实体场景的机型编号后缀 */
    private static final String MULTI_SUFFIX = "MULTI";

    /**
     * 按机型编号从第三方获取机型结构实体列表。
     *
     * @param modelCode 机型编号
     * @return 结构实体列表（每个实体为一棵结构树）
     */
    public List<PartTreeNode> fetchModelStructure(String modelCode) {
        // TODO 预留：调用第三方接口获取机型结构树，当前内部生成测试数据
        List<PartTreeNode> entities = new ArrayList<>();
        entities.add(buildMockStructure(modelCode, "1"));
        if (modelCode != null && modelCode.toUpperCase().endsWith(MULTI_SUFFIX)) {
            entities.add(buildMockStructure(modelCode, "2"));
        }
        return entities;
    }

    /**
     * 生成一棵模拟结构树；第三方节点 ID 以 TP 前缀标识，仅用于同步时重映射父子关系，
     * 不使用第三方 ID 作为本系统主键。
     */
    private PartTreeNode buildMockStructure(String modelCode, String entityNo) {
        String prefix = "TP-" + modelCode + "-" + entityNo + "-";
        PartTreeNode root = node(prefix + "1", null, "FUS-SYNC", "机身");
        root.getChildren().add(node(prefix + "2", root.getId(), "FUS-FRONT-SYNC", "前机身"));
        root.getChildren().add(node(prefix + "3", root.getId(), "FUS-REAR-SYNC", "后机身"));
        PartTreeNode wing = node(prefix + "4", root.getId(), "WING-SYNC", "机翼");
        wing.getChildren().add(node(prefix + "5", wing.getId(), "WING-L-SYNC", "左机翼"));
        wing.getChildren().add(node(prefix + "6", wing.getId(), "WING-R-SYNC", "右机翼"));
        root.getChildren().add(wing);
        return root;
    }

    private PartTreeNode node(String id, String parentId, String code, String name) {
        PartTreeNode node = new PartTreeNode();
        node.setId(id);
        node.setParentId(parentId);
        node.setCode(code);
        node.setName(name);
        node.setPartType("99999999999999999999999999999001");
        node.setValidity("1");
        return node;
    }
}
