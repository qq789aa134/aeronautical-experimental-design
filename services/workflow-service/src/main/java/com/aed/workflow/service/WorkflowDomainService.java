package com.aed.workflow.service;

import com.aed.common.security.model.CurrentUser;
import com.aed.common.security.util.SecurityUtils;
import com.aed.workflow.entity.TaskApprovalStepEntity;
import com.aed.workflow.entity.TaskEntity;
import com.aed.workflow.mapper.WorkflowTaskApprovalStepMapper;
import com.aed.workflow.mapper.WorkflowTaskMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.flowable.engine.RepositoryService;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
public class WorkflowDomainService {
    private final WorkflowTaskMapper workflowTaskMapper;
    private final WorkflowTaskApprovalStepMapper stepMapper;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final RepositoryService repositoryService;

    public WorkflowDomainService(WorkflowTaskMapper workflowTaskMapper,
                                 WorkflowTaskApprovalStepMapper stepMapper,
                                 KafkaTemplate<String, String> kafkaTemplate,
                                 RepositoryService repositoryService) {
        this.workflowTaskMapper = workflowTaskMapper;
        this.stepMapper = stepMapper;
        this.kafkaTemplate = kafkaTemplate;
        this.repositoryService = repositoryService;
    }

    public Map<String, String> deployDefinition() {
        String deploymentId = repositoryService.createDeployment()
                .addClasspathResource("processes/task-approval.bpmn20.xml")
                .name("task-approval-process")
                .deploy()
                .getId();
        return Map.of("definitionKey", "task-approval-process", "deploymentId", deploymentId, "status", "deployed");
    }

    public List<TaskApprovalStepEntity> getTodoSteps() {
        return stepMapper.selectList(new LambdaQueryWrapper<TaskApprovalStepEntity>()
                .eq(TaskApprovalStepEntity::getStatus, "pending")
                .orderByAsc(TaskApprovalStepEntity::getTaskId, TaskApprovalStepEntity::getStepOrder));
    }

    @Transactional
    public TaskApprovalStepEntity approve(String stepUid, String comment) {
        TaskApprovalStepEntity step = findStepByUid(stepUid);
        if (step == null) {
            return null;
        }
        // 领域权限校验：当前用户须具备该步骤的审批角色且为指定审批人（若已指定）
        String permissionError = checkApprovalPermission(step);
        if (permissionError != null) {
            throw new IllegalArgumentException(permissionError);
        }
        if (step.getApproverUserId() == null) {
            step.setApproverUserId(currentUserId());
        }
        step.setStatus("approved");
        step.setCommentText(comment);
        step.setApprovedAt(LocalDateTime.now());
        stepMapper.updateById(step);

        TaskEntity task = workflowTaskMapper.selectById(step.getTaskId());
        if (task != null) {
            task.setCurrentStep(step.getStepOrder());
            task.setStatus(hasPendingSteps(step.getTaskId()) ? "in-review" : "approved");
            workflowTaskMapper.updateById(task);
        }
        kafkaTemplate.send("workflow-approved", stepUid);
        return step;
    }

    @Transactional
    public TaskApprovalStepEntity reject(String stepUid, String comment) {
        TaskApprovalStepEntity step = findStepByUid(stepUid);
        if (step == null) {
            return null;
        }
        // 领域权限校验：当前用户须具备该步骤的审批角色且为指定审批人（若已指定）
        String permissionError = checkApprovalPermission(step);
        if (permissionError != null) {
            throw new IllegalArgumentException(permissionError);
        }
        if (step.getApproverUserId() == null) {
            step.setApproverUserId(currentUserId());
        }
        step.setStatus("rejected");
        step.setCommentText(comment);
        step.setApprovedAt(LocalDateTime.now());
        stepMapper.updateById(step);

        TaskEntity task = workflowTaskMapper.selectById(step.getTaskId());
        if (task != null) {
            task.setCurrentStep(step.getStepOrder());
            task.setStatus("rejected");
            workflowTaskMapper.updateById(task);
        }
        kafkaTemplate.send("workflow-rejected", stepUid);
        return step;
    }

    private TaskApprovalStepEntity findStepByUid(String stepUid) {
        return stepMapper.selectOne(new LambdaQueryWrapper<TaskApprovalStepEntity>()
                .eq(TaskApprovalStepEntity::getStepUid, stepUid));
    }

    /**
     * 审批权限校验：当前用户须具备该步骤的审批角色，且步骤已指定审批人时须为本人。
     *
     * @return 校验失败原因，通过返回 null
     */
    private String checkApprovalPermission(TaskApprovalStepEntity step) {
        CurrentUser currentUser = SecurityUtils.getCurrentUser();
        if (currentUser == null) {
            return "未认证或令牌已失效";
        }
        if (step.getRole() != null && !step.getRole().isBlank()
                && !currentUser.roles().contains(step.getRole())) {
            return "当前用户无该步骤的审批角色（需要角色: " + step.getRole() + "）";
        }
        if (step.getApproverUserId() != null && !step.getApproverUserId().equals(currentUser.userId())) {
            return "该步骤已指定审批人，当前用户无权审批";
        }
        return null;
    }

    /**
     * 获取当前登录用户 ID，未认证返回 null。
     */
    private String currentUserId() {
        CurrentUser currentUser = SecurityUtils.getCurrentUser();
        return currentUser == null ? null : currentUser.userId();
    }

    private boolean hasPendingSteps(String taskId) {
        Long count = stepMapper.selectCount(new LambdaQueryWrapper<TaskApprovalStepEntity>()
                .eq(TaskApprovalStepEntity::getTaskId, taskId)
                .eq(TaskApprovalStepEntity::getStatus, "pending"));
        return count != null && count > 0;
    }
}
