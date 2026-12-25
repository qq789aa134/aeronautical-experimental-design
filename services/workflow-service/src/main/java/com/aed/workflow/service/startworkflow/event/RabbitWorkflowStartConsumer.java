package com.aed.workflow.service.startworkflow.event;

import com.aed.common.core.workflow.rabbitmqconfig.WorkflowStartRabbitConstants;
import com.aed.common.core.workflow.startworkflow.WorkflowStartCommand;
import com.aed.workflow.dto.WorkflowRuntimeStartRequest;
import com.aed.workflow.service.WorkflowRuntimeService;
import com.aed.workflow.service.rabbitmqconfig.RabbitWorkflowStartConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 启动流程命令消费：收到 aircraft-service 投递的 {@link WorkflowStartCommand} 后，
 * 调用与 {@code POST /api/v1/workflow/Runtime/instances} 相同的开启逻辑。
 * 同一 processKey + businessKey 已有在途实例时幂等跳过。
 * 业务失败只记日志并确认消息，避免毒消息反复重入；基础设施异常继续抛出以便容器重试。
 */
@Component
public class RabbitWorkflowStartConsumer {

    private static final Logger log = LoggerFactory.getLogger(RabbitWorkflowStartConsumer.class);

    private final ObjectMapper objectMapper;
    private final WorkflowRuntimeService workflowRuntimeService;

    public RabbitWorkflowStartConsumer(ObjectMapper objectMapper, WorkflowRuntimeService workflowRuntimeService) {
        this.objectMapper = objectMapper;
        this.workflowRuntimeService = workflowRuntimeService;
    }

    /**
     * 监听启动流程命令队列（拓扑声明见 {@link RabbitWorkflowStartConfig}）。
     */
    @RabbitListener(queues = WorkflowStartRabbitConstants.QUEUE)
    public void onWorkflowStart(String message) {
        WorkflowStartCommand command;
        try {
            command = objectMapper.readValue(message, WorkflowStartCommand.class);
        } catch (Exception ex) {
            log.error("启动流程命令反序列化失败，跳过: {}", message, ex);
            return;
        }
        if (command.processKey() == null || command.processKey().isBlank()
                || command.businessKey() == null || command.businessKey().isBlank()) {
            log.warn("启动流程命令缺少 processKey 或 businessKey，忽略 messageId={}", command.messageId());
            return;
        }
        WorkflowRuntimeStartRequest request = new WorkflowRuntimeStartRequest();
        request.setProcessKey(command.processKey());
        request.setBusinessKey(command.businessKey());
        request.setTitle(command.title());
        request.setVariables(buildVariables(command));
        try {
            workflowRuntimeService.startFromChannel(request, command.releasedBy());
            log.info("通道启动流程完成 messageId={} processKey={} businessKey={}",
                    command.messageId(), command.processKey(), command.businessKey());
        } catch (IllegalArgumentException ex) {
            log.error("通道启动流程业务失败 messageId={} processKey={} businessKey={} reason={}",
                    command.messageId(), command.processKey(), command.businessKey(), ex.getMessage());
        }
    }

    /**
     * 把命令中的业务类型和发布人写入流程变量；空值不写入，避免开启接口拒绝空变量。
     */
    private Map<String, Object> buildVariables(WorkflowStartCommand command) {
        Map<String, Object> variables = new LinkedHashMap<>();
        if (command.businessType() != null && !command.businessType().isBlank()) {
            variables.put("businessType", command.businessType());
        }
        if (command.releasedBy() != null && !command.releasedBy().isBlank()) {
            variables.put("releasedBy", command.releasedBy());
        }
        if (command.messageId() != null && !command.messageId().isBlank()) {
            variables.put("startMessageId", command.messageId());
        }
        return variables;
    }
}
