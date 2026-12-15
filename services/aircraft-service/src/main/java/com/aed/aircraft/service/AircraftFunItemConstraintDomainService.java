package com.aed.aircraft.service;

import com.aed.aircraft.client.FileCleanupClient;
import com.aed.aircraft.dto.AircraftConstraintFileItem;
import com.aed.aircraft.dto.AircraftFunItemConstraintDetail;
import com.aed.aircraft.dto.AircraftFunItemConstraintSaveRequest;
import com.aed.aircraft.entity.AircraftFileInfoEntity;
import com.aed.aircraft.entity.AircraftFunItemConstraintEntity;
import com.aed.aircraft.entity.AircraftFunItemConstraintFileEntity;
import com.aed.aircraft.mapper.AircraftFileInfoMapper;
import com.aed.aircraft.mapper.AircraftFunItemConstraintFileMapper;
import com.aed.aircraft.mapper.AircraftFunItemConstraintMapper;
import com.aed.common.security.util.SecurityUtils;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 功能项约束条件（试验要求）域服务：列表查询、新增、编辑、删除。
 * 图片/附件经文件子表独立存储；删除后同关联对象下剩余记录按 sortNo 重排为 1..n。
 */
@Service
public class AircraftFunItemConstraintDomainService {

    /** 关联对象类型合法值。 */
    private static final Set<String> FUN_ITEM_TYPES = Set.of("fun_item", "fun_point");
    /** 重要程度合法值。 */
    private static final Set<String> IMPORTANT_DEGREES = Set.of("1", "2", "3");
    /** 试验要求描述上限（字）。 */
    private static final int MAX_DECLARATION_LENGTH = 1500;

    private final AircraftFunItemConstraintMapper constraintMapper;
    private final AircraftFunItemConstraintFileMapper constraintFileMapper;
    private final AircraftFileInfoMapper fileInfoMapper;
    private final FileCleanupClient fileCleanupClient;

    public AircraftFunItemConstraintDomainService(AircraftFunItemConstraintMapper constraintMapper,
                                                  AircraftFunItemConstraintFileMapper constraintFileMapper,
                                                  AircraftFileInfoMapper fileInfoMapper,
                                                  FileCleanupClient fileCleanupClient) {
        this.constraintMapper = constraintMapper;
        this.constraintFileMapper = constraintFileMapper;
        this.fileInfoMapper = fileInfoMapper;
        this.fileCleanupClient = fileCleanupClient;
    }

    /**
     * 查询某功能项/功能点下的全部约束条件，按 sortNo 升序。
     * 每条含 images/attachments 文件引用数组；文件元数据缺失时跳过对应引用行。
     *
     * @param funItemId   功能项/功能点 ID
     * @param funItemType 关联对象类型：fun_item / fun_point
     * @return 约束条件列表
     */
    public List<AircraftFunItemConstraintDetail> listConstraints(String funItemId, String funItemType) {
        requireValidFunItem(funItemId, funItemType);
        List<AircraftFunItemConstraintEntity> entities = constraintMapper.selectList(
                new LambdaQueryWrapper<AircraftFunItemConstraintEntity>()
                        .eq(AircraftFunItemConstraintEntity::getFunItemId, funItemId)
                        .eq(AircraftFunItemConstraintEntity::getFunItemType, funItemType)
                        .orderByAsc(AircraftFunItemConstraintEntity::getSortNo)
                        .orderByAsc(AircraftFunItemConstraintEntity::getCreatedAt));
        return buildDetails(entities);
    }

