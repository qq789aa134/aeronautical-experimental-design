package com.aed.aircraft.service;

import com.aed.aircraft.dto.SortRequest;
import com.aed.aircraft.entity.AircraftFunTestItemEntity;
import com.aed.aircraft.entity.AircraftTestItemEntity;
import com.aed.aircraft.mapper.AircraftFunTestItemMapper;
import com.aed.aircraft.mapper.AircraftTestItemMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class AircraftFunTestItemDomainService {

    private final AircraftFunTestItemMapper funTestItemMapper;
    private final AircraftTestItemMapper testItemMapper;
    private final AircraftFunTestPointDomainService funTestPointDomainService;

    public AircraftFunTestItemDomainService(AircraftFunTestItemMapper funTestItemMapper, AircraftTestItemMapper testItemMapper,
                                            AircraftFunTestPointDomainService funTestPointDomainService) {
        this.funTestItemMapper = funTestItemMapper;
        this.testItemMapper = testItemMapper;
        this.funTestPointDomainService = funTestPointDomainService;
    }

    /**
     * 查询功能项列表，可按所属试验项、机型、名称（模糊）与发布状态过滤。
     * 排序：sindex 升序（空值在前），其次 created_at 升序。
     */
    public List<AircraftFunTestItemEntity> listFunTestItems(String testItemId, String modelId, String name,
                                                            String releaseState) {
        LambdaQueryWrapper<AircraftFunTestItemEntity> wrapper = new LambdaQueryWrapper<>();
        if (testItemId != null && !testItemId.isBlank()) {
            wrapper.eq(AircraftFunTestItemEntity::getTestItemId, testItemId);
        }
        if (modelId != null && !modelId.isBlank()) {
            wrapper.eq(AircraftFunTestItemEntity::getModelId, modelId);
        }
        if (name != null && !name.isBlank()) {
            wrapper.like(AircraftFunTestItemEntity::getName, name);
        }
        if (releaseState != null && !releaseState.isBlank()) {
            wrapper.eq(AircraftFunTestItemEntity::getReleaseState, releaseState);
        }
        wrapper.orderByAsc(AircraftFunTestItemEntity::getSindex)
                .orderByAsc(AircraftFunTestItemEntity::getCreatedAt);
        return funTestItemMapper.selectList(wrapper);
    }

    /**
     * 按 ID 查询功能项，不存在时抛出 IllegalArgumentException。
     */
    public AircraftFunTestItemEntity getFunTestItem(String id) {
        return requireFunTestItemExists(id);
    }

    /**
     * 新建功能项：挂接到试验项，model_id、test_item_id 由所属试验项自动带出；
     * 所属试验项必须已发布；初始值固定为 version='1.0'、release_state='draft'、all_sort=1、sindex 为空。
     */
    public AircraftFunTestItemEntity createFunTestItem(AircraftFunTestItemEntity item) {
        if (item.getTestItemId() == null || item.getTestItemId().isBlank()) {
            throw new IllegalArgumentException("所属试验项 ID 不能为空");
        }
        AircraftTestItemEntity testItem = testItemMapper.selectById(item.getTestItemId());
        if (testItem == null) {
            throw new IllegalArgumentException("所属试验项不存在");
        }
        if (!"released".equals(testItem.getReleaseState())) {
            throw new IllegalArgumentException("上一级未发布不能新增！");
        }
        if (item.getName() == null || item.getName().isBlank()) {
            throw new IllegalArgumentException("功能项名称不能为空");
        }
        // 主键由本系统生成；model_id、test_item_id 不接受前端传入；发布相关字段按初始值固定
        item.setId(null);
        item.setModelId(testItem.getModelId());
        item.setVersion("1.0");
        item.setReleaseState("draft");
        item.setAllSort(1);
        item.setSindex(null);
        item.setCreatedAt(null);
        item.setReleasedBy(null);
        item.setReleasedAt(null);
        funTestItemMapper.insert(item);
        return funTestItemMapper.selectById(item.getId());
    }

    /**
     * 按 ID 更新功能项：仅未发布（draft）可更新；
     * test_item_id、model_id 不可变更；sindex、all_sort 仅通过排序接口维护，version、release_state 及创建/发布审计字段不接受更新（未传字段不更新）。
     */
    public AircraftFunTestItemEntity updateFunTestItem(String id, AircraftFunTestItemEntity item) {
        AircraftFunTestItemEntity existing = requireFunTestItemExists(id);
        if ("released".equals(existing.getReleaseState())) {
            throw new IllegalArgumentException("功能项已发布，不允许修改，请先撤回");
        }
        // 请求体未携带任何可更新字段（如 {}）：按「未传字段不更新」语义直接返回现有实体（幂等空操作），
        // 避免 MyBatis-Plus 对全 null 实体生成缺少 SET 子句的无效 SQL 导致 500
        if (hasNoUpdatableFields(item)) {
            return existing;
        }
        AircraftFunTestItemEntity update = new AircraftFunTestItemEntity();
        update.setId(id);
        update.setCode(item.getCode());
        update.setName(item.getName());
        update.setDescription(item.getDescription());
        update.setTestType(item.getTestType());
        update.setStageId(item.getStageId());
        update.setSafetyPrecautions(item.getSafetyPrecautions());
        update.setTestModel(item.getTestModel());
        update.setTestEnvironment(item.getTestEnvironment());
        update.setTestDuration(item.getTestDuration());
        update.setExperimentalResources(item.getExperimentalResources());
        update.setPersonnelRequirements(item.getPersonnelRequirements());
        update.setPreconditions(item.getPreconditions());
        update.setDistributionUnit(item.getDistributionUnit());
        update.setValidity(item.getValidity());
        update.setSecretLevel(item.getSecretLevel());
        update.setTemplateId(item.getTemplateId());
        funTestItemMapper.updateById(update);
        return funTestItemMapper.selectById(id);
    }

    /**
     * 删除功能项：已发布不允许删除；存在功能点时拒绝删除。
     */
    public void deleteFunTestItem(String id) {
        AircraftFunTestItemEntity existing = requireFunTestItemExists(id);
        if ("released".equals(existing.getReleaseState())) {
            throw new IllegalArgumentException("功能项已发布，不允许删除");
        }
        Long childCount = funTestPointDomainService.countByFunTestItem(id);
        if (childCount != null && childCount > 0) {
            throw new IllegalArgumentException("该功能项存在功能点，无法删除，请先删除功能点");
        }
        funTestItemMapper.deleteById(id);
    }

    /**
     * 发布功能项：校验实施单位非空后置为已发布并记录发布人与发布时间；
     * 同时级联发布其下所有未发布（draft）的功能点（记录同一发布人与时间）。
     */
    @Transactional
    public AircraftFunTestItemEntity releaseFunTestItem(String id, String releasedBy) {
        AircraftFunTestItemEntity existing = requireFunTestItemExists(id);
        if ("released".equals(existing.getReleaseState())) {
            throw new IllegalArgumentException("当前数据已发布，不能重复发布");
        }
        if (existing.getDistributionUnit() == null || existing.getDistributionUnit().isBlank()) {
            throw new IllegalArgumentException("功能项未选择实施单位不能发布！");
        }
        String operator = (releasedBy == null || releasedBy.isBlank()) ? null : releasedBy;
        LocalDateTime releasedAt = LocalDateTime.now();
        funTestItemMapper.update(null, new LambdaUpdateWrapper<AircraftFunTestItemEntity>()
                .eq(AircraftFunTestItemEntity::getId, id)
                .set(AircraftFunTestItemEntity::getReleaseState, "released")
                .set(AircraftFunTestItemEntity::getReleasedBy, operator)
                .set(AircraftFunTestItemEntity::getReleasedAt, releasedAt));
        // 级联发布其下功能点
        funTestPointDomainService.releaseDraftPointsByFunTestItem(id, operator, releasedAt);
        return funTestItemMapper.selectById(id);
    }

    /**
     * 撤回功能项：置回未发布并清空发布人与发布时间；
     * 同时级联撤回其下所有已发布（released）的功能点（清空发布人与发布时间），与发布级联对称。
     */
    @Transactional
    public AircraftFunTestItemEntity recallFunTestItem(String id) {
        AircraftFunTestItemEntity existing = requireFunTestItemExists(id);
        if (!"released".equals(existing.getReleaseState())) {
            throw new IllegalArgumentException("当前数据未发布，不能撤回");
        }
        funTestItemMapper.update(null, new LambdaUpdateWrapper<AircraftFunTestItemEntity>()
                .eq(AircraftFunTestItemEntity::getId, id)
                .set(AircraftFunTestItemEntity::getReleaseState, "draft")
                .set(AircraftFunTestItemEntity::getReleasedBy, null)
                .set(AircraftFunTestItemEntity::getReleasedAt, null));
        // 级联撤回其下已发布的功能点
        funTestPointDomainService.recallReleasedPointsByFunTestItem(id);
        return funTestItemMapper.selectById(id);
    }

    /**
     * 功能项排序：按提交值逐条更新 sindex；
     * 不校验序号重复与连续性、不限制发布状态。
     */
    @Transactional
    public void sortFunTestItems(SortRequest request) {
        List<SortRequest.SortItem> items = request == null ? null : request.items();
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("当前序号没有需要保存的数据！");
        }
        for (SortRequest.SortItem item : items) {
            if (item == null || item.sindex() == null || item.sindex() <= 0) {
                throw new IllegalArgumentException("序号有误，请填写大于0的数字！");
            }
        }
        for (SortRequest.SortItem item : items) {
            if (item.id() == null || item.id().isBlank()
                    || funTestItemMapper.selectById(item.id()) == null) {
                throw new IllegalArgumentException("功能项不存在");
            }
        }
        for (SortRequest.SortItem item : items) {
            funTestItemMapper.update(null, new LambdaUpdateWrapper<AircraftFunTestItemEntity>()
                    .eq(AircraftFunTestItemEntity::getId, item.id())
                    .set(AircraftFunTestItemEntity::getSindex, item.sindex()));
        }
    }

    /**
     * 判断更新请求体是否未携带任何可更新字段（可更新字段均为 null，如空请求体 {}）。
     */
    private boolean hasNoUpdatableFields(AircraftFunTestItemEntity item) {
        return item == null
                || (item.getCode() == null
                && item.getName() == null
                && item.getDescription() == null
                && item.getTestType() == null
                && item.getStageId() == null
                && item.getSafetyPrecautions() == null
                && item.getTestModel() == null
                && item.getTestEnvironment() == null
                && item.getTestDuration() == null
                && item.getExperimentalResources() == null
                && item.getPersonnelRequirements() == null
                && item.getPreconditions() == null
                && item.getDistributionUnit() == null
                && item.getValidity() == null
                && item.getSecretLevel() == null
                && item.getTemplateId() == null);
    }

    /**
     * 校验功能项存在，不存在抛出 IllegalArgumentException。
     */
    private AircraftFunTestItemEntity requireFunTestItemExists(String id) {
        AircraftFunTestItemEntity item = (id == null || id.isBlank()) ? null : funTestItemMapper.selectById(id);
        if (item == null) {
            throw new IllegalArgumentException("功能项不存在");
        }
        return item;
    }
}
