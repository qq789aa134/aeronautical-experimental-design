package com.aed.aircraft.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 功能项飞机状态关联实体，对应表 {@code aircraft_fun_item_air_status}（旧 TPRD_T_FUNTESTITEM_ASD）。
 * 描述功能项对飞机状态的需求；开工条件计算时只取 {@code status='F'} 的有效需求。
 * 旧系统 ISUSERING/ISLOADING 两列语义不明，已按设计取消，不迁移。
 */
@TableName("aircraft_fun_item_air_status")
public class FunItemAirStatusEntity {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;
    private String templateId;
    private String funTestItemId;
    private String status;
    private Integer airNumber;
    private String remark;
    private LocalDateTime createdAt;
    private String createdBy;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTemplateId() { return templateId; }
    public void setTemplateId(String templateId) { this.templateId = templateId; }
    public String getFunTestItemId() { return funTestItemId; }
    public void setFunTestItemId(String funTestItemId) { this.funTestItemId = funTestItemId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getAirNumber() { return airNumber; }
    public void setAirNumber(Integer airNumber) { this.airNumber = airNumber; }
    public String getRemark() { return remark; }
    public void setRemark(String remark) { this.remark = remark; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
}
