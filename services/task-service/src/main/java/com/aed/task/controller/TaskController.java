package com.aed.task.controller;

import com.aed.common.web.ApiResponse;
import com.aed.task.entity.TaskEntity;
import com.aed.task.service.TaskDomainService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/tasks")
public class TaskController {

    private final TaskDomainService taskDomainService;

    public TaskController(TaskDomainService taskDomainService) {
        this.taskDomainService = taskDomainService;
    }

    /**
     * 查询任务列表（task:query）。
     */
    @PreAuthorize("hasAuthority('task:query')")
    @GetMapping
    public ApiResponse<List<TaskEntity>> list() {
        return ApiResponse.ok(taskDomainService.listTasks());
    }

    /**
     * 按 ID 查询任务详情（task:query）。
     */
    @PreAuthorize("hasAuthority('task:query')")
    @GetMapping("/{id}")
    public ApiResponse<TaskEntity> detail(@PathVariable String id) {
        return ApiResponse.ok(taskDomainService.getTaskById(id));
    }

    /**
     * 新建任务（task:add）。
     */
    @PreAuthorize("hasAuthority('task:add')")
    @PostMapping
    public ApiResponse<TaskEntity> create(@RequestBody TaskEntity task) {
        return ApiResponse.ok(taskDomainService.createTask(task));
    }

    /**
     * 提交任务进入审批（task:submit）。
     */
    @PreAuthorize("hasAuthority('task:submit')")
    @PostMapping("/{id}/submit")
    public ApiResponse<TaskEntity> submit(@PathVariable String id) {
        return ApiResponse.ok(taskDomainService.submitTask(id));
    }
}
