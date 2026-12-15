package com.aed.workflow.service;

import com.aed.common.security.model.CurrentUser;
import com.aed.common.security.util.SecurityUtils;
import com.aed.workflow.dto.WorkflowDesignCopyRequest;
import com.aed.workflow.dto.WorkflowDesignCreateRequest;
import com.aed.workflow.dto.WorkflowDesignModelView;
import com.aed.workflow.dto.WorkflowDesignPageResult;
import com.aed.workflow.dto.WorkflowDesignVersionView;
import com.aed.workflow.entity.WfProcessModelEntity;
import com.aed.workflow.entity.WfProcessModelVersionEntity;
import com.aed.workflow.mapper.WfProcessModelMapper;
import com.aed.workflow.mapper.WfProcessModelVersionMapper;
import com.aed.workflow.mapper.WorkflowDesignUserMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.flowable.common.engine.api.FlowableException;
import org.flowable.engine.RepositoryService;
import org.flowable.engine.repository.Deployment;
import org.flowable.engine.repository.ProcessDefinition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.StringReader;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 工作流设计：已设计流程的列表，以及流程定义、版本草稿、发布、停用和启用。
 * 不处理流程运行、审批执行、待办或任务办理。流程运行见 {@link WorkflowRuntimeService}。
 *
 * <p>约定：主键为 CHAR(36) UUID；时间列 DATETIME，写入前截断到秒，响应与其他接口一样序列化 LocalDateTime；
 * 成功 message 为 "OK"；业务失败为 HTTP 200 且 success=false。
 * 列表按 updatedAt、id 降序，pageSize 为 1 到 100、默认 15。processKey 重复为业务失败。
 * 复制带上源流程说明，并把文档顺序中第一个 process 的 id 改成新 processKey。
 * 删除草稿后 latest_version 不回退。多个 process 取文档顺序第一个。权限只授给 admin。
 * 停用/启用只改模型 status，在途实例不随模型停用。
 * updatedBy / createdBy 仍返回 users.display_name，展示口径保持现状。
 */
@Service
public class WorkflowDesignService {

    private static final Logger log = LoggerFactory.getLogger(WorkflowDesignService.class);

    static final String DRAFT = "draft";
    static final String PUBLISHED = "published";
    static final String SUSPENDED = "suspended";
    static final String ARCHIVED = "archived";

    /** pageSize 上限。默认 15，允许 1 到 100。 */
    private static final int MAX_PAGE_SIZE = 100;

    private static final Pattern PROCESS_KEY = Pattern.compile("^[A-Za-z_][A-Za-z0-9_-]{0,63}$");

    /** 文档顺序中的 process 开始标签，用于只改写该标签上的 id。 */
    private static final Pattern PROCESS_OPEN_TAG = Pattern.compile("<([\\w.-]+:)?process\\b[^>]*>");

    /** process 开始标签上的 id 属性。 */
    private static final Pattern PROCESS_ID_ATTR = Pattern.compile("\\bid\\s*=\\s*([\"'])([^\"']*)\\1");

    private final WfProcessModelMapper modelMapper;
    private final WfProcessModelVersionMapper versionMapper;
    private final WorkflowDesignUserMapper userMapper;
    private final RepositoryService repositoryService;

    public WorkflowDesignService(WfProcessModelMapper modelMapper,
                                 WfProcessModelVersionMapper versionMapper,
                                 WorkflowDesignUserMapper userMapper,
                                 RepositoryService repositoryService) {
        this.modelMapper = modelMapper;
        this.versionMapper = versionMapper;
        this.userMapper = userMapper;
        this.repositoryService = repositoryService;
    }

