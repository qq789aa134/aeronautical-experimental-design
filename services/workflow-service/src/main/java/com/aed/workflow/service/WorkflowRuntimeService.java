package com.aed.workflow.service;

import com.aed.common.core.workflow.approvalworkflow.ApprovalAction;
import com.aed.common.core.workflow.approvalworkflow.ApprovalActionEvent;
import com.aed.common.core.workflow.approvalworkflow.WorkflowStatus;
import com.aed.common.security.model.CurrentUser;
import com.aed.common.security.util.SecurityUtils;
import com.aed.workflow.dto.WorkflowRuntimeInstanceView;
import com.aed.workflow.dto.WorkflowRuntimePageResult;
import com.aed.workflow.dto.WorkflowRuntimeStartRequest;
import com.aed.workflow.dto.WorkflowRuntimeTaskView;
import com.aed.workflow.entity.WfProcessModelEntity;
import com.aed.workflow.entity.WfProcessModelVersionEntity;
import com.aed.workflow.mapper.WfProcessModelMapper;
import com.aed.workflow.mapper.WfProcessModelVersionMapper;
import com.aed.workflow.mapper.WorkflowDesignUserMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.flowable.common.engine.api.FlowableException;
import org.flowable.engine.HistoryService;
import org.flowable.engine.IdentityService;
import org.flowable.engine.RepositoryService;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.TaskService;
import org.flowable.engine.history.HistoricProcessInstance;
import org.flowable.engine.history.HistoricProcessInstanceQuery;
import org.flowable.variable.api.history.HistoricVariableInstance;
import org.flowable.engine.repository.ProcessDefinition;
import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.engine.runtime.ProcessInstanceBuilder;
import org.flowable.engine.runtime.ProcessInstanceQuery;
import org.flowable.task.api.Task;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 已发布流程的运行时：开启实例、查询、同意、拒绝、强制结束。
 * 实例和任务只通过 Flowable 的运行时与历史接口读写，不手写引擎表。
 * {@code wf_process_model} 只用于确认流程已发布，并取出生效版本的引擎定义 ID。
 *
 * <p>同意写入流程变量 {@code outcome=agree}，拒绝写入 {@code outcome=reject}，然后办结当前用户任务，流程按图继续。
 * 结束调用 {@code deleteProcessInstance}，不走图。
 * 办理人未指定时，办理前把 assignee 写成当前用户。候选组本次不解析。
 */
@Service
public class WorkflowRuntimeService {

    private static final Logger log = LoggerFactory.getLogger(WorkflowRuntimeService.class);

    static final String RUNNING = "running";
    static final String FINISHED = "finished";
    static final String ALL = "all";
    static final String PUBLISHED = "published";
    static final String SUSPENDED = "suspended";
    static final String OUTCOME_AGREE = "agree";
    static final String OUTCOME_REJECT = "reject";
    static final String DEPLOY_AUTHORITY = "workflow:deploy";

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_BUSINESS_KEY = 255;
    private static final int MAX_TITLE = 200;
    private static final int MAX_TEXT = 500;
    private static final Pattern PROCESS_KEY = Pattern.compile("^[A-Za-z_][A-Za-z0-9_-]{0,63}$");

    private final WfProcessModelMapper modelMapper;
    private final WfProcessModelVersionMapper versionMapper;
    private final WorkflowDesignUserMapper userMapper;
    private final RepositoryService repositoryService;
    private final RuntimeService runtimeService;
    private final TaskService taskService;
    private final HistoryService historyService;
    private final IdentityService identityService;
    private final ApplicationEventPublisher applicationEventPublisher;

    public WorkflowRuntimeService(WfProcessModelMapper modelMapper,
                                  WfProcessModelVersionMapper versionMapper,
                                  WorkflowDesignUserMapper userMapper,
                                  RepositoryService repositoryService,
                                  RuntimeService runtimeService,
                                  TaskService taskService,
                                  HistoryService historyService,
                                  IdentityService identityService,
                                  ApplicationEventPublisher applicationEventPublisher) {
        this.modelMapper = modelMapper;
        this.versionMapper = versionMapper;
        this.userMapper = userMapper;
        this.repositoryService = repositoryService;
        this.runtimeService = runtimeService;
        this.taskService = taskService;
        this.historyService = historyService;
        this.identityService = identityService;
        this.applicationEventPublisher = applicationEventPublisher;
    }

