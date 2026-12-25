package com.aed.aircraft.workflow.approvalworkflow.callback;

import com.aed.aircraft.service.AircraftFunTestItemDomainService;
import com.aed.aircraft.service.AircraftFunTestPointDomainService;
import com.aed.aircraft.service.AircraftTestItemDomainService;
import com.aed.common.core.workflow.approvalworkflow.ApprovalAction;
import com.aed.common.core.workflow.approvalworkflow.ApprovalActionEvent;
import com.aed.common.core.workflow.approvalworkflow.ApprovalCallback;
import com.aed.common.core.workflow.approvalworkflow.ApprovalProcessKeys;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 通用审批动作事件处理：RabbitMQ 消费后把统一审批事件落到试验规划业务状态。
 * 实现 {@link ApprovalCallback}。
 * 试验项发布：按状态机更新 {@code approval_status}，发布状态已由发布接口直接写成 released。
 * 其余业务：仅处理流程已办结（processFinished=true）的事件，agree 才执行发布/撤回，reject 不落库。
 * 异常全部吞掉不抛出：消费不卡死；失败仅日志（v1 不重试，见事件契约文档）。
 * 重复投递靠业务状态幂等去重。
 */
@Component
public class ApprovalActionHandler implements ApprovalCallback {

    private static final Logger log = LoggerFactory.getLogger(ApprovalActionHandler.class);

    private final ObjectMapper objectMapper;
    private final AircraftTestItemDomainService testItemDomainService;
    private final AircraftFunTestItemDomainService funTestItemDomainService;
    private final AircraftFunTestPointDomainService funTestPointDomainService;

    public ApprovalActionHandler(ObjectMapper objectMapper,
                                 AircraftTestItemDomainService testItemDomainService,
                                 AircraftFunTestItemDomainService funTestItemDomainService,
                                 AircraftFunTestPointDomainService funTestPointDomainService) {
        this.objectMapper = objectMapper;
        this.testItemDomainService = testItemDomainService;
        this.funTestItemDomainService = funTestItemDomainService;
        this.funTestPointDomainService = funTestPointDomainService;
    }

    /**
     * 处理 JSON 字符串消息。
     */
    public void handleJson(String message) {
        ApprovalActionEvent event;
        try {
            event = objectMapper.readValue(message, ApprovalActionEvent.class);
        } catch (Exception ex) {
            log.error("审批动作事件反序列化失败，跳过: {}", message, ex);
            return;
        }
        onApprovalAction(event);
    }

    /**
     * 统一回调入口：校验业务键后按 processKey 分发。
     */
    @Override
    public void onApprovalAction(ApprovalActionEvent event) {
        if (event == null) {
            return;
        }
        if (event.businessKey() == null || event.businessKey().isBlank()) {
            log.warn("事件缺少 businessKey，忽略 instanceId={} processKey={}",
                    event.instanceId(), event.processKey());
            return;
        }
        try {
            apply(event);
        } catch (IllegalArgumentException ex) {
            if (isDuplicateState(ex.getMessage())) {
                log.info("重复消费幂等跳过: {} processKey={} businessKey={}",
                        ex.getMessage(), event.processKey(), event.businessKey());
            } else {
                log.error("审批落库业务失败 processKey={} businessKey={} action={}",
                        event.processKey(), event.businessKey(), event.action(), ex);
            }
        } catch (Exception ex) {
            log.error("审批落库异常 processKey={} businessKey={} action={}",
                    event.processKey(), event.businessKey(), event.action(), ex);
        }
    }

    /**
     * 按 processKey × action 分发。试验项发布走状态机；其余流程保持办结后 agree 才落库。
     */
    private void apply(ApprovalActionEvent event) {
        ApprovalAction action = ApprovalAction.fromCode(event.action());
        boolean agree = action == ApprovalAction.AGREE;
        String id = event.businessKey();
        String operator = event.operator();
        switch (event.processKey()) {
            case ApprovalProcessKeys.TEST_ITEM_RELEASE -> testItemDomainService.applyReleaseApproval(
                    id, event.instanceId(), event.action(), event.processFinished());
            case ApprovalProcessKeys.TEST_ITEM_RECALL -> {
                if (event.processFinished() && agree) {
                    testItemDomainService.recallTestItem(id);
                }
            }
            case ApprovalProcessKeys.FUN_TEST_ITEM_RELEASE -> {
                if (event.processFinished() && agree) {
                    funTestItemDomainService.releaseFunTestItem(id, operator);
                }
            }
            case ApprovalProcessKeys.FUN_TEST_ITEM_RECALL -> {
                if (event.processFinished() && agree) {
                    funTestItemDomainService.recallFunTestItem(id);
                }
            }
            case ApprovalProcessKeys.FUN_TEST_POINT_RELEASE -> {
                if (event.processFinished() && agree) {
                    funTestPointDomainService.releaseFunTestPoint(id, operator);
                }
            }
            case ApprovalProcessKeys.FUN_TEST_POINT_RECALL -> {
                if (event.processFinished() && agree) {
                    funTestPointDomainService.recallFunTestPoint(id);
                }
            }
            default -> log.warn("未知 processKey，忽略: {} instanceId={}",
                    event.processKey(), event.instanceId());
        }
    }

    /**
     * 识别 DomainService 对重复状态抛出的幂等异常（消费方与 DomainService 同库同代码，文本是稳定的内部契约）。
     */
    private boolean isDuplicateState(String message) {
        return message != null && (message.contains("不能重复发布") || message.contains("不能撤回"));
    }
}
