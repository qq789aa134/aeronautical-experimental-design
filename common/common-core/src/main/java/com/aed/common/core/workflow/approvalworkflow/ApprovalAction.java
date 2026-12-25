package com.aed.common.core.workflow.approvalworkflow;

/**
 * 统一审批动作：同意、拒绝、强制结束。
 * 发送方写入 {@link ApprovalActionEvent#action()}，消费方按该枚举驱动状态机。
 */
public enum ApprovalAction {

    /** 同意当前待办 */
    AGREE("agree"),

    /** 拒绝当前待办 */
    REJECT("reject"),

    /** 强制结束在途实例，不走流程图 */
    END("end");

    private final String code;

    ApprovalAction(String code) {
        this.code = code;
    }

    /**
     * 写入消息与流程变量的动作编码。
     */
    public String code() {
        return code;
    }

    /**
     * 按编码解析动作；无法识别时返回 null，由调用方决定忽略或失败。
     */
    public static ApprovalAction fromCode(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        String value = code.trim();
        for (ApprovalAction action : values()) {
            if (action.code.equals(value)) {
                return action;
            }
        }
        return null;
    }
}
