package com.aed.workflow.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("task_approval_steps")
public class TaskApprovalStepEntity {
    @TableId(type = IdType.ASSIGN_UUID)
    private String id;
    private String stepUid;
    private String taskId;
    private Integer stepOrder;
    private String stepName;
    private String role;
    private String approverUserId;
    private String status;
    private String commentText;
    private LocalDateTime approvedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getStepUid() { return stepUid; }
    public void setStepUid(String stepUid) { this.stepUid = stepUid; }
    public String getTaskId() { return taskId; }
    public void setTaskId(String taskId) { this.taskId = taskId; }
    public Integer getStepOrder() { return stepOrder; }
    public void setStepOrder(Integer stepOrder) { this.stepOrder = stepOrder; }
    public String getStepName() { return stepName; }
    public void setStepName(String stepName) { this.stepName = stepName; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public String getApproverUserId() { return approverUserId; }
    public void setApproverUserId(String approverUserId) { this.approverUserId = approverUserId; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getCommentText() { return commentText; }
    public void setCommentText(String commentText) { this.commentText = commentText; }
    public LocalDateTime getApprovedAt() { return approvedAt; }
    public void setApprovedAt(LocalDateTime approvedAt) { this.approvedAt = approvedAt; }
}
