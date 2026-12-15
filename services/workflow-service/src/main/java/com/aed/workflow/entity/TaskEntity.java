package com.aed.workflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("tasks")
public class TaskEntity {
    @TableId(type = IdType.ASSIGN_UUID)
    private String id;
    private String taskUid;
    private String status;
    private Integer currentStep;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTaskUid() { return taskUid; }
    public void setTaskUid(String taskUid) { this.taskUid = taskUid; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getCurrentStep() { return currentStep; }
    public void setCurrentStep(Integer currentStep) { this.currentStep = currentStep; }
}
