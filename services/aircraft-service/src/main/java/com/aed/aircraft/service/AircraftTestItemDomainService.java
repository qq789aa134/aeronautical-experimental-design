package com.aed.aircraft.service;

import com.aed.aircraft.entity.AircraftFunTestItemEntity;
import com.aed.aircraft.entity.AircraftModelPartEntity;
import com.aed.aircraft.entity.AircraftTestItemEntity;
import com.aed.aircraft.mapper.AircraftFunTestItemMapper;
import com.aed.aircraft.mapper.AircraftModelPartMapper;
import com.aed.aircraft.mapper.AircraftTestItemMapper;
import com.aed.aircraft.enums.ReleaseState;
import com.aed.aircraft.workflow.approvalworkflow.statemachine.TestItemApprovalStateMachine;
import com.aed.aircraft.workflow.startworkflow.event.RabbitWorkflowStartPublisher;
import com.aed.common.core.workflow.approvalworkflow.ApprovalAction;
import com.aed.common.core.workflow.approvalworkflow.WorkflowStatus;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 试验项领域服务：列表、详情、增删改、发布与撤回。
 * 发布仍直接改 {@code release_state}，成功后投递启动流程命令；审批回调只更新审批状态。
 */
@Service
public class AircraftTestItemDomainService {

    private final AircraftTestItemMapper testItemMapper;
    private final AircraftFunTestItemMapper funTestItemMapper;
    private final AircraftModelPartMapper partMapper;
    private final RabbitWorkflowStartPublisher workflowStartPublisher;

    public AircraftTestItemDomainService(AircraftTestItemMapper testItemMapper, AircraftFunTestItemMapper funTestItemMapper,
                                         AircraftModelPartMapper partMapper,
                                         RabbitWorkflowStartPublisher workflowStartPublisher) {
        this.testItemMapper = testItemMapper;
        this.funTestItemMapper = funTestItemMapper;
        this.partMapper = partMapper;
        this.workflowStartPublisher = workflowStartPublisher;
    }

    /**
     * 查询试验项列表，可按机型、所属结构部件、名称（模糊）与发布状态过滤。
     * 排序：sindex 升序（空值在前），其次 created_at 升序。
     */
    public List<AircraftTestItemEntity> listTestItems(String modelId, String partId, String name, String releaseState) {
        LambdaQueryWrapper<AircraftTestItemEntity> wrapper = new LambdaQueryWrapper<>();
        if (modelId != null && !modelId.isBlank()) {
            wrapper.eq(AircraftTestItemEntity::getModelId, modelId);
        }
        if (partId != null && !partId.isBlank()) {
            wrapper.eq(AircraftTestItemEntity::getPartId, partId);
        }
        if (name != null && !name.isBlank()) {
            wrapper.like(AircraftTestItemEntity::getName, name);
        }
        if (releaseState != null && !releaseState.isBlank()) {
            wrapper.eq(AircraftTestItemEntity::getReleaseState, releaseState);
        }
        wrapper.orderByAsc(AircraftTestItemEntity::getSindex)
                .orderByAsc(AircraftTestItemEntity::getCreatedAt);
        return testItemMapper.selectList(wrapper);
    }

    /**
     * 按 ID 查询试验项，不存在时抛出 IllegalArgumentException。
     */
    public AircraftTestItemEntity getTestItem(String id) {
        return requireTestItemExists(id);
    }

