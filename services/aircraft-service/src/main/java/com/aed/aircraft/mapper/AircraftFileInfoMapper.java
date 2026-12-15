package com.aed.aircraft.mapper;

import com.aed.aircraft.entity.AircraftFileInfoEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 文件元数据只读查询（sys_file_info 表）。
 * 仅用于约束条件列表组装 originalName；文件写操作由 base-service 文件域负责，本服务不得写入。
 */
@Mapper
public interface AircraftFileInfoMapper extends BaseMapper<AircraftFileInfoEntity> {
}
