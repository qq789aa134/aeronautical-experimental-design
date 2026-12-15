package com.aed.aircraft.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * 试验视图规划树节点，四层结构：机型（model）→ 结构部件（part）→ 试验项（testItem）→ 功能项（funTestItem）。
 * 仅试验项/功能项节点带发布状态与排序号。
 */
public class AircraftTestPlanningTreeNode {

    private String id;
    private String nodeType;
    private String code;
    private String name;
    private String parentId;
    private String releaseState;
    private Integer sindex;
    private List<AircraftTestPlanningTreeNode> children = new ArrayList<>();

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getNodeType() { return nodeType; }
    public void setNodeType(String nodeType) { this.nodeType = nodeType; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getParentId() { return parentId; }
    public void setParentId(String parentId) { this.parentId = parentId; }
    public String getReleaseState() { return releaseState; }
    public void setReleaseState(String releaseState) { this.releaseState = releaseState; }
    public Integer getSindex() { return sindex; }
    public void setSindex(Integer sindex) { this.sindex = sindex; }
    public List<AircraftTestPlanningTreeNode> getChildren() { return children; }
    public void setChildren(List<AircraftTestPlanningTreeNode> children) { this.children = children; }
}
