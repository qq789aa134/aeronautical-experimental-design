package com.aed.workflow.dto;

import java.time.LocalDateTime;

/**
 * 流程定义列表/详情。不含 BPMN XML。
 */
public class WorkflowDesignModelView {

    private String id;
    private String processKey;
    private String name;
    private String description;
    private String status;
    private Integer latestVersion;
    private String draftVersionId;
    private Integer draftVersion;
    private String activeVersionId;
    private Integer activeVersion;
    private String updatedBy;

    private LocalDateTime updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getProcessKey() { return processKey; }
    public void setProcessKey(String processKey) { this.processKey = processKey; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Integer getLatestVersion() { return latestVersion; }
    public void setLatestVersion(Integer latestVersion) { this.latestVersion = latestVersion; }
    public String getDraftVersionId() { return draftVersionId; }
    public void setDraftVersionId(String draftVersionId) { this.draftVersionId = draftVersionId; }
    public Integer getDraftVersion() { return draftVersion; }
    public void setDraftVersion(Integer draftVersion) { this.draftVersion = draftVersion; }
    public String getActiveVersionId() { return activeVersionId; }
    public void setActiveVersionId(String activeVersionId) { this.activeVersionId = activeVersionId; }
    public Integer getActiveVersion() { return activeVersion; }
    public void setActiveVersion(Integer activeVersion) { this.activeVersion = activeVersion; }
    public String getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(String updatedBy) { this.updatedBy = updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
