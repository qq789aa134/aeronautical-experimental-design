package com.aed.aircraft.service;

import com.aed.aircraft.client.FileCleanupClient;
import com.aed.aircraft.dto.SortRequest;
import com.aed.aircraft.entity.AircraftFunItemConstraintEntity;
import com.aed.aircraft.entity.AircraftFunItemConstraintFileEntity;
import com.aed.aircraft.entity.AircraftFunTestItemEntity;
import com.aed.aircraft.entity.AircraftFunTestPointEntity;
import com.aed.aircraft.mapper.AircraftFunItemConstraintFileMapper;
import com.aed.aircraft.mapper.AircraftFunItemConstraintMapper;
import com.aed.aircraft.mapper.AircraftFunTestItemMapper;
import com.aed.aircraft.mapper.AircraftFunTestPointMapper;
import com.aed.common.security.util.SecurityUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class AircraftFunTestPointDomainService {

    private final AircraftFunTestPointMapper funTestPointMapper;
    private final AircraftFunTestItemMapper funTestItemMapper;
    private final AircraftFunItemConstraintMapper constraintMapper;
    private final AircraftFunItemConstraintFileMapper constraintFileMapper;
    private final FileCleanupClient fileServiceClient;

    public AircraftFunTestPointDomainService(AircraftFunTestPointMapper funTestPointMapper,
                                             AircraftFunTestItemMapper funTestItemMapper,
                                             AircraftFunItemConstraintMapper constraintMapper,
                                             AircraftFunItemConstraintFileMapper constraintFileMapper,
                                             FileCleanupClient fileServiceClient) {
        this.funTestPointMapper = funTestPointMapper;
        this.funTestItemMapper = funTestItemMapper;
        this.constraintMapper = constraintMapper;
        this.constraintFileMapper = constraintFileMapper;
        this.fileServiceClient = fileServiceClient;
    }

    /**
     * 查询功能点列表，可按所属功能项、所属试验项、名称（模糊）与发布状态过滤。
     * 排序：sindex 升序（空值在前），其次 created_at 升序。
     */
    public List<AircraftFunTestPointEntity> listFunTestPoints(String funTestItemId, String testItemId, String name,
                                                              String releaseState) {
        LambdaQueryWrapper<AircraftFunTestPointEntity> wrapper = new LambdaQueryWrapper<>();
        if (funTestItemId != null && !funTestItemId.isBlank()) {
            wrapper.eq(AircraftFunTestPointEntity::getFunTestItemId, funTestItemId);
        }
        if (testItemId != null && !testItemId.isBlank()) {
            wrapper.eq(AircraftFunTestPointEntity::getTestItemId, testItemId);
        }
        if (name != null && !name.isBlank()) {
            wrapper.like(AircraftFunTestPointEntity::getName, name);
        }
        if (releaseState != null && !releaseState.isBlank()) {
            wrapper.eq(AircraftFunTestPointEntity::getReleaseState, releaseState);
        }
        wrapper.orderByAsc(AircraftFunTestPointEntity::getSindex)
                .orderByAsc(AircraftFunTestPointEntity::getCreatedAt);
        return funTestPointMapper.selectList(wrapper);
    }

    /**
     * 按 ID 查询功能点，不存在时抛出 IllegalArgumentException。
     */
    public AircraftFunTestPointEntity getFunTestPoint(String id) {
        return requireFunTestPointExists(id);
    }

    /**
     * 新建功能点：挂接到功能项，test_item_id 由所属功能项自动带出；
     * 初始值固定为 version='1.0'、release_state='draft'；不校验所属功能项发布状态。
     */
    public AircraftFunTestPointEntity createFunTestPoint(AircraftFunTestPointEntity point) {
        if (point.getFunTestItemId() == null || point.getFunTestItemId().isBlank()) {
            throw new IllegalArgumentException("所属功能项 ID 不能为空");
        }
        AircraftFunTestItemEntity funItem = funTestItemMapper.selectById(point.getFunTestItemId());
        if (funItem == null) {
            throw new IllegalArgumentException("所属功能项不存在");
        }
        if (point.getName() == null || point.getName().isBlank()) {
            throw new IllegalArgumentException("功能点名称不能为空");
        }
        // 主键由本系统生成；test_item_id 不接受前端传入；发布相关字段按初始值固定
        point.setId(null);
        point.setTestItemId(funItem.getTestItemId());
        point.setVersion("1.0");
        point.setReleaseState("draft");
        point.setSindex(null);
        point.setCreatedAt(null);
        point.setReleasedBy(null);
        point.setReleasedAt(null);
        funTestPointMapper.insert(point);
        return funTestPointMapper.selectById(point.getId());
    }

    /**
     * 按 ID 更新功能点：仅未发布（draft）可更新；
     * fun_test_item_id、test_item_id 不可变更；release_state、sindex、version 及创建/发布审计字段不接受更新（未传字段不更新）。
     */
    public AircraftFunTestPointEntity updateFunTestPoint(String id, AircraftFunTestPointEntity point) {
        AircraftFunTestPointEntity existing = requireFunTestPointExists(id);
        if ("released".equals(existing.getReleaseState())) {
            throw new IllegalArgumentException("功能点已发布，不允许修改，请先撤回");
        }
        // 请求体未携带任何可更新字段（如 {}）：按「未传字段不更新」语义直接返回现有实体（幂等空操作），
        // 避免 MyBatis-Plus 对全 null 实体生成缺少 SET 子句的无效 SQL 导致 500
        if (hasNoUpdatableFields(point)) {
            return existing;
        }
        AircraftFunTestPointEntity update = new AircraftFunTestPointEntity();
        update.setId(id);
        update.setCode(point.getCode());
        update.setName(point.getName());
        update.setTarget(point.getTarget());
        update.setContent(point.getContent());
        update.setNote(point.getNote());
        update.setDescription(point.getDescription());
        update.setBindValid(point.getBindValid());
        update.setSequences(point.getSequences());
        update.setDemandId(point.getDemandId());
        update.setValidity(point.getValidity());
        update.setSecretLevel(point.getSecretLevel());
        update.setPointId(point.getPointId());
        funTestPointMapper.updateById(update);
        return funTestPointMapper.selectById(id);
    }

    /**
     * 删除功能点：已发布不允许删除。
     */
    public void deleteFunTestPoint(String id) {
        AircraftFunTestPointEntity existing = requireFunTestPointExists(id);
        if ("released".equals(existing.getReleaseState())) {
            throw new IllegalArgumentException("功能点已发布，不允许删除");
        }
        funTestPointMapper.deleteById(id);
    }

    /**
     * 功能点排序：按提交值逐条更新 sindex；
     * 不校验序号重复与连续性、不限制发布状态。
     */
    @Transactional
    public void sortFunTestPoints(SortRequest request) {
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
                    || funTestPointMapper.selectById(item.id()) == null) {
                throw new IllegalArgumentException("功能点不存在");
            }
        }
        for (SortRequest.SortItem item : items) {
            funTestPointMapper.update(null, new LambdaUpdateWrapper<AircraftFunTestPointEntity>()
                    .eq(AircraftFunTestPointEntity::getId, item.id())
                    .set(AircraftFunTestPointEntity::getSindex, item.sindex()));
        }
    }

    /**
     * 独立发布功能点：置为已发布并记录发布人与发布时间。
     * 校验所属功能项必须已发布（旧系统文案：所选功能点所属功能项未发布，请先发布功能项！），
     * 用于「已发布功能项下新增功能点」的发布场景（与功能项发布级联互补）。
     */
    public AircraftFunTestPointEntity releaseFunTestPoint(String id, String releasedBy) {
        AircraftFunTestPointEntity existing = requireFunTestPointExists(id);
        if ("released".equals(existing.getReleaseState())) {
            throw new IllegalArgumentException("当前数据已发布，不能重复发布");
        }
        AircraftFunTestItemEntity funItem = funTestItemMapper.selectById(existing.getFunTestItemId());
        if (funItem == null || !"released".equals(funItem.getReleaseState())) {
            throw new IllegalArgumentException("所选功能点所属功能项未发布，请先发布功能项！");
        }
        String operator = (releasedBy == null || releasedBy.isBlank()) ? null : releasedBy;
        funTestPointMapper.update(null, new LambdaUpdateWrapper<AircraftFunTestPointEntity>()
                .eq(AircraftFunTestPointEntity::getId, id)
                .set(AircraftFunTestPointEntity::getReleaseState, "released")
                .set(AircraftFunTestPointEntity::getReleasedBy, operator)
                .set(AircraftFunTestPointEntity::getReleasedAt, LocalDateTime.now()));
        return funTestPointMapper.selectById(id);
    }

    /**
     * 撤回功能点：置回未发布并清空发布人与发布时间。
     */
    public AircraftFunTestPointEntity recallFunTestPoint(String id) {
        AircraftFunTestPointEntity existing = requireFunTestPointExists(id);
        if (!"released".equals(existing.getReleaseState())) {
            throw new IllegalArgumentException("当前数据未发布，不能撤回");
        }
        funTestPointMapper.update(null, new LambdaUpdateWrapper<AircraftFunTestPointEntity>()
                .eq(AircraftFunTestPointEntity::getId, id)
                .set(AircraftFunTestPointEntity::getReleaseState, "draft")
                .set(AircraftFunTestPointEntity::getReleasedBy, null)
                .set(AircraftFunTestPointEntity::getReleasedAt, null));
        return funTestPointMapper.selectById(id);
    }

    /**
     * 功能点复用：把源功能点复制到目标功能项下（test_item_id 由目标功能项自动带出），
     * 连同其约束条件（fun_point 模式）及约束条件的图片/附件文件一并复制（文件复制生成新 fileId）。
     * 旧系统 reuseFunPoint 等价迁移；新记录初始为 draft、sindex 为空、审计字段按新建处理。
     */
    @Transactional
    public AircraftFunTestPointEntity reuseFunTestPoint(String sourcePointId, String targetFunItemId) {
        AircraftFunTestPointEntity source = requireFunTestPointExists(sourcePointId);
        if (targetFunItemId == null || targetFunItemId.isBlank()) {
            throw new IllegalArgumentException("目标功能项 ID 不能为空");
        }
        AircraftFunTestItemEntity target = funTestItemMapper.selectById(targetFunItemId);
        if (target == null) {
            throw new IllegalArgumentException("目标功能项不存在");
        }

        // 1) 先复制源功能点约束条件的图片/附件文件（强依赖：失败则整体失败并补偿清理已复制文件）
        Map<String, String> copiedFileIds = copyConstraintFiles(sourcePointId);

        // 2) 复制功能点行：挂接键与状态字段按新建处理，其余业务字段从源功能点复制
        AircraftFunTestPointEntity copied = new AircraftFunTestPointEntity();
        copied.setFunTestItemId(targetFunItemId);
        copied.setTestItemId(target.getTestItemId());
        copied.setCode(source.getCode());
        copied.setName(source.getName());
        copied.setTarget(source.getTarget());
        copied.setContent(source.getContent());
        copied.setNote(source.getNote());
        copied.setBindValid(source.getBindValid());
        copied.setSequences(source.getSequences());
        copied.setDescription(source.getDescription());
        copied.setDemandId(source.getDemandId());
        copied.setValidity(source.getValidity());
        copied.setSecretLevel(source.getSecretLevel());
        copied.setPointId(source.getPointId());
        copied.setVersion("1.0");
        copied.setReleaseState("draft");
        copied.setSindex(null);
        copied.setCreatedBy(currentUserId());
        copied.setCreatedAt(null);
        copied.setReleasedBy(null);
        copied.setReleasedAt(null);
        funTestPointMapper.insert(copied);

        // 3) 复制约束条件行与文件子表行（文件引用指向新复制的 fileId）
        copyConstraints(sourcePointId, copied.getId(), copiedFileIds);

        return funTestPointMapper.selectById(copied.getId());
    }

    /**
     * 复制源功能点下全部约束条件文件，返回 旧fileId→新fileId 映射；失败时补偿清理已复制文件并抛出。
     */
    private Map<String, String> copyConstraintFiles(String sourcePointId) {
        List<AircraftFunItemConstraintEntity> constraints = constraintMapper.selectList(
                new LambdaQueryWrapper<AircraftFunItemConstraintEntity>()
                        .eq(AircraftFunItemConstraintEntity::getFunItemId, sourcePointId)
                        .eq(AircraftFunItemConstraintEntity::getFunItemType, "fun_point"));
        if (constraints.isEmpty()) {
            return Map.of();
        }
        List<String> constraintIds = constraints.stream().map(AircraftFunItemConstraintEntity::getId).toList();
        List<AircraftFunItemConstraintFileEntity> fileRows = constraintFileMapper.selectList(
                new LambdaQueryWrapper<AircraftFunItemConstraintFileEntity>()
                        .in(AircraftFunItemConstraintFileEntity::getConstraintId, constraintIds));
        Map<String, String> copiedFileIds = new HashMap<>();
        try {
            for (AircraftFunItemConstraintFileEntity row : fileRows) {
                if (!copiedFileIds.containsKey(row.getFileId())) {
                    copiedFileIds.put(row.getFileId(), fileServiceClient.copyFile(row.getFileId()));
                }
            }
        } catch (RuntimeException ex) {
            copiedFileIds.values().forEach(fileServiceClient::deleteFile);
            throw new IllegalArgumentException("功能点复用失败：约束条件文件复制失败", ex);
        }
        return copiedFileIds;
    }

    /**
     * 复制源功能点的约束条件与文件子表到新功能点下。
     */
    private void copyConstraints(String sourcePointId, String targetPointId, Map<String, String> copiedFileIds) {
        List<AircraftFunItemConstraintEntity> constraints = constraintMapper.selectList(
                new LambdaQueryWrapper<AircraftFunItemConstraintEntity>()
                        .eq(AircraftFunItemConstraintEntity::getFunItemId, sourcePointId)
                        .eq(AircraftFunItemConstraintEntity::getFunItemType, "fun_point"));
        String userId = currentUserId();
        for (AircraftFunItemConstraintEntity source : constraints) {
            AircraftFunItemConstraintEntity copied = new AircraftFunItemConstraintEntity();
            copied.setFunItemId(targetPointId);
            copied.setFunItemType("fun_point");
            copied.setSortNo(source.getSortNo());
            copied.setPictureName(source.getPictureName());
            copied.setPictureCode(source.getPictureCode());
            copied.setDeclaration(source.getDeclaration());
            copied.setConditionText(source.getConditionText());
            copied.setImportantDegree(source.getImportantDegree());
            copied.setCreatedBy(userId);
            copied.setCreatedAt(null);
            constraintMapper.insert(copied);
            List<AircraftFunItemConstraintFileEntity> fileRows = constraintFileMapper.selectList(
                    new LambdaQueryWrapper<AircraftFunItemConstraintFileEntity>()
                            .eq(AircraftFunItemConstraintFileEntity::getConstraintId, source.getId())
                            .orderByAsc(AircraftFunItemConstraintFileEntity::getSortNo));
            for (AircraftFunItemConstraintFileEntity row : fileRows) {
                String newFileId = copiedFileIds.get(row.getFileId());
                if (newFileId == null) {
                    continue;
                }
                AircraftFunItemConstraintFileEntity copiedFile = new AircraftFunItemConstraintFileEntity();
                copiedFile.setConstraintId(copied.getId());
                copiedFile.setFileId(newFileId);
                copiedFile.setFileType(row.getFileType());
                copiedFile.setSortNo(row.getSortNo());
                copiedFile.setCreatedAt(null);
                constraintFileMapper.insert(copiedFile);
            }
        }
    }

    /**
     * 统计某功能项下的功能点数量，供功能项删除前的子级校验使用。
     */
    public Long countByFunTestItem(String funTestItemId) {
        return funTestPointMapper.selectCount(new LambdaQueryWrapper<AircraftFunTestPointEntity>()
                .eq(AircraftFunTestPointEntity::getFunTestItemId, funTestItemId));
    }

    /**
     * 级联发布某功能项下所有未发布（draft）的功能点：置为已发布并记录同一发布人与发布时间；
     * 由功能项发布流程调用。
     */
    @Transactional
    public void releaseDraftPointsByFunTestItem(String funTestItemId, String releasedBy, LocalDateTime releasedAt) {
        funTestPointMapper.update(null, new LambdaUpdateWrapper<AircraftFunTestPointEntity>()
                .eq(AircraftFunTestPointEntity::getFunTestItemId, funTestItemId)
                .eq(AircraftFunTestPointEntity::getReleaseState, "draft")
                .set(AircraftFunTestPointEntity::getReleaseState, "released")
                .set(AircraftFunTestPointEntity::getReleasedBy, releasedBy)
                .set(AircraftFunTestPointEntity::getReleasedAt, releasedAt));
    }

    /**
     * 级联撤回某功能项下所有已发布（released）的功能点：置回未发布并清空发布人与发布时间；
     * 由功能项撤回流程调用，与 releaseDraftPointsByFunTestItem 对称（未发布的功能点不受影响）。
     */
    @Transactional
    public void recallReleasedPointsByFunTestItem(String funTestItemId) {
        funTestPointMapper.update(null, new LambdaUpdateWrapper<AircraftFunTestPointEntity>()
                .eq(AircraftFunTestPointEntity::getFunTestItemId, funTestItemId)
                .eq(AircraftFunTestPointEntity::getReleaseState, "released")
                .set(AircraftFunTestPointEntity::getReleaseState, "draft")
                .set(AircraftFunTestPointEntity::getReleasedBy, null)
                .set(AircraftFunTestPointEntity::getReleasedAt, null));
    }

    /**
     * 判断更新请求体是否未携带任何可更新字段（可更新字段均为 null，如空请求体 {}）。
     */
    private boolean hasNoUpdatableFields(AircraftFunTestPointEntity point) {
        return point == null
                || (point.getCode() == null
                && point.getName() == null
                && point.getTarget() == null
                && point.getContent() == null
                && point.getNote() == null
                && point.getDescription() == null
                && point.getBindValid() == null
                && point.getSequences() == null
                && point.getDemandId() == null
                && point.getValidity() == null
                && point.getSecretLevel() == null
                && point.getPointId() == null);
    }

    /**
     * 校验功能点存在，不存在抛出 IllegalArgumentException。
     */
    private AircraftFunTestPointEntity requireFunTestPointExists(String id) {
        AircraftFunTestPointEntity point = (id == null || id.isBlank()) ? null : funTestPointMapper.selectById(id);
        if (point == null) {
            throw new IllegalArgumentException("功能点不存在");
        }
        return point;
    }

    /**
     * 当前登录用户 ID，未认证时为 null。
     */
    private String currentUserId() {
        var user = SecurityUtils.getCurrentUser();
        return user == null ? null : user.userId();
    }
}