    /**
     * 新增约束条件：sortNo 缺省时取该关联对象下 max(sortNo)+1；
     * 主表保存后按数组顺序写入文件子表（image/attachment）。
     *
     * @param request 保存请求
     * @return 保存后的约束条件详情
     */
    public AircraftFunItemConstraintDetail createConstraint(AircraftFunItemConstraintSaveRequest request) {
        validateRequest(request);
        String userId = currentUserId();
        AircraftFunItemConstraintEntity entity = new AircraftFunItemConstraintEntity();
        entity.setFunItemId(request.getFunItemId());
        entity.setFunItemType(request.getFunItemType());
        entity.setSortNo(request.getSortNo() == null
                ? nextSortNo(request.getFunItemId(), request.getFunItemType())
                : request.getSortNo());
        entity.setPictureName(request.getPictureName());
        entity.setPictureCode(request.getPictureCode());
        entity.setDeclaration(request.getDeclaration());
        entity.setConditionText(request.getConditionText());
        entity.setImportantDegree(request.getImportantDegree());
        entity.setCreatedBy(userId);
        entity.setCreatedAt(null);
        constraintMapper.insert(entity);
        insertFiles(entity.getId(), request);
        return getConstraintDetail(entity.getId());
    }

    /**
     * 编辑约束条件：支持修改全部字段（含 sortNo）；图片/附件按提交数组全量覆盖文件子表（先删后插）。
     *
     * @param id      约束条件 ID
     * @param request 保存请求
     * @return 更新后的约束条件详情
     */
    @Transactional
    public AircraftFunItemConstraintDetail updateConstraint(String id, AircraftFunItemConstraintSaveRequest request) {
        requireConstraintExists(id);
        validateRequest(request);
        AircraftFunItemConstraintEntity update = new AircraftFunItemConstraintEntity();
        update.setId(id);
        update.setFunItemId(request.getFunItemId());
        update.setFunItemType(request.getFunItemType());
        update.setSortNo(request.getSortNo());
        update.setPictureName(request.getPictureName());
        update.setPictureCode(request.getPictureCode());
        update.setDeclaration(request.getDeclaration());
        update.setConditionText(request.getConditionText());
        update.setImportantDegree(request.getImportantDegree());
        update.setUpdatedBy(currentUserId());
        update.setUpdatedAt(LocalDateTime.now());
        constraintMapper.updateById(update);
        // 文件子表全量覆盖：先删后插
        constraintFileMapper.delete(new LambdaQueryWrapper<AircraftFunItemConstraintFileEntity>()
                .eq(AircraftFunItemConstraintFileEntity::getConstraintId, id));
        insertFiles(id, request);
        return getConstraintDetail(id);
    }

