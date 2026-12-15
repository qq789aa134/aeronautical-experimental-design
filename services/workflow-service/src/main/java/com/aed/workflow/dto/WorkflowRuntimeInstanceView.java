package com.aed.workflow.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 流程实例。列表不填 outcome、variables、activeTasks。
 * 实例 id 是 Flowable 生成的字符串，不是业务表 UUID。
 */
public class WorkflowRuntimeInstanceView {

    private String id;
    private String processKey;
    private String name;
    private String title;
    private String businessKey;
    private String status;
    private String startUser;
    private LocalDateTime startedAt;
    private LocalDateTime endedAt;
    private String deleteReason;
    private String outcome;
    private Map<String, Object> variables;
    private List<WorkflowRuntimeTaskView> activeTasks;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getProcessKey() { return processKey; }
    public void setProcessKey(String processKey) { this.processKey = processKey; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getBusinessKey() { return businessKey; }
    public void setBusinessKey(String businessKey) { this.businessKey = businessKey; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getStartUser() { return startUser; }
    public void setStartUser(String startUser) { this.startUser = startUser; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }
    public LocalDateTime getEndedAt() { return endedAt; }
    public void setEndedAt(LocalDateTime endedAt) { this.endedAt = endedAt; }
    public String getDeleteReason() { return deleteReason; }
    public void setDeleteReason(String deleteReason) { this.deleteReason = deleteReason; }
    public String getOutcome() { return outcome; }
    public void setOutcome(String outcome) { this.outcome = outcome; }
    public Map<String, Object> getVariables() { return variables; }
    public void setVariables(Map<String, Object> variables) { this.variables = variables; }
    public List<WorkflowRuntimeTaskView> getActiveTasks() { return activeTasks; }
    public void setActiveTasks(List<WorkflowRuntimeTaskView> activeTasks) { this.activeTasks = activeTasks; }
}