    /**
     * 按已发布流程的生效版本启动实例。草稿和停用不能开启。
     * title 写入实例名称，发起人写入引擎的 start user。
     */
    @Transactional
    public WorkflowRuntimeInstanceView start(WorkflowRuntimeStartRequest request) {
        return startWithInitiator(request, requireUserId(), false);
    }

    /**
     * 通道消费启动入口：不依赖 HTTP 登录态，发起人取消息中的发布人。
     * 同一 processKey + businessKey 已有在途实例时直接返回该实例，保证重复投递幂等。
     */
    @Transactional
    public WorkflowRuntimeInstanceView startFromChannel(WorkflowRuntimeStartRequest request, String initiatorUserId) {
        String userId = (initiatorUserId == null || initiatorUserId.isBlank()) ? "system" : initiatorUserId.trim();
        return startWithInitiator(request, userId, true);
    }

    /**
     * 开启流程的共用实现。idempotent 为 true 时，已有在途实例则不再新开。
     */
    private WorkflowRuntimeInstanceView startWithInitiator(WorkflowRuntimeStartRequest request, String userId,
                                                           boolean idempotent) {
        if (request == null) {
            throw new WorkflowRuntimeException("请求体不能为空");
        }
        String processKey = normalizeProcessKey(request.getProcessKey());
        String businessKey = normalizeBusinessKey(request.getBusinessKey());
        String title = normalizeTitle(request.getTitle());
        WfProcessModelEntity model = modelMapper.selectOne(new LambdaQueryWrapper<WfProcessModelEntity>()
                .eq(WfProcessModelEntity::getProcessKey, processKey));
        if (model == null) {
            throw new WorkflowRuntimeException("流程定义不存在");
        }
        if (SUSPENDED.equals(model.getStatus())) {
            throw new WorkflowRuntimeException("流程已停用，不能开启");
        }
        if (!PUBLISHED.equals(model.getStatus())) {
            throw new WorkflowRuntimeException("流程尚未发布，不能开启");
        }
        if (model.getActiveVersionId() == null || model.getActiveVersionId().isBlank()) {
            throw new WorkflowRuntimeException("流程尚未部署到引擎，不能开启");
        }
        WfProcessModelVersionEntity version = versionMapper.selectById(model.getActiveVersionId());
        if (version == null || version.getEngineDefinitionId() == null || version.getEngineDefinitionId().isBlank()) {
            throw new WorkflowRuntimeException("流程尚未部署到引擎，不能开启");
        }
        ProcessDefinition definition = repositoryService.createProcessDefinitionQuery()
                .processDefinitionId(version.getEngineDefinitionId())
                .singleResult();
        if (definition == null) {
            throw new WorkflowRuntimeException("流程尚未部署到引擎，不能开启");
        }
        if (idempotent && businessKey != null) {
            List<ProcessInstance> running = runtimeService.createProcessInstanceQuery()
                    .processDefinitionKey(processKey)
                    .processInstanceBusinessKey(businessKey)
                    .list();
            if (running != null && !running.isEmpty()) {
                log.info("通道启动流程幂等跳过 processKey={} businessKey={} instanceId={}",
                        processKey, businessKey, running.get(0).getId());
                return get(running.get(0).getId());
            }
        }
        Map<String, Object> variables = normalizeVariables(request.getVariables());
        variables.put("initiator", userId);
        if (title != null) {
            variables.put("title", title);
        }
        ProcessInstanceBuilder builder = runtimeService.createProcessInstanceBuilder()
                .processDefinitionId(definition.getId())
                .variables(variables);
        if (businessKey != null) {
            builder.businessKey(businessKey);
        }
        if (title != null) {
            builder.name(title);
        }
        identityService.setAuthenticatedUserId(userId);
        ProcessInstance started;
        try {
            started = builder.start();
        } catch (FlowableException ex) {
            throw new WorkflowRuntimeException(flowableReason("开启", ex));
        } finally {
            identityService.setAuthenticatedUserId(null);
        }
        if (started == null || started.getId() == null) {
            throw new WorkflowRuntimeException("Flowable 开启未生成流程实例");
        }
        return get(started.getId());
    }