    /**
     * 分页查询已设计流程。keyword 匹配名称或流程标识；status 为空表示全部。不返回 XML。
     * 排序按更新时间、id 降序。
     */
    public WorkflowDesignPageResult page(String keyword, String status, int page, int pageSize) {
        validatePage(page, pageSize);
        validateStatusFilter(status);
        String normalizedStatus = status == null ? null : status.trim();
        Long counted = modelMapper.selectCount(modelQuery(keyword, normalizedStatus));
        long total = counted == null ? 0L : counted;
        List<WfProcessModelEntity> records;
        if (total == 0) {
            records = List.of();
        } else {
            long offset = (long) (page - 1) * pageSize;
            if (offset >= total) {
                records = List.of();
            } else {
                records = modelMapper.selectList(modelQuery(keyword, normalizedStatus)
                        .orderByDesc(WfProcessModelEntity::getUpdatedAt)
                        .orderByDesc(WfProcessModelEntity::getId)
                        .last("LIMIT " + offset + "," + pageSize));
            }
        }
        Map<String, Integer> versionNumbers = new HashMap<>();
        Map<String, String> names = new HashMap<>();
        preload(records, versionNumbers, names);
        List<WorkflowDesignModelView> views = new ArrayList<>();
        for (WfProcessModelEntity record : records) {
            views.add(toModelView(record, versionNumbers, names));
        }
        WorkflowDesignPageResult result = new WorkflowDesignPageResult();
        result.setRecords(views);
        result.setTotal(total);
        result.setPage(page);
        result.setPageSize(pageSize);
        return result;
    }

    /**
     * 新建流程定义，并同时创建版本 1 草稿。XML 为空字符串。
     */
    @Transactional
    public WorkflowDesignModelView create(WorkflowDesignCreateRequest request) {
        if (request == null) {
            throw new WorkflowDesignException("请求体不能为空");
        }
        String userId = requireUserId();
        String processKey = normalizeProcessKey(request.getProcessKey());
        String name = normalizeName(request.getName());
        String description = normalizeDescription(request.getDescription());
        ensureProcessKeyAvailable(processKey);
        return insertNewModel(processKey, name, description, "", userId);
    }

    /**
     * 复制流程。新标识、新名称，版本 1 为草稿。
     * 说明沿用源流程，没有说明时为空字符串。
     * XML 优先取源流程当前草稿，没有草稿则取生效版本。
     * 只把文档顺序中第一个 process 的 id 改写成新 processKey，其他 id 不改。
     */
    @Transactional
    public WorkflowDesignModelView copy(String id, WorkflowDesignCopyRequest request) {
        if (request == null) {
            throw new WorkflowDesignException("请求体不能为空");
        }
        String userId = requireUserId();
        WfProcessModelEntity source = requireModel(id);
        String processKey = normalizeProcessKey(request.getProcessKey());
        String name = normalizeName(request.getName());
        ensureProcessKeyAvailable(processKey);
        String description = normalizeDescription(source.getDescription());
        String xml = rewriteCopiedProcessId(xmlForCopy(source), processKey);
        return insertNewModel(processKey, name, description, xml, userId);
    }

    /**
     * 删除整条流程及其版本。仅当从未出现已发布、已归档或已停用版本时允许。
     */
    @Transactional
    public void deleteModel(String id) {
        requireUserId();
        WfProcessModelEntity model = requireModel(id);
        Long blocked = versionMapper.selectCount(new LambdaQueryWrapper<WfProcessModelVersionEntity>()
                .eq(WfProcessModelVersionEntity::getModelId, model.getId())
                .in(WfProcessModelVersionEntity::getStatus, PUBLISHED, ARCHIVED, SUSPENDED));
        if (blocked != null && blocked > 0) {
            throw new WorkflowDesignException("该流程已发布过，不能删除");
        }
        versionMapper.delete(new LambdaQueryWrapper<WfProcessModelVersionEntity>()
                .eq(WfProcessModelVersionEntity::getModelId, model.getId()));
        modelMapper.deleteById(model.getId());
    }

    /**
     * 查询流程详情，不含 XML。
     */
    public WorkflowDesignModelView getModel(String id) {
        return toModelView(requireModel(id), new HashMap<>(), new HashMap<>());
    }

    /**
     * 查询版本列表，版本号从大到小，不返回 XML。
     */
    public List<WorkflowDesignVersionView> listVersions(String id) {
        requireModel(id);
        List<WfProcessModelVersionEntity> versions = versionMapper.selectList(versionColumns()
                .eq(WfProcessModelVersionEntity::getModelId, id)
                .orderByDesc(WfProcessModelVersionEntity::getVersion));
        Map<String, String> names = new HashMap<>();
        List<WorkflowDesignVersionView> views = new ArrayList<>();
        for (WfProcessModelVersionEntity version : versions) {
            views.add(toVersionView(version, false, names));
        }
        return views;
    }

