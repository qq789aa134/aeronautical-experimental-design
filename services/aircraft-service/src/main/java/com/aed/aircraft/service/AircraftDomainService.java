package com.aed.aircraft.service;

import com.aed.aircraft.entity.AircraftModelEntity;
import com.aed.aircraft.entity.AircraftModelUserEntity;
import com.aed.aircraft.entity.AircraftSpecificationEntity;
import com.aed.aircraft.entity.SubStructureEntity;
import com.aed.aircraft.mapper.AircraftMapper;
import com.aed.aircraft.mapper.AircraftModelUserMapper;
import com.aed.aircraft.mapper.AircraftSpecificationMapper;
import com.aed.aircraft.mapper.SubStructureMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class AircraftDomainService {

    private final AircraftMapper aircraftMapper;
    private final AircraftSpecificationMapper specificationMapper;
    private final SubStructureMapper subStructureMapper;
    private final AircraftModelUserMapper aircraftModelUserMapper;

    public AircraftDomainService(AircraftMapper aircraftMapper,
                                 AircraftSpecificationMapper specificationMapper,
                                 SubStructureMapper subStructureMapper,
                                 AircraftModelUserMapper aircraftModelUserMapper) {
        this.aircraftMapper = aircraftMapper;
        this.specificationMapper = specificationMapper;
        this.subStructureMapper = subStructureMapper;
        this.aircraftModelUserMapper = aircraftModelUserMapper;
    }

    public List<AircraftModelEntity> listModels() {
        return aircraftMapper.selectList(null);
    }

    public AircraftModelEntity createModel(AircraftModelEntity model) {
        aircraftMapper.insert(model);
        return model;
    }

    public AircraftModelEntity updateModel(String id, AircraftModelEntity model) {
        AircraftModelEntity existing = aircraftMapper.selectById(id);
        if (existing == null) {
            return null;
        }
        model.setId(id);
        aircraftMapper.updateById(model);
        return aircraftMapper.selectById(id);
    }

    /**
     * 删除机型。
     *
     * <p>删除前校验机型与用户的授权关系：若存在关联数据，则拒绝删除并抛出携带原因的
     * {@link IllegalArgumentException}，由控制层返回给前端。</p>
     *
     * @param id 机型 ID
     */
    public void deleteModel(String id) {
        requireModelExists(id);
        Long relationCount = aircraftModelUserMapper.selectCount(
                new LambdaQueryWrapper<AircraftModelUserEntity>()
                        .eq(AircraftModelUserEntity::getModelId, id));
        if (relationCount != null && relationCount > 0) {
            throw new IllegalArgumentException("该机型存在授权用户关系，无法删除，请先移除关联用户");
        }
        aircraftMapper.deleteById(id);
    }

    public AircraftSpecificationEntity getSpecificationByModelId(String modelId) {
        return specificationMapper.selectOne(new LambdaQueryWrapper<AircraftSpecificationEntity>()
                .eq(AircraftSpecificationEntity::getModelId, modelId));
    }

    public List<SubStructureEntity> listStructuresByModelId(String modelId) {
        return subStructureMapper.selectList(new LambdaQueryWrapper<SubStructureEntity>()
                .eq(SubStructureEntity::getModelId, modelId));
    }

    /**
     * 查询某机型已授权的用户映射列表。
     *
     * @param modelId 机型 ID
     * @return 授权关系列表（仅含映射行，不含用户信息）
     */
    public List<AircraftModelUserEntity> listAuthorizedUsers(String modelId) {
        requireModelExists(modelId);
        return aircraftModelUserMapper.selectList(new LambdaQueryWrapper<AircraftModelUserEntity>()
                .eq(AircraftModelUserEntity::getModelId, modelId));
    }

    /**
     * 批量给某机型添加授权用户（幂等：已授权的用户跳过）。
     *
     * @param modelId 机型 ID
     * @param userIds 用户 ID 列表
     * @return 本次新增（或已存在）的授权关系列表
     */
    public List<AircraftModelUserEntity> addAuthorizedUsers(String modelId, List<String> userIds) {
        requireModelExists(modelId);
        if (userIds == null || userIds.isEmpty()) {
            throw new IllegalArgumentException("userIds 不能为空");
        }
        List<AircraftModelUserEntity> result = new ArrayList<>();
        for (String userId : userIds) {
            if (userId == null || userId.isBlank()) {
                continue;
            }
            AircraftModelUserEntity existing = aircraftModelUserMapper.selectOne(
                    new LambdaQueryWrapper<AircraftModelUserEntity>()
                            .eq(AircraftModelUserEntity::getModelId, modelId)
                            .eq(AircraftModelUserEntity::getUserId, userId));
            if (existing != null) {
                result.add(existing);
                continue;
            }
            AircraftModelUserEntity mapping = new AircraftModelUserEntity();
            mapping.setModelId(modelId);
            mapping.setUserId(userId);
            aircraftModelUserMapper.insert(mapping);
            result.add(mapping);
        }
        return result;
    }

    /**
     * 批量移除某机型的授权用户（幂等：不存在的映射忽略）。
     *
     * @param modelId 机型 ID
     * @param userIds 用户 ID 列表
     */
    public void removeAuthorizedUsers(String modelId, List<String> userIds) {
        requireModelExists(modelId);
        if (userIds == null || userIds.isEmpty()) {
            throw new IllegalArgumentException("userIds 不能为空");
        }
        for (String userId : userIds) {
            if (userId == null || userId.isBlank()) {
                continue;
            }
            aircraftModelUserMapper.delete(new LambdaQueryWrapper<AircraftModelUserEntity>()
                    .eq(AircraftModelUserEntity::getModelId, modelId)
                    .eq(AircraftModelUserEntity::getUserId, userId));
        }
    }

    /**
     * 校验机型是否存在，不存在抛出 IllegalArgumentException。
     *
     * @param modelId 机型 ID
     */
    private void requireModelExists(String modelId) {
        if (aircraftMapper.selectById(modelId) == null) {
            throw new IllegalArgumentException("机型不存在");
        }
    }
}
