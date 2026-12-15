package com.aed.workflow.dto;

/**
 * 新建流程定义。
 */
public class WorkflowDesignCreateRequest {

    private String processKey;
    private String name;
    private String description;

    public String getProcessKey() { return processKey; }
    public void setProcessKey(String processKey) { this.processKey = processKey; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}
