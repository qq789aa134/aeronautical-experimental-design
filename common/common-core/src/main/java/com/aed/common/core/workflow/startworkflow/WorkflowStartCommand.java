package com.aed.common.core.workflow.startworkflow;

import com.aed.common.core.workflow.approvalworkflow.ApprovalProcessKeys;

/**
 * 启动流程命令：aircraft-service 在试验项发布成功后投递到 RabbitMQ，
 * workflow-service 消费后调用与 {@code POST /instances} 相同的开启逻辑。
 *
 * @param messageId    消息 id，便于日志追踪
 * @param processKey   已发布流程标识，试验项发布使用 {@link ApprovalProcessKeys#TEST_ITEM_RELEASE}
 * @param businessKey  业务主键，试验项 id
 * @param businessType 业务类型，与 processKey 同口径，便于消费方过滤
 * @param title        流程实例标题
 * @param releasedBy   发布人用户 id，作为流程发起人；可空
 * @param requestedAt  请求时间，ISO-8601 本地时间字符串
 */
public record WorkflowStartCommand(
        String messageId,
        String processKey,
        String businessKey,
        String businessType,
        String title,
        String releasedBy,
        String requestedAt
) {
}