    /**
     * 新建试验项：挂接到结构部件，model_id 由所属结构部件自动带出；
     * 初始值固定为 version='1.0'、release_state='draft'、sindex 为空。
     */
    public AircraftTestItemEntity createTestItem(AircraftTestItemEntity item) {
        if (item.getPartId() == null || item.getPartId().isBlank()) {
            throw new IllegalArgumentException("所属结构部件 ID 不能为空");
        }
        AircraftModelPartEntity part = partMapper.selectById(item.getPartId());
        if (part == null) {
            throw new IllegalArgumentException("所属结构部件不存在");
        }
        if (item.getName() == null || item.getName().isBlank()) {
            throw new IllegalArgumentException("试验项名称不能为空");
        }
        // 主键由本系统生成；model_id 不接受前端传入；发布相关字段按初始值固定
        item.setId(null);
        item.setModelId(part.getModelId());
        item.setVersion("1.0");
        item.setReleaseState(ReleaseState.DRAFT.code());
        item.setApprovalStatus(WorkflowStatus.NONE.code());
        item.setWorkflowInstanceId(null);
        item.setSindex(null);
        item.setCreatedAt(null);
        item.setReleasedBy(null);
        item.setReleasedAt(null);
        testItemMapper.insert(item);
        return testItemMapper.selectById(item.getId());
    }

    /**
     * 按 ID 更新试验项：仅未发布（draft）可更新；
     * part_id、model_id 不可变更；release_state、sindex、version 及创建/发布审计字段不接受更新（未传字段不更新）。
     */
    public AircraftTestItemEntity updateTestItem(String id, AircraftTestItemEntity item) {
        AircraftTestItemEntity existing = requireTestItemExists(id);
        if (ReleaseState.RELEASED.matches(existing.getReleaseState())) {
            throw new IllegalArgumentException("试验项已发布，不允许修改，请先撤回");
        }
        // 请求体未携带任何可更新字段（如 {}）：按「未传字段不更新」语义直接返回现有实体（幂等空操作），
        // 避免 MyBatis-Plus 对全 null 实体生成缺少 SET 子句的无效 SQL 导致 500
        if (hasNoUpdatableFields(item)) {
            return existing;
        }
        AircraftTestItemEntity update = new AircraftTestItemEntity();
        update.setId(id);
        update.setCode(item.getCode());
        update.setName(item.getName());
        update.setDescription(item.getDescription());
        update.setTypeId(item.getTypeId());
        update.setTestType(item.getTestType());
        update.setTestMethod(item.getTestMethod());
        update.setTestEnvironment(item.getTestEnvironment());
        update.setValidity(item.getValidity());
        update.setSecretLevel(item.getSecretLevel());
        update.setTemplateId(item.getTemplateId());
        testItemMapper.updateById(update);
        return testItemMapper.selectById(id);
    }

    /**
     * 删除试验项：已发布不允许删除；存在功能项时拒绝删除。
     */
    public void deleteTestItem(String id) {
        AircraftTestItemEntity existing = requireTestItemExists(id);
        if (ReleaseState.RELEASED.matches(existing.getReleaseState())) {
            throw new IllegalArgumentException("试验项已发布，不允许删除");
        }
        Long childCount = funTestItemMapper.selectCount(new LambdaQueryWrapper<AircraftFunTestItemEntity>()
                .eq(AircraftFunTestItemEntity::getTestItemId, id));
        if (childCount != null && childCount > 0) {
            throw new IllegalArgumentException("该试验项存在功能项，无法删除，请先删除功能项");
        }
        testItemMapper.deleteById(id);
    }

    /**
     * 发布试验项：直接置为已发布并记录发布人与发布时间；不级联其下功能项。
     * 审批状态进入 pending。事务提交后向 workflow-service 投递启动流程命令，发送失败不回滚发布。
     */
    @Transactional
    public AircraftTestItemEntity releaseTestItem(String id, String releasedBy) {
        AircraftTestItemEntity existing = requireTestItemExists(id);
        if (ReleaseState.RELEASED.matches(existing.getReleaseState())) {
            throw new IllegalArgumentException("当前数据已发布，不能重复发布");
        }
        String operator = (releasedBy == null || releasedBy.isBlank()) ? null : releasedBy;
        WorkflowStatus nextApproval = TestItemApprovalStateMachine.afterRelease(existing.getApprovalStatus());
        testItemMapper.update(null, new LambdaUpdateWrapper<AircraftTestItemEntity>()
                .eq(AircraftTestItemEntity::getId, id)
                .set(AircraftTestItemEntity::getReleaseState, ReleaseState.RELEASED.code())
                .set(AircraftTestItemEntity::getReleasedBy, operator)
                .set(AircraftTestItemEntity::getReleasedAt, LocalDateTime.now())
                .set(AircraftTestItemEntity::getApprovalStatus, nextApproval.code())
                .set(AircraftTestItemEntity::getWorkflowInstanceId, null));
        AircraftTestItemEntity released = testItemMapper.selectById(id);
        workflowStartPublisher.publishTestItemReleaseAfterCommit(released);
        return released;
    }

