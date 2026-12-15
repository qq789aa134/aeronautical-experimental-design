package com.aed.workflow.dto;

/**
 * 强制结束在途流程。reason 可空。
 */
public class WorkflowRuntimeEndRequest {

    private String reason;

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
