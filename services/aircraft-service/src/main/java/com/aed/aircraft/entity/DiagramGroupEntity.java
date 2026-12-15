package com.aed.aircraft.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 时序图组实体，对应表 {@code aircraft_diagram_group}。
 * 一个连通分量为一个组；组直接携带机型与架次，不再使用旧系统的机型-架次中间表。
 */
@TableName("aircraft_diagram_group")
public class DiagramGroupEntity {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;
    private String modelId;
    private Integer sortie;
    private LocalDateTime createdAt;
    private String createdBy;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getModelId() { return modelId; }
    public void setModelId(String modelId) { this.modelId = modelId; }
    public Integer getSortie() { return sortie; }
    public void setSortie(Integer sortie) { this.sortie = sortie; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
}