    /**
     * 撤回试验项：置回未发布并清空发布人与发布时间；不联动其下功能项。
     * 审批状态回到 none，并清空流程实例 id。
     */
    @Transactional
    public AircraftTestItemEntity recallTestItem(String id) {
        AircraftTestItemEntity existing = requireTestItemExists(id);
        if (!ReleaseState.RELEASED.matches(existing.getReleaseState())) {
            throw new IllegalArgumentException("当前数据未发布，不能撤回");
        }
        testItemMapper.update(null, new LambdaUpdateWrapper<AircraftTestItemEntity>()
                .eq(AircraftTestItemEntity::getId, id)
                .set(AircraftTestItemEntity::getReleaseState, ReleaseState.DRAFT.code())
                .set(AircraftTestItemEntity::getReleasedBy, null)
                .set(AircraftTestItemEntity::getReleasedAt, null)
                .set(AircraftTestItemEntity::getApprovalStatus, TestItemApprovalStateMachine.afterRecall().code())
                .set(AircraftTestItemEntity::getWorkflowInstanceId, null));
        return testItemMapper.selectById(id);
    }

    /**
     * 按审批回调更新试验项工作流状态与流程实例 id。
     * 发布状态不在这里改：发布接口已经直接置为 released。
     * 若历史数据仍是 draft 且流程已同意办结，则补做一次发布，兼容旧的“先审批后发布”路径。
     */
    @Transactional
    public AircraftTestItemEntity applyReleaseApproval(String id, String instanceId, String actionCode, boolean processFinished) {
        AircraftTestItemEntity existing = requireTestItemExists(id);
        ApprovalAction action = ApprovalAction.fromCode(actionCode);
        WorkflowStatus next = TestItemApprovalStateMachine.transit(existing.getApprovalStatus(), action, processFinished);
        LambdaUpdateWrapper<AircraftTestItemEntity> update = new LambdaUpdateWrapper<AircraftTestItemEntity>()
                .eq(AircraftTestItemEntity::getId, id)
                .set(AircraftTestItemEntity::getApprovalStatus, next.code())
                .set(AircraftTestItemEntity::getWorkflowInstanceId, instanceId);
        if (processFinished && action == ApprovalAction.AGREE
                && ReleaseState.DRAFT.matches(existing.getReleaseState())) {
            update.set(AircraftTestItemEntity::getReleaseState, ReleaseState.RELEASED.code())
                    .set(AircraftTestItemEntity::getReleasedAt, LocalDateTime.now());
        }
        testItemMapper.update(null, update);
        return testItemMapper.selectById(id);
    }

    /**
     * 判断更新请求体是否未携带任何可更新字段（可更新字段均为 null，如空请求体 {}）。
     */
    private boolean hasNoUpdatableFields(AircraftTestItemEntity item) {
        return item == null
                || (item.getCode() == null
                && item.getName() == null
                && item.getDescription() == null
                && item.getTypeId() == null
                && item.getTestType() == null
                && item.getTestMethod() == null
                && item.getTestEnvironment() == null
                && item.getValidity() == null
                && item.getSecretLevel() == null
                && item.getTemplateId() == null);
    }

    /**
     * 校验试验项存在，不存在抛出 IllegalArgumentException。
     */
    private AircraftTestItemEntity requireTestItemExists(String id) {
        AircraftTestItemEntity item = (id == null || id.isBlank()) ? null : testItemMapper.selectById(id);
        if (item == null) {
            throw new IllegalArgumentException("试验项不存在");
        }
        return item;
    }
}