    /**
     * 读取单个版本，包含 XML。没有图时 xml 为空字符串。
     */
    public WorkflowDesignVersionView getVersion(String modelId, String versionId) {
        requireModel(modelId);
        return toVersionView(requireVersion(modelId, versionId), true, new HashMap<>());
    }

    /**
     * 删除草稿版本。模型当时必须已有生效版本。删完清空 draft_version_id。
     * latest_version 不回退，下一份草稿使用更大的版本号。
     */
    @Transactional
    public void deleteDraftVersion(String modelId, String versionId) {
        String userId = requireUserId();
        WfProcessModelEntity model = requireModel(modelId);
        WfProcessModelVersionEntity version = requireVersion(modelId, versionId);
        if (!DRAFT.equals(version.getStatus())) {
            throw new WorkflowDesignException("只能删除草稿版本");
        }
        if (model.getActiveVersionId() == null || model.getActiveVersionId().isBlank()) {
            throw new WorkflowDesignException("没有生效版本时不能删除草稿");
        }
        versionMapper.deleteById(version.getId());
        model.setDraftVersionId(null);
        updateModel(model, userId, now());
    }

    /**
     * 停用已发布流程。只把模型 status 改为 suspended，不改版本状态，也不挂起 Flowable 在途实例。
     * 在途实例不随模型停用。停用期间仍可发布草稿，发布成功后模型写回 published。
     */
    @Transactional
    public WorkflowDesignModelView suspend(String id) {
        String userId = requireUserId();
        WfProcessModelEntity model = requireModel(id);
        if (!PUBLISHED.equals(model.getStatus())) {
            throw new WorkflowDesignException("只有已发布的流程可以停用");
        }
        model.setStatus(SUSPENDED);
        updateModel(model, userId, now());
        return toModelView(requireModel(id), new HashMap<>(), new HashMap<>());
    }

    /**
     * 启用已停用流程。只把模型 status 改回 published，不改版本状态，也不激活 Flowable 在途实例。
     * 在途实例不随模型停用。
     */
    @Transactional
    public WorkflowDesignModelView activate(String id) {
        String userId = requireUserId();
        WfProcessModelEntity model = requireModel(id);
        if (!SUSPENDED.equals(model.getStatus())) {
            throw new WorkflowDesignException("只有已停用的流程可以启用");
        }
        model.setStatus(PUBLISHED);
        updateModel(model, userId, now());
        return toModelView(requireModel(id), new HashMap<>(), new HashMap<>());
    }

    /**
     * 确保存在草稿。已有草稿则原样返回，不新开版本，不覆盖 XML。
     * 没有草稿时复制生效版本的 XML，新建 latest_version+1 的草稿。
     */
    @Transactional
    public WorkflowDesignVersionView ensureDraft(String id) {
        String userId = requireUserId();
        WfProcessModelEntity model = requireModel(id);
        WfProcessModelVersionEntity draft = findDraft(model);
        if (draft != null) {
            if (!draft.getId().equals(model.getDraftVersionId())) {
                model.setDraftVersionId(draft.getId());
                updateModel(model, userId, now());
            }
            return toVersionView(draft, false, new HashMap<>());
        }
        WfProcessModelVersionEntity active = null;
        if (model.getActiveVersionId() != null && !model.getActiveVersionId().isBlank()) {
            active = versionMapper.selectById(model.getActiveVersionId());
        }
        if (active == null) {
            throw new WorkflowDesignException("既没有草稿也没有生效版本，不能创建设计草稿");
        }
        LocalDateTime now = now();
        int next = nextVersion(model);
        WfProcessModelVersionEntity created = newVersion(model.getId(), next,
                active.getBpmnXml() == null ? "" : active.getBpmnXml(), userId, now);
        try {
            versionMapper.insert(created);
        } catch (DuplicateKeyException ex) {
            throw new WorkflowDesignException("版本号冲突，请重试");
        }
        model.setLatestVersion(next);
        model.setDraftVersionId(created.getId());
        updateModel(model, userId, now);
        return toVersionView(requireVersion(id, created.getId()), false, new HashMap<>());
    }

