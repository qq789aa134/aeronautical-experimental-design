package com.aed.task.service;

import com.aed.task.entity.TaskEntity;
import com.aed.task.entity.TaskApprovalStepEntity;
import com.aed.task.mapper.TaskApprovalStepMapper;
import com.aed.task.mapper.TaskMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class TaskDomainService {
    private final TaskMapper taskMapper;
    private final TaskApprovalStepMapper taskApprovalStepMapper;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final RedissonClient redissonClient;

    public TaskDomainService(TaskMapper taskMapper,
                             TaskApprovalStepMapper taskApprovalStepMapper,
                             KafkaTemplate<String, String> kafkaTemplate,
                             RedissonClient redissonClient) {
        this.taskMapper = taskMapper;
        this.taskApprovalStepMapper = taskApprovalStepMapper;
        this.kafkaTemplate = kafkaTemplate;
        this.redissonClient = redissonClient;
    }

    public List<TaskEntity> listTasks() {
        return taskMapper.selectList(null);
    }

    public TaskEntity getTaskById(String id) {
        return taskMapper.selectById(id);
    }

    public TaskEntity createTask(TaskEntity task) {
        if (task.getTaskUid() == null || task.getTaskUid().isBlank()) {
            task.setTaskUid("task-" + UUID.randomUUID().toString().replace("-", ""));
        }
        if (task.getStatus() == null || task.getStatus().isBlank()) {
            task.setStatus("draft");
        }
        if (task.getCurrentStep() == null) {
            task.setCurrentStep(0);
        }
        taskMapper.insert(task);
        kafkaTemplate.send("task-created", task.getTaskUid());
        return task;
    }

    public TaskEntity submitTask(String id) {
        RLock lock = redissonClient.getLock("lock:task:submit:" + id);
        boolean acquired = false;
        try {
            acquired = lock.tryLock(0, 5, TimeUnit.SECONDS);
            if (!acquired) {
                return null;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }

        try {
            TaskEntity task = taskMapper.selectById(id);
            if (task == null) {
                return null;
            }
            task.setStatus("pending");
            taskMapper.updateById(task);
            createDefaultApprovalStepsIfAbsent(task);
            kafkaTemplate.send("task-submitted", task.getTaskUid());
            return task;
        } finally {
            if (acquired && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    public TaskEntity findByUid(String taskUid) {
        return taskMapper.selectOne(new LambdaQueryWrapper<TaskEntity>().eq(TaskEntity::getTaskUid, taskUid));
    }

    private void createDefaultApprovalStepsIfAbsent(TaskEntity task) {
        Long count = taskApprovalStepMapper.selectCount(new LambdaQueryWrapper<TaskApprovalStepEntity>()
                .eq(TaskApprovalStepEntity::getTaskId, task.getId()));
        if (count != null && count > 0) {
            return;
        }

        TaskApprovalStepEntity managerStep = new TaskApprovalStepEntity();
        managerStep.setStepUid("step-" + UUID.randomUUID().toString().replace("-", ""));
        managerStep.setTaskId(task.getId());
        managerStep.setStepOrder(1);
        managerStep.setStepName("Manager Approval");
        managerStep.setRole("manager");
        managerStep.setStatus("pending");
        taskApprovalStepMapper.insert(managerStep);

        TaskApprovalStepEntity inspectorStep = new TaskApprovalStepEntity();
        inspectorStep.setStepUid("step-" + UUID.randomUUID().toString().replace("-", ""));
        inspectorStep.setTaskId(task.getId());
        inspectorStep.setStepOrder(2);
        inspectorStep.setStepName("Inspector Approval");
        inspectorStep.setRole("inspector");
        inspectorStep.setStatus("pending");
        taskApprovalStepMapper.insert(inspectorStep);
    }
}