    /**
     * 分页查询流程实例。status 为空时只查运行中。keyword 匹配流程标识、业务键和标题。
     * 列表不返回当前任务和变量。
     */
    public WorkflowRuntimePageResult page(String keyword, String status, int page, int pageSize) {
        validatePage(page, pageSize);
        String normalizedStatus = normalizeStatus(status);
        String normalizedKeyword = normalizeKeyword(keyword);
        Set<String> processKeys = processKeysMatching(normalizedKeyword);
        int offset = (page - 1) * pageSize;
        List<WorkflowRuntimeInstanceView> records;
        long total;
        if (RUNNING.equals(normalizedStatus)) {
            total = runningQuery(normalizedKeyword, processKeys).count();
            List<ProcessInstance> found = slice(total, offset)
                    ? List.of()
                    : runningQuery(normalizedKeyword, processKeys).orderByStartTime().desc().listPage(offset, pageSize);
            records = toRunningSummaries(found);
        } else {
            total = historicQuery(normalizedStatus, normalizedKeyword, processKeys).count();
            List<HistoricProcessInstance> found = slice(total, offset)
                    ? List.of()
                    : historicQuery(normalizedStatus, normalizedKeyword, processKeys)
                    .orderByProcessInstanceStartTime().desc()
                    .listPage(offset, pageSize);
            records = toHistoricSummaries(found);
        }
        WorkflowRuntimePageResult result = new WorkflowRuntimePageResult();
        result.setRecords(records);
        result.setTotal(total);
        result.setPage(page);
        result.setPageSize(pageSize);
        return result;
    }

    /**
     * 查询单个实例。运行中带当前用户任务和变量；已结束带结束时间和 deleteReason。
     */
    public WorkflowRuntimeInstanceView get(String instanceId) {
        String id = requireInstanceId(instanceId);
        ProcessInstance running = runtimeService.createProcessInstanceQuery().processInstanceId(id).singleResult();
        if (running != null) {
            return toRunningDetail(running);
        }
        HistoricProcessInstance historic = historyService.createHistoricProcessInstanceQuery()
                .processInstanceId(id)
                .singleResult();
        if (historic == null) {
            throw new WorkflowRuntimeException("流程实例不存在");
        }
        return toHistoricDetail(historic);
    }

    /**
     * 同意当前用户任务，写入 outcome=agree 后按图继续。
     */
    @Transactional
    public WorkflowRuntimeInstanceView agree(String instanceId, String taskId, String comment) {
        return complete(instanceId, taskId, comment, OUTCOME_AGREE);
    }

    /**
     * 拒绝当前用户任务，写入 outcome=reject 后按图继续。
     * 图上若要分叉，条件使用 {@code ${outcome == 'reject'}}。只有一条出线时仍沿该出线走。
     */
    @Transactional
    public WorkflowRuntimeInstanceView reject(String instanceId, String taskId, String comment) {
        return complete(instanceId, taskId, comment, OUTCOME_REJECT);
    }

    /**
     * 强制终止在途实例，不走图。发起人，或具备 workflow:deploy 的用户可以结束。
     */
    @Transactional
    public WorkflowRuntimeInstanceView end(String instanceId, String reason) {
        String userId = requireUserId();
        String id = requireInstanceId(instanceId);
        ProcessInstance running = runtimeService.createProcessInstanceQuery().processInstanceId(id).singleResult();
        if (running == null) {
            throw finishedOrMissing(id, "流程已结束");
        }
        if (!userId.equals(running.getStartUserId()) && !hasDeployAuthority()) {
            throw new WorkflowRuntimeException("只有发起人或管理员可以结束流程");
        }
        String deleteReason = normalizeReason(reason);
        String processKey = running.getProcessDefinitionKey();
        String businessKey = running.getBusinessKey();
        String title = running.getName();
        String startUserId = running.getStartUserId();
        try {
            runtimeService.deleteProcessInstance(id, deleteReason);
        } catch (FlowableException ex) {
            throw new WorkflowRuntimeException(flowableReason("结束", ex));
        }
        publishApprovalEvent(id, processKey, businessKey, title, startUserId,
                ApprovalAction.END, userId, true);
        return get(id);
    }

