package com.aed.aircraft.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 时序图节点返回对象：节点 ID + 功能项名称/编号/版本 + 所属图组 + 画布坐标 + 开工条件计算结果。
 * {@code satisfied} 仅在查询参数 withStartupStatus=true 时返回；null 表示尚未计算。
 */
public class DiagramNodeItem {

    private String nodeId;
    private String funTestItemId;
    private String name;
    private String code;
    private String version;
    private String groupId;
    private Integer x;
    private Integer y;

    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Boolean satisfied;

    public String getNodeId() { return nodeId; }
    public void setNodeId(String nodeId) { this.nodeId = nodeId; }
    public String getFunTestItemId() { return funTestItemId; }
    public void setFunTestItemId(String funTestItemId) { this.funTestItemId = funTestItemId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public String getGroupId() { return groupId; }
    public void setGroupId(String groupId) { this.groupId = groupId; }
    public Integer getX() { return x; }
    public void setX(Integer x) { this.x = x; }
    public Integer getY() { return y; }
    public void setY(Integer y) { this.y = y; }
    public Boolean getSatisfied() { return satisfied; }
    public void setSatisfied(Boolean satisfied) { this.satisfied = satisfied; }
}