    /**
     * 保存草稿 XML。只允许草稿。process id 必须等于模型 processKey。不升版本。
     */
    @Transactional
    public WorkflowDesignVersionView saveXml(String modelId, String versionId, String xml) {
        requireUserId();
        WfProcessModelEntity model = requireModel(modelId);
        WfProcessModelVersionEntity version = requireVersion(modelId, versionId);
        if (!DRAFT.equals(version.getStatus())) {
            throw new WorkflowDesignException("该版本已发布不能修改");
        }
        String normalizedXml = requireXml(xml);
        assertProcessIdMatches(model.getProcessKey(), normalizedXml);
        versionMapper.update(null, new LambdaUpdateWrapper<WfProcessModelVersionEntity>()
                .eq(WfProcessModelVersionEntity::getId, version.getId())
                .set(WfProcessModelVersionEntity::getBpmnXml, normalizedXml)
                .set(WfProcessModelVersionEntity::getUpdatedAt, now()));
        return toVersionView(requireVersion(modelId, versionId), false, new HashMap<>());
    }

    /**
     * 发布草稿：先校验并写入 XML，再部署到 Flowable。写库和部署仍在同一个事务里，不拆开。
     * 部署资源名为 {processKey}.bpmn20.xml，部署名称使用 processKey。
     * 停用期间仍允许发布草稿，成功后模型写回 published。
     * 发布失败时业务库会回滚；Flowable 是否在同一事务里取决于引擎数据源，本次不改。
     */
    @Transactional
    public WorkflowDesignVersionView publish(String modelId, String versionId, String xml, String remark) {
        String userId = requireUserId();
        WfProcessModelEntity model = requireModel(modelId);
        WfProcessModelVersionEntity version = requireVersion(modelId, versionId);
        if (!DRAFT.equals(version.getStatus())) {
            throw new WorkflowDesignException("只能发布草稿版本");
        }
        String normalizedXml = requireXml(xml);
        assertProcessIdMatches(model.getProcessKey(), normalizedXml);
        String normalizedRemark = remark == null ? "" : remark.trim();
        if (normalizedRemark.length() > 500) {
            throw new WorkflowDesignException("发布说明最长 500");
        }
        LocalDateTime now = now();
        versionMapper.update(null, new LambdaUpdateWrapper<WfProcessModelVersionEntity>()
                .eq(WfProcessModelVersionEntity::getId, version.getId())
                .set(WfProcessModelVersionEntity::getBpmnXml, normalizedXml)
                .set(WfProcessModelVersionEntity::getUpdatedAt, now));
        Deployment deployment;
        ProcessDefinition definition;
        try {
            deployment = repositoryService.createDeployment()
                    .name(model.getProcessKey())
                    .addString(model.getProcessKey() + ".bpmn20.xml", normalizedXml)
                    .deploy();
            definition = deployment == null ? null : repositoryService.createProcessDefinitionQuery()
                    .deploymentId(deployment.getId())
                    .singleResult();
        } catch (FlowableException ex) {
            throw new WorkflowDesignException(flowableReason("部署", ex));
        }
        if (deployment == null || deployment.getId() == null || definition == null || definition.getId() == null) {
            throw new WorkflowDesignException("Flowable 部署未生成流程定义");
        }
        if (model.getActiveVersionId() != null && !model.getActiveVersionId().isBlank()) {
            versionMapper.update(null, new LambdaUpdateWrapper<WfProcessModelVersionEntity>()
                    .eq(WfProcessModelVersionEntity::getId, model.getActiveVersionId())
                    .set(WfProcessModelVersionEntity::getStatus, ARCHIVED)
                    .set(WfProcessModelVersionEntity::getUpdatedAt, now));
        }
        versionMapper.update(null, new LambdaUpdateWrapper<WfProcessModelVersionEntity>()
                .eq(WfProcessModelVersionEntity::getId, version.getId())
                .set(WfProcessModelVersionEntity::getStatus, PUBLISHED)
                .set(WfProcessModelVersionEntity::getDeploymentId, deployment.getId())
                .set(WfProcessModelVersionEntity::getEngineDefinitionId, definition.getId())
                .set(WfProcessModelVersionEntity::getRemark, normalizedRemark)
                .set(WfProcessModelVersionEntity::getPublishedAt, now)
                .set(WfProcessModelVersionEntity::getUpdatedAt, now));
        model.setStatus(PUBLISHED);
        model.setActiveVersionId(version.getId());
        model.setDraftVersionId(null);
        updateModel(model, userId, now);
        return toVersionView(requireVersion(modelId, versionId), false, new HashMap<>());
    }

