package com.aed.aircraft.dto;

/**
 * 全局时序图列表行：按架次统计图组/节点/连线数量。
 */
public class DiagramSortieSummary {

    private Integer sortie;
    private Integer groupCount;
    private Integer nodeCount;
    private Integer lineCount;

    public Integer getSortie() { return sortie; }
    public void setSortie(Integer sortie) { this.sortie = sortie; }
    public Integer getGroupCount() { return groupCount; }
    public void setGroupCount(Integer groupCount) { this.groupCount = groupCount; }
    public Integer getNodeCount() { return nodeCount; }
    public void setNodeCount(Integer nodeCount) { this.nodeCount = nodeCount; }
    public Integer getLineCount() { return lineCount; }
    public void setLineCount(Integer lineCount) { this.lineCount = lineCount; }
}
