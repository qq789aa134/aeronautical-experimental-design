package com.aed.aircraft.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * 时序图快照：该（机型,架次）下全部图组的节点与连线并集。
 * 加前置关系、删线、开工条件计算的返回体均复用该结构。
 */
public class DiagramGraphData {

    private List<DiagramNodeItem> nodes = new ArrayList<>();
    private List<DiagramLineItem> lines = new ArrayList<>();

    public List<DiagramNodeItem> getNodes() { return nodes; }
    public void setNodes(List<DiagramNodeItem> nodes) { this.nodes = nodes; }
    public List<DiagramLineItem> getLines() { return lines; }
    public void setLines(List<DiagramLineItem> lines) { this.lines = lines; }
}
