package com.aed.workflow.dto;

/**
 * 复制流程定义。
 */
public class WorkflowDesignCopyRequest {

    private String processKey;
    private String name;

    public String getProcessKey() { return processKey; }
    public void setProcessKey(String processKey) { this.processKey = processKey; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
}
