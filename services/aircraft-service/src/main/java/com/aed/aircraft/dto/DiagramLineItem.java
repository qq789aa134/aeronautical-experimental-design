package com.aed.aircraft.dto;

/**
 * 时序图连线返回对象。
 * 方向语义：from=当前功能项节点，to=前置功能项节点（渲染方向为前置 → 当前）。
 */
public class DiagramLineItem {

    private String lineId;
    private String fromNodeId;
    private String toNodeId;
    private String fromFunTestItemId;
    private String toFunTestItemId;
    private String groupId;

    public String getLineId() { return lineId; }
    public void setLineId(String lineId) { this.lineId = lineId; }
    public String getFromNodeId() { return fromNodeId; }
    public void setFromNodeId(String fromNodeId) { this.fromNodeId = fromNodeId; }
    public String getToNodeId() { return toNodeId; }
    public void setToNodeId(String toNodeId) { this.toNodeId = toNodeId; }
    public String getFromFunTestItemId() { return fromFunTestItemId; }
    public void setFromFunTestItemId(String fromFunTestItemId) { this.fromFunTestItemId = fromFunTestItemId; }
    public String getToFunTestItemId() { return toFunTestItemId; }
    public void setToFunTestItemId(String toFunTestItemId) { this.toFunTestItemId = toFunTestItemId; }
    public String getGroupId() { return groupId; }
    public void setGroupId(String groupId) { this.groupId = groupId; }
}
