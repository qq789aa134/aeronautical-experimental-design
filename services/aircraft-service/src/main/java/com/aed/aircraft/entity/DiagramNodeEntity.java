package com.aed.aircraft.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 时序图节点实体，对应表 {@code aircraft_diagram_node}。
 * 同一功能项在同一（机型,架次）下仅有一个节点；
 * {@code startupSatisfied} 为开工条件计算结果：1=满足、0=不满足、null=未计算，图变更时重置为 null；
 * {@code x}/{@code y} 为节点在画布上的左上角坐标（像素），节点宽高固定 176×72 由前端约定。
 */
@TableName("aircraft_diagram_node")
public class DiagramNodeEntity {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;
    private String diagramGroupId;
    private String funTestItemId;
    private Integer startupSatisfied;
    private Integer x;
    private Integer y;
    private LocalDateTime createdAt;
    private String createdBy;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getDiagramGroupId() { return diagramGroupId; }
    public void setDiagramGroupId(String diagramGroupId) { this.diagramGroupId = diagramGroupId; }
    public String getFunTestItemId() { return funTestItemId; }
    public void setFunTestItemId(String funTestItemId) { this.funTestItemId = funTestItemId; }
    public Integer getStartupSatisfied() { return startupSatisfied; }
    public void setStartupSatisfied(Integer startupSatisfied) { this.startupSatisfied = startupSatisfied; }
    public Integer getX() { return x; }
    public void setX(Integer x) { this.x = x; }
    public Integer getY() { return y; }
    public void setY(Integer y) { this.y = y; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
}