    /**
     * 删除约束条件：删除主表 + 级联删除文件子表；同关联对象下剩余记录按 sortNo 升序重排为 1..n；
     * 事务提交后通过文件删除接口清理子表引用的文件实体（清理失败不影响主流程，仅告警日志）。
     *
     * @param id 约束条件 ID
     */
    @Transactional
    public void deleteConstraint(String id) {
        AircraftFunItemConstraintEntity existing = requireConstraintExists(id);
        List<String> fileIds = constraintFileMapper.selectList(
                        new LambdaQueryWrapper<AircraftFunItemConstraintFileEntity>()
                                .eq(AircraftFunItemConstraintFileEntity::getConstraintId, id))
                .stream().map(AircraftFunItemConstraintFileEntity::getFileId).toList();
        constraintFileMapper.delete(new LambdaQueryWrapper<AircraftFunItemConstraintFileEntity>()
                .eq(AircraftFunItemConstraintFileEntity::getConstraintId, id));
        constraintMapper.deleteById(id);
        reindexSiblings(existing.getFunItemId(), existing.getFunItemType());
        if (!fileIds.isEmpty()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    fileIds.forEach(fileCleanupClient::deleteFile);
                }
            });
        }
    }

    /**
     * 按 ID 查询约束条件详情（含 images/attachments）。
     */
    public AircraftFunItemConstraintDetail getConstraintDetail(String id) {
        return buildDetails(List.of(requireConstraintExists(id))).get(0);
    }

    /**
     * 校验保存请求：关联对象、描述长度、重要程度、序号与文件 ID 存在性。
     * TODO 需人工确认：关联对象（功能项/功能点）存在性校验未做；sortNo 重复不拦截。
     */
    private void validateRequest(AircraftFunItemConstraintSaveRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("请求体不能为空");
        }
        requireValidFunItem(request.getFunItemId(), request.getFunItemType());
        if (request.getDeclaration() != null
                && request.getDeclaration().codePointCount(0, request.getDeclaration().length()) > MAX_DECLARATION_LENGTH) {
            throw new IllegalArgumentException("试验要求描述不能超过" + MAX_DECLARATION_LENGTH + "字");
        }
        if (request.getImportantDegree() != null && !IMPORTANT_DEGREES.contains(request.getImportantDegree())) {
            throw new IllegalArgumentException("重要程度只能为1/2/3");
        }
        if (request.getSortNo() != null && request.getSortNo() <= 0) {
            throw new IllegalArgumentException("序号有误，请填写大于0的数字！");
        }
        // 提交的 fileId 必须已存在于 file_info（上传接口先返回 fileId，再随表单提交）
        Set<String> fileIds = new LinkedHashSet<>();
        if (request.getImageFileIds() != null) {
            fileIds.addAll(request.getImageFileIds());
        }
        if (request.getAttachmentFileIds() != null) {
            fileIds.addAll(request.getAttachmentFileIds());
        }
        if (!fileIds.isEmpty()) {
            Map<String, AircraftFileInfoEntity> existingFiles = fileInfoMapper.selectBatchIds(fileIds)
                    .stream().collect(Collectors.toMap(AircraftFileInfoEntity::getId, Function.identity()));
            for (String fileId : fileIds) {
                if (!existingFiles.containsKey(fileId)) {
                    throw new IllegalArgumentException("文件不存在或已被删除: " + fileId);
                }
            }
        }
    }

    /**
     * 校验关联对象参数：funItemId 必填，funItemType 合法。
     */
    private void requireValidFunItem(String funItemId, String funItemType) {
        if (funItemId == null || funItemId.isBlank()) {
            throw new IllegalArgumentException("关联功能项/功能点 ID 不能为空");
        }
        if (funItemType == null || !FUN_ITEM_TYPES.contains(funItemType)) {
            throw new IllegalArgumentException("关联对象类型不正确");
        }
    }

    /**
     * 计算新增记录序号：同关联对象下 max(sortNo)+1，无记录时为 1。
     */
    private int nextSortNo(String funItemId, String funItemType) {
        List<AircraftFunItemConstraintEntity> top = constraintMapper.selectList(
                new LambdaQueryWrapper<AircraftFunItemConstraintEntity>()
                        .eq(AircraftFunItemConstraintEntity::getFunItemId, funItemId)
                        .eq(AircraftFunItemConstraintEntity::getFunItemType, funItemType)
                        .orderByDesc(AircraftFunItemConstraintEntity::getSortNo)
                        .last("LIMIT 1"));
        if (top.isEmpty() || top.get(0).getSortNo() == null) {
            return 1;
        }
        return top.get(0).getSortNo() + 1;
    }

    /**
     * 同关联对象下剩余记录按 sortNo 升序重排为 1..n。
     */
    private void reindexSiblings(String funItemId, String funItemType) {
        List<AircraftFunItemConstraintEntity> siblings = constraintMapper.selectList(
                new LambdaQueryWrapper<AircraftFunItemConstraintEntity>()
                        .eq(AircraftFunItemConstraintEntity::getFunItemId, funItemId)
                        .eq(AircraftFunItemConstraintEntity::getFunItemType, funItemType)
                        .orderByAsc(AircraftFunItemConstraintEntity::getSortNo)
                        .orderByAsc(AircraftFunItemConstraintEntity::getCreatedAt));
        int sortNo = 1;
        for (AircraftFunItemConstraintEntity sibling : siblings) {
            constraintMapper.update(null, new LambdaUpdateWrapper<AircraftFunItemConstraintEntity>()
                    .eq(AircraftFunItemConstraintEntity::getId, sibling.getId())
                    .set(AircraftFunItemConstraintEntity::getSortNo, sortNo++));
        }
    }

    /**
     * 按数组顺序写入文件子表：images→file_type=image，attachments→file_type=attachment，sort_no 按数组下标。
     */
    private void insertFiles(String constraintId, AircraftFunItemConstraintSaveRequest request) {
        insertFileRows(constraintId, "image", request.getImageFileIds());
        insertFileRows(constraintId, "attachment", request.getAttachmentFileIds());
    }

    private void insertFileRows(String constraintId, String fileType, List<String> fileIds) {
        if (fileIds == null || fileIds.isEmpty()) {
            return;
        }
        int sortNo = 0;
        for (String fileId : fileIds) {
            AircraftFunItemConstraintFileEntity file = new AircraftFunItemConstraintFileEntity();
            file.setConstraintId(constraintId);
            file.setFileId(fileId);
            file.setFileType(fileType);
            file.setSortNo(sortNo++);
            file.setCreatedAt(null);
            constraintFileMapper.insert(file);
        }
    }

    /**
     * 组装约束条件详情列表：主表字段 + images/attachments 文件引用（各按 sortNo 升序）。
     */
    private List<AircraftFunItemConstraintDetail> buildDetails(List<AircraftFunItemConstraintEntity> entities) {
        if (entities.isEmpty()) {
            return List.of();
        }
        Map<String, AircraftFunItemConstraintDetail> detailMap = new LinkedHashMap<>();
        for (AircraftFunItemConstraintEntity entity : entities) {
            AircraftFunItemConstraintDetail detail = new AircraftFunItemConstraintDetail();
            detail.setId(entity.getId());
            detail.setFunItemId(entity.getFunItemId());
            detail.setFunItemType(entity.getFunItemType());
            detail.setSortNo(entity.getSortNo());
            detail.setPictureName(entity.getPictureName());
            detail.setPictureCode(entity.getPictureCode());
            detail.setDeclaration(entity.getDeclaration());
            detail.setConditionText(entity.getConditionText());
            detail.setImportantDegree(entity.getImportantDegree());
            detail.setImages(new ArrayList<>());
            detail.setAttachments(new ArrayList<>());
            detailMap.put(entity.getId(), detail);
        }
        List<AircraftFunItemConstraintFileEntity> files = constraintFileMapper.selectList(
                new LambdaQueryWrapper<AircraftFunItemConstraintFileEntity>()
                        .in(AircraftFunItemConstraintFileEntity::getConstraintId, detailMap.keySet())
                        .orderByAsc(AircraftFunItemConstraintFileEntity::getSortNo));
        if (files.isEmpty()) {
            return List.copyOf(detailMap.values());
        }
        Set<String> fileIds = files.stream()
                .map(AircraftFunItemConstraintFileEntity::getFileId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Map<String, AircraftFileInfoEntity> fileMetaMap = fileInfoMapper.selectBatchIds(fileIds)
                .stream().collect(Collectors.toMap(AircraftFileInfoEntity::getId, Function.identity()));
        for (AircraftFunItemConstraintFileEntity file : files) {
            AircraftFileInfoEntity meta = fileMetaMap.get(file.getFileId());
            if (meta == null) {
                continue;
            }
            AircraftFunItemConstraintDetail detail = detailMap.get(file.getConstraintId());
            if (detail == null) {
                continue;
            }
            AircraftConstraintFileItem item = new AircraftConstraintFileItem();
            item.setFileId(meta.getId());
            item.setOriginalName(meta.getOriginalName());
            item.setPreviewUrl("/file/preview/" + meta.getId());
            if ("image".equals(file.getFileType())) {
                detail.getImages().add(item);
            } else {
                detail.getAttachments().add(item);
            }
        }
        return List.copyOf(detailMap.values());
    }

    /**
     * 校验约束条件存在，不存在抛出 IllegalArgumentException。
     */
    private AircraftFunItemConstraintEntity requireConstraintExists(String id) {
        AircraftFunItemConstraintEntity entity = (id == null || id.isBlank()) ? null : constraintMapper.selectById(id);
        if (entity == null) {
            throw new IllegalArgumentException("约束条件不存在");
        }
        return entity;
    }

    /**
     * 当前登录用户 ID，未认证时为 null。
     */
    private String currentUserId() {
        var user = SecurityUtils.getCurrentUser();
        return user == null ? null : user.userId();
    }
}
