package com.aed.aircraft.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * 结构部件树节点，用于前端展示父子层级。
 */
public class PartTreeNode {

    private String id;
    private String code;
    private String name;
    private String modelId;
    private String parentId;
    private String partType;
    private String validity;
    private List<PartTreeNode> children = new ArrayList<>();

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getModelId() { return modelId; }
    public void setModelId(String modelId) { this.modelId = modelId; }
    public String getParentId() { return parentId; }
    public void setParentId(String parentId) { this.parentId = parentId; }
    public String getPartType() { return partType; }
    public void setPartType(String partType) { this.partType = partType; }
    public String getValidity() { return validity; }
    public void setValidity(String validity) { this.validity = validity; }
    public List<PartTreeNode> getChildren() { return children; }
    public void setChildren(List<PartTreeNode> children) { this.children = children; }
}
