package com.aed.aircraft.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 功能项约束条件实体，对应表 {@code aircraft_fun_item_constraint}。
 * 挂在功能项或功能点下，{@code fun_item_type} 区分关联对象类型：fun_item=功能项，fun_point=功能点。
 */
@TableName("aircraft_fun_item_constraint")
public class AircraftFunItemConstraintEntity {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;
    private String funItemId;
    private String funItemType;
    private Integer sortNo;
    private String pictureName;
    private String pictureCode;
    private String declaration;
    private String conditionText;
    private String importantDegree;
    private String relObjTable;
    private String tableSource;
    private String createdBy;
    private LocalDateTime createdAt;
    private String updatedBy;
    private LocalDateTime updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getFunItemId() { return funItemId; }
    public void setFunItemId(String funItemId) { this.funItemId = funItemId; }
    public String getFunItemType() { return funItemType; }
    public void setFunItemType(String funItemType) { this.funItemType = funItemType; }
    public Integer getSortNo() { return sortNo; }
    public void setSortNo(Integer sortNo) { this.sortNo = sortNo; }
    public String getPictureName() { return pictureName; }
    public void setPictureName(String pictureName) { this.pictureName = pictureName; }
    public String getPictureCode() { return pictureCode; }
    public void setPictureCode(String pictureCode) { this.pictureCode = pictureCode; }
    public String getDeclaration() { return declaration; }
    public void setDeclaration(String declaration) { this.declaration = declaration; }
    public String getConditionText() { return conditionText; }
    public void setConditionText(String conditionText) { this.conditionText = conditionText; }
    public String getImportantDegree() { return importantDegree; }
    public void setImportantDegree(String importantDegree) { this.importantDegree = importantDegree; }
    public String getRelObjTable() { return relObjTable; }
    public void setRelObjTable(String relObjTable) { this.relObjTable = relObjTable; }
    public String getTableSource() { return tableSource; }
    public void setTableSource(String tableSource) { this.tableSource = tableSource; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