    /**
     * 同意/拒绝的统一办结入口。
     * 办结后发布 {@link ApprovalActionEvent}，由事务提交后监听器交给 {@code ApprovalCallback} 扇出到 RabbitMQ。
     * 本方法只能被 @Transactional 的 agree/reject 调用：默认的 @TransactionalEventListener 在无事务上下文时静默丢事件。
     */
    private WorkflowRuntimeInstanceView complete(String instanceId, String taskId, String comment, String outcome) {
        String userId = requireUserId();
        String id = requireInstanceId(instanceId);
        ProcessInstance running = runtimeService.createProcessInstanceQuery().processInstanceId(id).singleResult();
        if (running == null) {
            throw finishedOrMissing(id, "流程已结束，不能办理");
        }
        List<Task> tasks = taskService.createTaskQuery()
                .processInstanceId(id)
                .orderByTaskCreateTime()
                .asc()
                .list();
        Task task = pickTask(tasks, taskId);
        String assignee = task.getAssignee();
        if (assignee != null && !assignee.isBlank() && !userId.equals(assignee)) {
            throw new WorkflowRuntimeException("该任务已指定办理人，当前用户无权办理");
        }
        if (assignee == null || assignee.isBlank()) {
            taskService.setAssignee(task.getId(), userId);
        }
        String normalizedComment = normalizeComment(comment);
        if (normalizedComment != null) {
            taskService.addComment(task.getId(), id, normalizedComment);
        }
        try {
            taskService.complete(task.getId(), Map.of("outcome", outcome));
        } catch (FlowableException ex) {
            throw new WorkflowRuntimeException(flowableReason("办理", ex));
        }
        // 办结后发布统一审批事件：监听器在事务提交后经 ApprovalCallback 发 RabbitMQ，失败不阻断审批。
        // 事件放在 get(id) 之前，若 get 抛异常回滚，已发布事件因 AFTER_COMMIT 不触发而不会发出。
        boolean processFinished = runtimeService.createProcessInstanceQuery()
                .processInstanceId(id).singleResult() == null;
        ApprovalAction action = ApprovalAction.fromCode(outcome);
        publishApprovalEvent(id, running.getProcessDefinitionKey(), running.getBusinessKey(),
                running.getName(), running.getStartUserId(), action, userId, processFinished);
        return get(id);
    }

