package com.aed.common.core.workflow.approvalworkflow;

/**
 * 业务侧工作流状态，对应试验项等业务表的 {@code approval_status}。
 * 与发布状态 {@code release_state} 分开：发布接口仍直接改发布状态，本枚举只跟踪审批流程。
 */
public enum WorkflowStatus {

    /** 尚未进入审批，或撤回后回到初始 */
    NONE("none"),

    /** 已发起流程，审批进行中 */
    PENDING("pending"),

    /** 流程办结且最终同意 */
    APPROVED("approved"),

    /** 流程办结且最终拒绝 */
    REJECTED("rejected"),

    /** 流程被强制结束 */
    CANCELLED("cancelled");

    private final String code;

    WorkflowStatus(String code) {
        this.code = code;
    }

    /**
     * 落库与消息中的状态编码。
     */
    public String code() {
        return code;
    }

    /**
     * 空值视为 {@link #NONE}；无法识别时返回 null。
     */
    public static WorkflowStatus fromCode(String code) {
        if (code == null || code.isBlank()) {
            return NONE;
        }
        String value = code.trim();
        for (WorkflowStatus status : values()) {
            if (status.code.equals(value)) {
                return status;
            }
        }
        return null;
    }

    /**
     * 由本次审批动作和是否办结推导流程状态。
     * 未办结一律视为审批中；办结后按同意/拒绝/结束落到终态。
     */
    public static WorkflowStatus fromAction(ApprovalAction action, boolean processFinished) {
        if (action == ApprovalAction.END) {
            return CANCELLED;
        }
        if (!processFinished) {
            return PENDING;
        }
        if (action == ApprovalAction.REJECT) {
            return REJECTED;
        }
        return APPROVED;
    }
}