    private WorkflowDesignModelView insertNewModel(String processKey, String name, String description,
                                                   String xml, String userId) {
        LocalDateTime now = now();
        WfProcessModelEntity model = new WfProcessModelEntity();
        model.setProcessKey(processKey);
        model.setName(name);
        model.setDescription(description);
        model.setStatus(DRAFT);
        model.setLatestVersion(1);
        model.setCreatedBy(userId);
        model.setCreatedAt(now);
        model.setUpdatedBy(userId);
        model.setUpdatedAt(now);
        try {
            modelMapper.insert(model);
        } catch (DuplicateKeyException ex) {
            throw new WorkflowDesignException("流程标识已存在");
        }
        WfProcessModelVersionEntity version = newVersion(model.getId(), 1, xml, userId, now);
        try {
            versionMapper.insert(version);
        } catch (DuplicateKeyException ex) {
            throw new WorkflowDesignException("版本号冲突，请重试");
        }
        model.setDraftVersionId(version.getId());
        updateModel(model, userId, now);
        return toModelView(requireModel(model.getId()), new HashMap<>(), new HashMap<>());
    }

    private WfProcessModelVersionEntity newVersion(String modelId, int versionNo, String xml,
                                                   String userId, LocalDateTime now) {
        WfProcessModelVersionEntity version = new WfProcessModelVersionEntity();
        version.setModelId(modelId);
        version.setVersion(versionNo);
        version.setBpmnXml(xml == null ? "" : xml);
        version.setStatus(DRAFT);
        version.setRemark("");
        version.setCreatedBy(userId);
        version.setCreatedAt(now);
        version.setUpdatedAt(now);
        return version;
    }

    /**
     * 回填模型状态、版本指针和更新审计。显式 set，以便把草稿指针写成 NULL。
     */
    private void updateModel(WfProcessModelEntity model, String userId, LocalDateTime now) {
        modelMapper.update(null, new LambdaUpdateWrapper<WfProcessModelEntity>()
                .eq(WfProcessModelEntity::getId, model.getId())
                .set(WfProcessModelEntity::getStatus, model.getStatus())
                .set(WfProcessModelEntity::getLatestVersion, model.getLatestVersion())
                .set(WfProcessModelEntity::getDraftVersionId, blankToNull(model.getDraftVersionId()))
                .set(WfProcessModelEntity::getActiveVersionId, blankToNull(model.getActiveVersionId()))
                .set(WfProcessModelEntity::getUpdatedBy, userId)
                .set(WfProcessModelEntity::getUpdatedAt, now));
    }

    private String xmlForCopy(WfProcessModelEntity source) {
        WfProcessModelVersionEntity draft = findDraft(source);
        if (draft != null) {
            return draft.getBpmnXml() == null ? "" : draft.getBpmnXml();
        }
        if (source.getActiveVersionId() != null && !source.getActiveVersionId().isBlank()) {
            WfProcessModelVersionEntity active = versionMapper.selectById(source.getActiveVersionId());
            if (active != null) {
                return active.getBpmnXml() == null ? "" : active.getBpmnXml();
            }
        }
        throw new WorkflowDesignException("源流程没有可复制的草稿或生效版本");
    }

    /**
     * 把副本里文档顺序第一个 process 的 id 改成新 processKey。
     * 只改这个属性，不改 bpmnElement 或其他元素的 id。没有 XML 时保持空字符串。
     */
    private String rewriteCopiedProcessId(String xml, String processKey) {
        if (xml == null || xml.isBlank()) {
            return "";
        }
        String currentId = readProcessId(xml);
        if (processKey.equals(currentId)) {
            return xml;
        }
        Matcher tagMatcher = PROCESS_OPEN_TAG.matcher(xml);
        while (tagMatcher.find()) {
            String openTag = tagMatcher.group();
            Matcher idMatcher = PROCESS_ID_ATTR.matcher(openTag);
            if (!idMatcher.find() || !currentId.equals(idMatcher.group(2).trim())) {
                continue;
            }
            String newOpenTag = openTag.substring(0, idMatcher.start(2))
                    + processKey
                    + openTag.substring(idMatcher.end(2));
            return xml.substring(0, tagMatcher.start()) + newOpenTag + xml.substring(tagMatcher.end());
        }
        throw new WorkflowDesignException("BPMN 流程 process 的 id 无法改写");
    }