    /**
     * 组装统一审批事件并在当前事务内发布。workflowStatus 由动作和是否办结推导。
     */
    private void publishApprovalEvent(String instanceId, String processKey, String businessKey, String title,
                                      String startUser, ApprovalAction action, String operator, boolean processFinished) {
        ApprovalAction resolved = action == null ? ApprovalAction.AGREE : action;
        WorkflowStatus workflowStatus = WorkflowStatus.fromAction(resolved, processFinished);
        applicationEventPublisher.publishEvent(new ApprovalActionEvent(
                instanceId,
                processKey,
                businessKey,
                title,
                startUser,
                resolved.code(),
                operator,
                LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS).toString(),
                processFinished,
                workflowStatus.code()));
    }

    private Task pickTask(List<Task> tasks, String taskId) {
        if (tasks == null || tasks.isEmpty()) {
            throw new WorkflowRuntimeException("当前没有可办理的任务");
        }
        String wanted = taskId == null ? "" : taskId.trim();
        if (wanted.isEmpty()) {
            if (tasks.size() > 1) {
                throw new WorkflowRuntimeException("当前有多个待办，请指定 taskId");
            }
            return tasks.get(0);
        }
        for (Task task : tasks) {
            if (wanted.equals(task.getId())) {
                return task;
            }
        }
        throw new WorkflowRuntimeException("待办任务不存在");
    }

    private WorkflowRuntimeException finishedOrMissing(String id, String finishedMessage) {
        HistoricProcessInstance historic = historyService.createHistoricProcessInstanceQuery()
                .processInstanceId(id)
                .singleResult();
        if (historic != null) {
            return new WorkflowRuntimeException(finishedMessage);
        }
        return new WorkflowRuntimeException("流程实例不存在");
    }

    private ProcessInstanceQuery runningQuery(String keyword, Set<String> processKeys) {
        ProcessInstanceQuery query = runtimeService.createProcessInstanceQuery();
        applyKeyword(query, keyword, processKeys, true);
        return query;
    }

    private HistoricProcessInstanceQuery historicQuery(String status, String keyword, Set<String> processKeys) {
        HistoricProcessInstanceQuery query = historyService.createHistoricProcessInstanceQuery();
        if (FINISHED.equals(status)) {
            query.finished();
        }
        applyKeyword(query, keyword, processKeys, false);
        return query;
    }

    /**
     * Flowable 7 的实例查询没有 processDefinitionKeyLike。流程标识先在模型表里按包含关系查出，再和业务键、标题做或查询。
     */
    private void applyKeyword(Object query, String keyword, Set<String> processKeys, boolean running) {
        if (keyword == null) {
            return;
        }
        String like = "%" + keyword + "%";
        if (running) {
            ProcessInstanceQuery runtimeQuery = (ProcessInstanceQuery) query;
            runtimeQuery.or()
                    .processInstanceBusinessKeyLike(like)
                    .processInstanceNameLike(like);
            if (!processKeys.isEmpty()) {
                runtimeQuery.processDefinitionKeys(processKeys);
            }
            runtimeQuery.endOr();
            return;
        }
        HistoricProcessInstanceQuery historicQuery = (HistoricProcessInstanceQuery) query;
        historicQuery.or()
                .processInstanceBusinessKeyLike(like)
                .processInstanceNameLike(like);
        if (!processKeys.isEmpty()) {
            historicQuery.processDefinitionKeyIn(new ArrayList<>(processKeys));
        }
        historicQuery.endOr();
    }

    private Set<String> processKeysMatching(String keyword) {
        Set<String> keys = new LinkedHashSet<>();
        if (keyword == null) {
            return keys;
        }
        if (PROCESS_KEY.matcher(keyword).matches()) {
            keys.add(keyword);
        }
        List<WfProcessModelEntity> models = modelMapper.selectList(new LambdaQueryWrapper<WfProcessModelEntity>()
                .like(WfProcessModelEntity::getProcessKey, keyword)
                .select(WfProcessModelEntity::getProcessKey));
        for (WfProcessModelEntity model : models) {
            if (model.getProcessKey() != null && !model.getProcessKey().isBlank()) {
                keys.add(model.getProcessKey());
            }
        }
        return keys;
    }

    private boolean slice(long total, int offset) {
        return total == 0 || offset >= total;
    }

    private List<WorkflowRuntimeInstanceView> toRunningSummaries(List<ProcessInstance> instances) {
        Map<String, String> names = modelNames(processKeysOfRunning(instances));
        Map<String, String> users = new HashMap<>();
        List<WorkflowRuntimeInstanceView> views = new ArrayList<>();
        for (ProcessInstance instance : instances) {
            views.add(summary(instance.getId(), instance.getProcessDefinitionKey(), instance.getProcessDefinitionName(),
                    instance.getName(), instance.getBusinessKey(), RUNNING, instance.getStartUserId(),
                    instance.getStartTime(), null, null, names, users));
        }
        return views;
    }

    private List<WorkflowRuntimeInstanceView> toHistoricSummaries(List<HistoricProcessInstance> instances) {
        Map<String, String> names = modelNames(processKeysOfHistoric(instances));
        Map<String, String> users = new HashMap<>();
        List<WorkflowRuntimeInstanceView> views = new ArrayList<>();
        for (HistoricProcessInstance instance : instances) {
            boolean finished = instance.getEndTime() != null;
            views.add(summary(instance.getId(), instance.getProcessDefinitionKey(), instance.getProcessDefinitionName(),
                    instance.getName(), instance.getBusinessKey(), finished ? FINISHED : RUNNING,
                    instance.getStartUserId(), instance.getStartTime(), instance.getEndTime(),
                    instance.getDeleteReason(), names, users));
        }
        return views;
    }

    private WorkflowRuntimeInstanceView toRunningDetail(ProcessInstance instance) {
        Map<String, String> names = modelNames(keys(instance.getProcessDefinitionKey()));
        Map<String, String> users = new HashMap<>();
        WorkflowRuntimeInstanceView view = summary(instance.getId(), instance.getProcessDefinitionKey(),
                instance.getProcessDefinitionName(), instance.getName(), instance.getBusinessKey(), RUNNING,
                instance.getStartUserId(), instance.getStartTime(), null, null, names, users);
        Map<String, Object> variables = jsonVariables(runtimeService.getVariables(instance.getId()));
        view.setVariables(variables);
        view.setOutcome(outcomeOf(variables));
        view.setActiveTasks(activeTasks(instance.getId(), users));
        return view;
    }

    private WorkflowRuntimeInstanceView toHistoricDetail(HistoricProcessInstance instance) {
        Map<String, String> names = modelNames(keys(instance.getProcessDefinitionKey()));
        Map<String, String> users = new HashMap<>();
        boolean finished = instance.getEndTime() != null;
        WorkflowRuntimeInstanceView view = summary(instance.getId(), instance.getProcessDefinitionKey(),
                instance.getProcessDefinitionName(), instance.getName(), instance.getBusinessKey(),
                finished ? FINISHED : RUNNING, instance.getStartUserId(), instance.getStartTime(),
                instance.getEndTime(), instance.getDeleteReason(), names, users);
        Map<String, Object> variables = historicVariables(instance.getId());
        view.setVariables(variables);
        view.setOutcome(outcomeOf(variables));
        view.setActiveTasks(finished ? List.of() : activeTasks(instance.getId(), users));
        return view;
    }

    private WorkflowRuntimeInstanceView summary(String id, String processKey, String definitionName, String title,
                                                String businessKey, String status, String startUserId,
                                                Date startedAt, Date endedAt, String deleteReason,
                                                Map<String, String> names, Map<String, String> users) {
        WorkflowRuntimeInstanceView view = new WorkflowRuntimeInstanceView();
        view.setId(id);
        view.setProcessKey(processKey == null ? "" : processKey);
        view.setName(modelName(processKey, definitionName, names));
        view.setTitle(title == null ? "" : title);
        view.setBusinessKey(businessKey == null ? "" : businessKey);
        view.setStatus(status);
        view.setStartUser(displayName(startUserId, users));
        view.setStartedAt(toLocalDateTime(startedAt));
        view.setEndedAt(toLocalDateTime(endedAt));
        view.setDeleteReason(deleteReason == null ? "" : deleteReason);
        return view;
    }

    private List<WorkflowRuntimeTaskView> activeTasks(String instanceId, Map<String, String> users) {
        List<Task> tasks = taskService.createTaskQuery()
                .processInstanceId(instanceId)
                .orderByTaskCreateTime()
                .asc()
                .list();
        List<WorkflowRuntimeTaskView> views = new ArrayList<>();
        for (Task task : tasks) {
            WorkflowRuntimeTaskView view = new WorkflowRuntimeTaskView();
            view.setId(task.getId());
            view.setName(task.getName() == null ? "" : task.getName());
            String assignee = task.getAssignee();
            view.setAssignee(assignee == null ? "" : assignee);
            view.setAssigneeName(displayName(assignee, users));
            view.setCreatedAt(toLocalDateTime(task.getCreateTime()));
            views.add(view);
        }
        return views;
    }

    private Map<String, Object> historicVariables(String instanceId) {
        List<HistoricVariableInstance> rows = historyService.createHistoricVariableInstanceQuery()
                .processInstanceId(instanceId)
                .list();
        Map<String, Object> variables = new LinkedHashMap<>();
        for (HistoricVariableInstance row : rows) {
            if (row.getVariableName() == null) {
                continue;
            }
            variables.put(row.getVariableName(), jsonValue(row.getValue()));
        }
        return variables;
    }

    private Map<String, Object> jsonVariables(Map<String, Object> source) {
        Map<String, Object> variables = new LinkedHashMap<>();
        if (source == null) {
            return variables;
        }
        for (Map.Entry<String, Object> entry : source.entrySet()) {
            if (entry.getKey() == null) {
                continue;
            }
            variables.put(entry.getKey(), jsonValue(entry.getValue()));
        }
        return variables;
    }

    private Object jsonValue(Object value) {
        if (value == null || value instanceof String || value instanceof Number || value instanceof Boolean) {
            return value;
        }
        if (value instanceof Date date) {
            LocalDateTime local = toLocalDateTime(date);
            return local == null ? null : local.toString();
        }
        if (value instanceof LocalDateTime time) {
            return time.truncatedTo(ChronoUnit.SECONDS).toString();
        }
        if (value instanceof byte[]) {
            return null;
        }
        if (value instanceof Map<?, ?> || value instanceof List<?>) {
            return value;
        }
        return String.valueOf(value);
    }

    private String outcomeOf(Map<String, Object> variables) {
        if (variables == null || variables.get("outcome") == null) {
            return "";
        }
        return String.valueOf(variables.get("outcome"));
    }

    private Set<String> processKeysOfRunning(List<ProcessInstance> instances) {
        Set<String> keys = new LinkedHashSet<>();
        for (ProcessInstance instance : instances) {
            if (instance.getProcessDefinitionKey() != null && !instance.getProcessDefinitionKey().isBlank()) {
                keys.add(instance.getProcessDefinitionKey());
            }
        }
        return keys;
    }

    private Set<String> processKeysOfHistoric(List<HistoricProcessInstance> instances) {
        Set<String> keys = new LinkedHashSet<>();
        for (HistoricProcessInstance instance : instances) {
            if (instance.getProcessDefinitionKey() != null && !instance.getProcessDefinitionKey().isBlank()) {
                keys.add(instance.getProcessDefinitionKey());
            }
        }
        return keys;
    }

    private Set<String> keys(String processKey) {
        Set<String> keys = new LinkedHashSet<>();
        if (processKey != null && !processKey.isBlank()) {
            keys.add(processKey);
        }
        return keys;
    }

    private Map<String, String> modelNames(Set<String> processKeys) {
        Map<String, String> names = new HashMap<>();
        if (processKeys.isEmpty()) {
            return names;
        }
        List<WfProcessModelEntity> models = modelMapper.selectList(new LambdaQueryWrapper<WfProcessModelEntity>()
                .in(WfProcessModelEntity::getProcessKey, processKeys));
        for (WfProcessModelEntity model : models) {
            names.put(model.getProcessKey(), model.getName() == null ? "" : model.getName());
        }
        return names;
    }

    private String modelName(String processKey, String definitionName, Map<String, String> names) {
        String modelName = processKey == null ? null : names.get(processKey);
        if (modelName != null && !modelName.isBlank()) {
            return modelName;
        }
        return definitionName == null ? "" : definitionName;
    }

    private String displayName(String userId, Map<String, String> cache) {
        if (userId == null || userId.isBlank()) {
            return "";
        }
        if (cache.containsKey(userId)) {
            return cache.get(userId);
        }
        String name = userMapper.selectDisplayName(userId);
        String shown = name == null ? "" : name;
        cache.put(userId, shown);
        return shown;
    }

    private boolean hasDeployAuthority() {
        CurrentUser currentUser = SecurityUtils.getCurrentUser();
        return currentUser != null
                && currentUser.permissions() != null
                && currentUser.permissions().contains(DEPLOY_AUTHORITY);
    }

    private String requireUserId() {
        CurrentUser currentUser = SecurityUtils.getCurrentUser();
        if (currentUser == null || currentUser.userId() == null || currentUser.userId().isBlank()) {
            throw new WorkflowRuntimeException(401, "未认证或令牌已失效");
        }
        return currentUser.userId();
    }

    private String requireInstanceId(String instanceId) {
        if (instanceId == null || instanceId.isBlank()) {
            throw new WorkflowRuntimeException("流程实例不存在");
        }
        return instanceId.trim();
    }

    private void validatePage(int page, int pageSize) {
        if (page < 1) {
            throw new WorkflowRuntimeException("page 必须是大于等于 1 的整数");
        }
        if (pageSize < 1 || pageSize > MAX_PAGE_SIZE) {
            throw new WorkflowRuntimeException("pageSize 必须是 1 到 100 的整数");
        }
    }

    private String normalizeStatus(String status) {
        if (status == null || status.isBlank()) {
            return RUNNING;
        }
        String value = status.trim();
        if (!RUNNING.equals(value) && !FINISHED.equals(value) && !ALL.equals(value)) {
            throw new WorkflowRuntimeException("status 只能是 running、finished、all");
        }
        return value;
    }

    private String normalizeKeyword(String keyword) {
        if (keyword == null) {
            return null;
        }
        String value = keyword.trim();
        return value.isEmpty() ? null : value;
    }

    private String normalizeProcessKey(String processKey) {
        if (processKey == null || processKey.isBlank()) {
            throw new WorkflowRuntimeException("流程标识不能为空");
        }
        String value = processKey.trim();
        if (!PROCESS_KEY.matcher(value).matches()) {
            throw new WorkflowRuntimeException("流程标识须以字母或下划线开头，只能包含字母、数字、下划线和连字符，最长 64");
        }
        return value;
    }

    private String normalizeBusinessKey(String businessKey) {
        if (businessKey == null || businessKey.isBlank()) {
            return null;
        }
        String value = businessKey.trim();
        if (value.length() > MAX_BUSINESS_KEY) {
            throw new WorkflowRuntimeException("业务键最长 255");
        }
        return value;
    }

    private String normalizeTitle(String title) {
        if (title == null || title.isBlank()) {
            return null;
        }
        String value = title.trim();
        if (value.length() > MAX_TITLE) {
            throw new WorkflowRuntimeException("流程标题最长 200");
        }
        return value;
    }

    private Map<String, Object> normalizeVariables(Map<String, Object> variables) {
        Map<String, Object> result = new HashMap<>();
        if (variables == null) {
            return result;
        }
        for (Map.Entry<String, Object> entry : variables.entrySet()) {
            if (entry.getKey() == null || entry.getKey().isBlank()) {
                throw new WorkflowRuntimeException("流程变量名不能为空");
            }
            if (entry.getValue() == null) {
                throw new WorkflowRuntimeException("流程变量值不能为空");
            }
            result.put(entry.getKey().trim(), entry.getValue());
        }
        return result;
    }

    private String normalizeComment(String comment) {
        if (comment == null || comment.isBlank()) {
            return null;
        }
        String value = comment.trim();
        if (value.length() > MAX_TEXT) {
            throw new WorkflowRuntimeException("办理意见最长 500");
        }
        return value;
    }

    private String normalizeReason(String reason) {
        if (reason == null || reason.isBlank()) {
            return "结束流程";
        }
        String value = reason.trim();
        if (value.length() > MAX_TEXT) {
            throw new WorkflowRuntimeException("结束说明最长 500");
        }
        return value;
    }

    private LocalDateTime toLocalDateTime(Date date) {
        if (date == null) {
            return null;
        }
        return LocalDateTime.ofInstant(date.toInstant(), ZoneId.systemDefault()).truncatedTo(ChronoUnit.SECONDS);
    }

    private String flowableReason(String action, FlowableException ex) {
        String detail = ex.getMessage() == null ? "" : ex.getMessage().replaceAll("\\s+", " ").trim();
        if (detail.length() > 300) {
            detail = detail.substring(0, 300);
        }
        log.warn("Flowable {} failed: {}", action, detail, ex);
        if (detail.isEmpty()) {
            return "Flowable " + action + "失败";
        }
        return "Flowable " + action + "失败：" + detail;
    }
}
