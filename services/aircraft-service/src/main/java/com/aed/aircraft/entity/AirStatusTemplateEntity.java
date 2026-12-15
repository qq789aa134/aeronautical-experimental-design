package com.aed.aircraft.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 飞机状态模板实体，对应表 {@code aircraft_air_status_template}（旧 TPRD_T_FUNTESTITEM_AST）。
 * {@code code} 在开工条件计算时与总装同步表的 {@code xh} 匹配。
 */
@TableName("aircraft_air_status_template")
public class AirStatusTemplateEntity {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;
    private String name;
    private String code;
    private Integer sort;
    private LocalDateTime createdAt;
    private String createdBy;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
}