    /**
     * 当前草稿。指针失效时，退回该模型下版本号最大的草稿。
     * 同一模型同时最多一个草稿；若数据里有多条，取版本号最大的一条。
     */
    private WfProcessModelVersionEntity findDraft(WfProcessModelEntity model) {
        if (model.getDraftVersionId() != null && !model.getDraftVersionId().isBlank()) {
            WfProcessModelVersionEntity pointed = versionMapper.selectById(model.getDraftVersionId());
            if (pointed != null && DRAFT.equals(pointed.getStatus()) && model.getId().equals(pointed.getModelId())) {
                return pointed;
            }
        }
        return versionMapper.selectOne(new LambdaQueryWrapper<WfProcessModelVersionEntity>()
                .eq(WfProcessModelVersionEntity::getModelId, model.getId())
                .eq(WfProcessModelVersionEntity::getStatus, DRAFT)
                .orderByDesc(WfProcessModelVersionEntity::getVersion)
                .last("LIMIT 1"));
    }

    private int nextVersion(WfProcessModelEntity model) {
        WfProcessModelVersionEntity top = versionMapper.selectOne(new LambdaQueryWrapper<WfProcessModelVersionEntity>()
                .select(WfProcessModelVersionEntity::getVersion)
                .eq(WfProcessModelVersionEntity::getModelId, model.getId())
                .orderByDesc(WfProcessModelVersionEntity::getVersion)
                .last("LIMIT 1"));
        int current = model.getLatestVersion() == null ? 0 : model.getLatestVersion();
        if (top != null && top.getVersion() != null && top.getVersion() > current) {
            current = top.getVersion();
        }
        return current + 1;
    }

    private void assertProcessIdMatches(String processKey, String xml) {
        String processId = readProcessId(xml);
        if (!processKey.equals(processId)) {
            throw new WorkflowDesignException("流程标识不能修改，BPMN process id 必须等于 processKey");
        }
    }

    /**
     * 读取 BPMN 根流程的 process id。存在多个 process 时取文档顺序中的第一个。
     */
    private String readProcessId(String xml) {
        try {
            Document document = newBpmnBuilder().parse(new InputSource(new StringReader(xml)));
            Element process = firstProcess(document);
            if (process == null) {
                throw new WorkflowDesignException("BPMN XML 中未找到流程 process");
            }
            String processId = process.getAttribute("id");
            if (processId == null || processId.isBlank()) {
                throw new WorkflowDesignException("BPMN 流程 process 缺少 id");
            }
            return processId.trim();
        } catch (WorkflowDesignException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new WorkflowDesignException("BPMN XML 无法解析");
        }
    }

    private Element firstProcess(Document document) {
        NodeList nodes = document.getElementsByTagName("*");
        for (int i = 0; i < nodes.getLength(); i++) {
            Node node = nodes.item(i);
            if (!(node instanceof Element element)) {
                continue;
            }
            String localName = element.getLocalName();
            if (localName == null || localName.isBlank()) {
                localName = element.getNodeName();
            }
            if ("process".equals(localName) || (localName != null && localName.endsWith(":process"))) {
                return element;
            }
        }
        return null;
    }

