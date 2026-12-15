package com.aed.aircraft.service;

import com.aed.aircraft.entity.AircraftModelPartEntity;
import com.aed.aircraft.entity.SysDictEntity;
import com.aed.aircraft.mapper.AircraftModelPartMapper;
import com.aed.aircraft.mapper.SysDictMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class SysDictDomainService {

    private final SysDictMapper dictMapper;
    private final AircraftModelPartMapper partMapper;

    public SysDictDomainService(SysDictMapper dictMapper, AircraftModelPartMapper partMapper) {
        this.dictMapper = dictMapper;
        this.partMapper = partMapper;
    }

    /**
     * 查询字典列表，按排序号升序。
     */
    public List<SysDictEntity> listDicts() {
        return dictMapper.selectList(new LambdaQueryWrapper<SysDictEntity>()
                .orderByAsc(SysDictEntity::getSortOrder)
                .orderByAsc(SysDictEntity::getCode));
    }

    /**
     * 按 ID 查询字典项。
     */
    public SysDictEntity getDict(String id) {
        return dictMapper.selectById(id);
    }

    /**
     * 新建字典项。
     */
    public SysDictEntity createDict(SysDictEntity dict) {
        dictMapper.insert(dict);
        return dictMapper.selectById(dict.getId());
    }

    /**
     * 按 ID 更新字典项。
     */
    public SysDictEntity updateDict(String id, SysDictEntity dict) {
        requireDictExists(id);
        dict.setId(id);
        dictMapper.updateById(dict);
        return dictMapper.selectById(id);
    }

    /**
     * 删除字典项；被结构部件引用时拒绝删除并返回原因。
     */
    public void deleteDict(String id) {
        requireDictExists(id);
        Long refCount = partMapper.selectCount(new LambdaQueryWrapper<AircraftModelPartEntity>()
                .eq(AircraftModelPartEntity::getPartType, id));
        if (refCount != null && refCount > 0) {
            throw new IllegalArgumentException("该字典项已被结构部件引用，无法删除");
        }
        dictMapper.deleteById(id);
    }

    /**
     * 校验字典项存在，不存在抛出 IllegalArgumentException。
     */
    private void requireDictExists(String id) {
        if (dictMapper.selectById(id) == null) {
            throw new IllegalArgumentException("字典项不存在");
        }
    }
}
