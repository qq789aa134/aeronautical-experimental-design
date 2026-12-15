package com.aed.workflow.dto;

/**
 * 同意或拒绝当前待办。taskId、comment 都可空。
 */
public class WorkflowRuntimeActionRequest {

    private String taskId;
    private String comment;

    public String getTaskId() { return taskId; }
    public void setTaskId(String taskId) { this.taskId = taskId; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
}
