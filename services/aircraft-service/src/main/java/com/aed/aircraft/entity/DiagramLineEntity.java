package com.aed.aircraft.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 时序图连线实体，对应表 {@code aircraft_diagram_line}。
 * 方向语义：from=当前功能项节点，to=前置功能项节点；渲染方向为「前置 → 当前」。
 * 冗余保存 from/to 功能项 ID，便于按功能项查询前置关系。
 */
@TableName("aircraft_diagram_line")
public class DiagramLineEntity {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;
    private String diagramGroupId;
    private String fromNodeId;
    private String toNodeId;
    private String fromFunTestItemId;
    private String toFunTestItemId;
    private LocalDateTime createdAt;
    private String createdBy;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getDiagramGroupId() { return diagramGroupId; }
    public void setDiagramGroupId(String diagramGroupId) { this.diagramGroupId = diagramGroupId; }
    public String getFromNodeId() { return fromNodeId; }
    public void setFromNodeId(String fromNodeId) { this.fromNodeId = fromNodeId; }
    public String getToNodeId() { return toNodeId; }
    public void setToNodeId(String toNodeId) { this.toNodeId = toNodeId; }
    public String getFromFunTestItemId() { return fromFunTestItemId; }
    public void setFromFunTestItemId(String fromFunTestItemId) { this.fromFunTestItemId = fromFunTestItemId; }
    public String getToFunTestItemId() { return toFunTestItemId; }
    public void setToFunTestItemId(String toFunTestItemId) { this.toFunTestItemId = toFunTestItemId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
}
