package com.aed.task.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDate;

@TableName("tasks")
public class TaskEntity {
    @TableId(type = IdType.ASSIGN_UUID)
    private String id;
    private String taskUid;
    private String title;
    private String description;
    private String type;
    private String priority;
    private String status;
    private String modelId;
    private String sortieId;
    private String createdBy;
    private Integer currentStep;
    private LocalDate deadline;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTaskUid() { return taskUid; }
    public void setTaskUid(String taskUid) { this.taskUid = taskUid; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getPriority() { return priority; }
    public void setPriority(String priority) { this.priority = priority; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getModelId() { return modelId; }
    public void setModelId(String modelId) { this.modelId = modelId; }
    public String getSortieId() { return sortieId; }
    public void setSortieId(String sortieId) { this.sortieId = sortieId; }
    public String getCreatedBy() { return createdBy; }
    public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }
    public Integer getCurrentStep() { return currentStep; }
    public void setCurrentStep(Integer currentStep) { this.currentStep = currentStep; }
    public LocalDate getDeadline() { return deadline; }
    public void setDeadline(LocalDate deadline) { this.deadline = deadline; }
}