    private DocumentBuilder newBpmnBuilder() {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setExpandEntityReferences(false);
            return factory.newDocumentBuilder();
        } catch (ParserConfigurationException ex) {
            throw new IllegalStateException("XML 解析器初始化失败", ex);
        }
    }

    private LambdaQueryWrapper<WfProcessModelEntity> modelQuery(String keyword, String status) {
        LambdaQueryWrapper<WfProcessModelEntity> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            String text = keyword.trim();
            wrapper.and(query -> query.like(WfProcessModelEntity::getName, text)
                    .or()
                    .like(WfProcessModelEntity::getProcessKey, text));
        }
        if (status != null && !status.isBlank()) {
            wrapper.eq(WfProcessModelEntity::getStatus, status);
        }
        return wrapper;
    }

    private LambdaQueryWrapper<WfProcessModelVersionEntity> versionColumns() {
        return new LambdaQueryWrapper<WfProcessModelVersionEntity>()
                .select(WfProcessModelVersionEntity::getId,
                        WfProcessModelVersionEntity::getModelId,
                        WfProcessModelVersionEntity::getVersion,
                        WfProcessModelVersionEntity::getStatus,
                        WfProcessModelVersionEntity::getDeploymentId,
                        WfProcessModelVersionEntity::getEngineDefinitionId,
                        WfProcessModelVersionEntity::getRemark,
                        WfProcessModelVersionEntity::getPublishedAt,
                        WfProcessModelVersionEntity::getCreatedBy,
                        WfProcessModelVersionEntity::getCreatedAt,
                        WfProcessModelVersionEntity::getUpdatedAt);
    }

    private void preload(List<WfProcessModelEntity> models,
                         Map<String, Integer> versionNumbers,
                         Map<String, String> displayNames) {
        Set<String> versionIds = new LinkedHashSet<>();
        Set<String> userIds = new LinkedHashSet<>();
        for (WfProcessModelEntity model : models) {
            if (model.getDraftVersionId() != null && !model.getDraftVersionId().isBlank()) {
                versionIds.add(model.getDraftVersionId());
            }
            if (model.getActiveVersionId() != null && !model.getActiveVersionId().isBlank()) {
                versionIds.add(model.getActiveVersionId());
            }
            if (model.getUpdatedBy() != null && !model.getUpdatedBy().isBlank()) {
                userIds.add(model.getUpdatedBy());
            }
        }
        if (!versionIds.isEmpty()) {
            List<WfProcessModelVersionEntity> versions = versionMapper.selectList(
                    new LambdaQueryWrapper<WfProcessModelVersionEntity>()
                            .select(WfProcessModelVersionEntity::getId, WfProcessModelVersionEntity::getVersion)
                            .in(WfProcessModelVersionEntity::getId, versionIds));
            for (WfProcessModelVersionEntity version : versions) {
                versionNumbers.put(version.getId(), version.getVersion());
            }
            for (String versionId : versionIds) {
                versionNumbers.putIfAbsent(versionId, null);
            }
        }
        for (String userId : userIds) {
            displayName(userId, displayNames);
        }
    }

    private WorkflowDesignModelView toModelView(WfProcessModelEntity model,
                                               Map<String, Integer> versionNumbers,
                                               Map<String, String> displayNames) {
        WorkflowDesignModelView view = new WorkflowDesignModelView();
        view.setId(model.getId());
        view.setProcessKey(model.getProcessKey());
        view.setName(model.getName());
        view.setDescription(model.getDescription() == null ? "" : model.getDescription());
        view.setStatus(model.getStatus());
        view.setLatestVersion(model.getLatestVersion());
        view.setDraftVersionId(blankToNull(model.getDraftVersionId()));
        view.setDraftVersion(versionNumber(model.getDraftVersionId(), versionNumbers));
        view.setActiveVersionId(blankToNull(model.getActiveVersionId()));
        view.setActiveVersion(versionNumber(model.getActiveVersionId(), versionNumbers));
        view.setUpdatedBy(displayName(model.getUpdatedBy(), displayNames));
        view.setUpdatedAt(model.getUpdatedAt());
        return view;
    }

    private WorkflowDesignVersionView toVersionView(WfProcessModelVersionEntity version,
                                                   boolean includeXml,
                                                   Map<String, String> displayNames) {
        WorkflowDesignVersionView view = new WorkflowDesignVersionView();
        view.setId(version.getId());
        view.setModelId(version.getModelId());
        view.setVersion(version.getVersion());
        view.setStatus(version.getStatus());
        view.setDeploymentId(blankToNull(version.getDeploymentId()));
        view.setEngineDefinitionId(blankToNull(version.getEngineDefinitionId()));
        view.setRemark(version.getRemark() == null ? "" : version.getRemark());
        view.setPublishedAt(version.getPublishedAt());
        view.setCreatedBy(displayName(version.getCreatedBy(), displayNames));
        view.setCreatedAt(version.getCreatedAt());
        view.setUpdatedAt(version.getUpdatedAt());
        if (includeXml) {
            view.setXml(version.getBpmnXml() == null ? "" : version.getBpmnXml());
        }
        return view;
    }

    private Integer versionNumber(String versionId, Map<String, Integer> cache) {
        if (versionId == null || versionId.isBlank()) {
            return null;
        }
        if (cache.containsKey(versionId)) {
            return cache.get(versionId);
        }
        WfProcessModelVersionEntity version = versionMapper.selectById(versionId);
        Integer number = version == null ? null : version.getVersion();
        cache.put(versionId, number);
        return number;
    }

    /**
     * updatedBy / createdBy 返回 users.display_name。没有显示名时返回空字符串。展示口径保持现状。
     */
    private String displayName(String userId, Map<String, String> cache) {
        if (userId == null || userId.isBlank()) {
            return "";
        }
        if (cache.containsKey(userId)) {
            String cached = cache.get(userId);
            return cached == null ? "" : cached;
        }
        String name = userMapper.selectDisplayName(userId);
        String value = name == null ? "" : name;
        cache.put(userId, value);
        return value;
    }

    private WfProcessModelEntity requireModel(String id) {
        if (id == null || id.isBlank()) {
            throw new WorkflowDesignException("流程定义不存在");
        }
        WfProcessModelEntity model = modelMapper.selectById(id);
        if (model == null) {
            throw new WorkflowDesignException("流程定义不存在");
        }
        return model;
    }

    private WfProcessModelVersionEntity requireVersion(String modelId, String versionId) {
        if (versionId == null || versionId.isBlank()) {
            throw new WorkflowDesignException("流程版本不存在");
        }
        WfProcessModelVersionEntity version = versionMapper.selectById(versionId);
        if (version == null || !modelId.equals(version.getModelId())) {
            throw new WorkflowDesignException("流程版本不存在");
        }
        return version;
    }

    private void ensureProcessKeyAvailable(String processKey) {
        Long count = modelMapper.selectCount(new LambdaQueryWrapper<WfProcessModelEntity>()
                .eq(WfProcessModelEntity::getProcessKey, processKey));
        if (count != null && count > 0) {
            throw new WorkflowDesignException("流程标识已存在");
        }
    }

    private void validatePage(int page, int pageSize) {
        if (page < 1) {
            throw new WorkflowDesignException("page 必须是大于等于 1 的整数");
        }
        if (pageSize < 1 || pageSize > MAX_PAGE_SIZE) {
            throw new WorkflowDesignException("pageSize 必须是 1 到 100 的整数");
        }
    }

    private void validateStatusFilter(String status) {
        if (status == null || status.isBlank()) {
            return;
        }
        String value = status.trim();
        if (!DRAFT.equals(value) && !PUBLISHED.equals(value) && !SUSPENDED.equals(value)) {
            throw new WorkflowDesignException("status 只能是 draft、published、suspended");
        }
    }

    private String normalizeProcessKey(String processKey) {
        if (processKey == null || processKey.isBlank()) {
            throw new WorkflowDesignException("流程标识不能为空");
        }
        String value = processKey.trim();
        if (!PROCESS_KEY.matcher(value).matches()) {
            throw new WorkflowDesignException("流程标识须以字母或下划线开头，只能包含字母、数字、下划线和连字符，最长 64");
        }
        return value;
    }

    private String normalizeName(String name) {
        if (name == null || name.isBlank()) {
            throw new WorkflowDesignException("流程名称不能为空");
        }
        String value = name.trim();
        if (value.length() > 200) {
            throw new WorkflowDesignException("流程名称最长 200");
        }
        return value;
    }

    private String normalizeDescription(String description) {
        if (description == null) {
            return "";
        }
        String value = description.trim();
        if (value.length() > 500) {
            throw new WorkflowDesignException("流程说明最长 500");
        }
        return value;
    }

    private String requireXml(String xml) {
        if (xml == null || xml.isBlank()) {
            throw new WorkflowDesignException("BPMN XML 不能为空");
        }
        return xml;
    }

    private String requireUserId() {
        CurrentUser currentUser = SecurityUtils.getCurrentUser();
        if (currentUser == null || currentUser.userId() == null || currentUser.userId().isBlank()) {
            throw new WorkflowDesignException(401, "未认证或令牌已失效");
        }
        return currentUser.userId();
    }

    private String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value;
    }

    private LocalDateTime now() {
        return LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS);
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
