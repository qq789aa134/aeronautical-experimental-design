package com.aed.aircraft.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 功能项约束条件文件实体，对应表 {@code aircraft_fun_item_constraint_file}。
 * 约束条件的图片/附件独立子表，{@code file_type}=image/attachment。
 */
@TableName("aircraft_fun_item_constraint_file")
public class AircraftFunItemConstraintFileEntity {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;
    private String constraintId;
    private String fileId;
    private String fileType;
    private Integer sortNo;
    private LocalDateTime createdAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getConstraintId() { return constraintId; }
    public void setConstraintId(String constraintId) { this.constraintId = constraintId; }
    public String getFileId() { return fileId; }
    public void setFileId(String fileId) { this.fileId = fileId; }
    public String getFileType() { return fileType; }
    public void setFileType(String fileType) { this.fileType = fileType; }
    public Integer getSortNo() { return sortNo; }
    public void setSortNo(Integer sortNo) { this.sortNo = sortNo; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
