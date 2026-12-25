package com.aed.common.core.workflow.approvalworkflow;

/**
 * 通用审批动作事件：workflow-service 在审批事务提交后发布，各业务服务消费。
 * 纯数据契约，发送方与消费方各自用本服务的 ObjectMapper 做 JSON 字符串互转，不依赖跨服务的类型头。
 *
 * @param instanceId      流程实例 id
 * @param processKey      流程模型 processKey，即业务类型约定（见 {@link ApprovalProcessKeys}）
 * @param businessKey     业务主键 id，start 接口传入；可为 null（消费方应忽略无业务键的事件）
 * @param processTitle    流程实例标题
 * @param startUser       发起人 userId
 * @param action          本次审批动作：agree | reject | end
 * @param operator        本次办理人 userId
 * @param actionTime      办理时间，ISO-8601 字符串（服务器本地时区，见事件契约文档）
 * @param processFinished 本次动作后流程实例是否办结（已结束为 true）
 * @param workflowStatus  本次动作后的业务工作流状态：pending | approved | rejected | cancelled
 */
public record ApprovalActionEvent(
        String instanceId,
        String processKey,
        String businessKey,
        String processTitle,
        String startUser,
        String action,
        String operator,
        String actionTime,
        boolean processFinished,
        String workflowStatus
) {
}
