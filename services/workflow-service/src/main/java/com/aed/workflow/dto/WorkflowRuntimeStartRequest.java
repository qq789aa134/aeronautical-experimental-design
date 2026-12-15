package com.aed.workflow.dto;

import java.util.Map;

/**
 * 开启已发布流程。
 */
public class WorkflowRuntimeStartRequest {

    private String processKey;
    private String businessKey;
    private String title;
    private Map<String, Object> variables;

    public String getProcessKey() { return processKey; }
    public void setProcessKey(String processKey) { this.processKey = processKey; }
    public String getBusinessKey() { return businessKey; }
    public void setBusinessKey(String businessKey) { this.businessKey = businessKey; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public Map<String, Object> getVariables() { return variables; }
    public void setVariables(Map<String, Object> variables) { this.variables = variables; }
}
