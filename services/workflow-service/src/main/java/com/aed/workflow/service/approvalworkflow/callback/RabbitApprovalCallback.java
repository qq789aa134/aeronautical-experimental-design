package com.aed.workflow.service.approvalworkflow.callback;

import com.aed.common.core.workflow.approvalworkflow.ApprovalActionEvent;
import com.aed.common.core.workflow.approvalworkflow.ApprovalCallback;
import com.aed.common.core.workflow.rabbitmqconfig.ApprovalActionRabbitConstants;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/**
 * 审批回调 RabbitMQ 通道：把统一审批事件投递给 aircraft-service 等业务服务。
 * 发送失败只记日志，不抛出。
 */
@Component
public class RabbitApprovalCallback implements ApprovalCallback {

    private static final Logger log = LoggerFactory.getLogger(RabbitApprovalCallback.class);

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    public RabbitApprovalCallback(RabbitTemplate rabbitTemplate, ObjectMapper objectMapper) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
    }

    /**
     * 序列化事件并按审批路由键投递。
     */
    @Override
    public void onApprovalAction(ApprovalActionEvent event) {
        try {
            String json = objectMapper.writeValueAsString(event);
            rabbitTemplate.convertAndSend(
                    ApprovalActionRabbitConstants.EXCHANGE, ApprovalActionRabbitConstants.ROUTING_KEY, json);
        } catch (Exception ex) {
            log.error("审批动作事件 RabbitMQ 发送失败 instanceId={} processKey={} action={}",
                    event.instanceId(), event.processKey(), event.action(), ex);
        }
    }
}
