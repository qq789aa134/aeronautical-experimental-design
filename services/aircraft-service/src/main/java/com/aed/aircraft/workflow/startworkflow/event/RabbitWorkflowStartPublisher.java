package com.aed.aircraft.workflow.startworkflow.event;

import com.aed.aircraft.entity.AircraftTestItemEntity;
import com.aed.common.core.workflow.approvalworkflow.ApprovalProcessKeys;
import com.aed.common.core.workflow.rabbitmqconfig.WorkflowStartRabbitConstants;
import com.aed.common.core.workflow.startworkflow.WorkflowStartCommand;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

/**
 * 试验项发布成功后，向 workflow-service 投递启动流程命令。
 * 发送失败只记日志，不回滚已经提交的发布结果。
 */
@Component
public class RabbitWorkflowStartPublisher {

    private static final Logger log = LoggerFactory.getLogger(RabbitWorkflowStartPublisher.class);

    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    public RabbitWorkflowStartPublisher(RabbitTemplate rabbitTemplate, ObjectMapper objectMapper) {
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
    }

    /**
     * 事务提交后再发消息；当前没有事务时立即发送。
     */
    public void publishTestItemReleaseAfterCommit(AircraftTestItemEntity item) {
        if (item == null || item.getId() == null || item.getId().isBlank()) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    sendTestItemRelease(item);
                }
            });
            return;
        }
        sendTestItemRelease(item);
    }

    /**
     * 组装启动命令并投递到 workflow-start 交换机。
     */
    private void sendTestItemRelease(AircraftTestItemEntity item) {
        WorkflowStartCommand command = new WorkflowStartCommand(
                UUID.randomUUID().toString().replace("-", ""),
                ApprovalProcessKeys.TEST_ITEM_RELEASE,
                item.getId(),
                ApprovalProcessKeys.TEST_ITEM_RELEASE,
                buildTitle(item),
                item.getReleasedBy(),
                LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS).toString());
        try {
            String json = objectMapper.writeValueAsString(command);
            rabbitTemplate.convertAndSend(
                    WorkflowStartRabbitConstants.EXCHANGE,
                    WorkflowStartRabbitConstants.ROUTING_KEY,
                    json);
            log.info("已投递试验项发布启动流程命令 testItemId={} processKey={}",
                    item.getId(), ApprovalProcessKeys.TEST_ITEM_RELEASE);
        } catch (Exception ex) {
            log.error("试验项发布启动流程命令发送失败 testItemId={}", item.getId(), ex);
        }
    }

    private String buildTitle(AircraftTestItemEntity item) {
        String name = item.getName() == null ? "" : item.getName().trim();
        if (name.isEmpty()) {
            return "试验项发布审批";
        }
        String title = "试验项发布审批：" + name;
        return title.length() > 200 ? title.substring(0, 200) : title;
    }
}
