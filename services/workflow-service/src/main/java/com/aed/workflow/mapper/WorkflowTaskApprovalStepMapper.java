package com.aed.workflow.mapper;

import com.aed.workflow.entity.TaskApprovalStepEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface WorkflowTaskApprovalStepMapper extends BaseMapper<TaskApprovalStepEntity> {
}
