# 时序图设计文档（设置前置功能项 / 全局时序图）

| 项 | 内容 |
| --- | --- |
| 项目 | 航空试验设计平台 |
| 落点服务 | aircraft-service（8083，包 `com.aed.aircraft`） |
| 日期 | 2026-10-24（2026-10-25 用户审核确认，见第六章） |
| 状态 | 已审核 |
| 依据 | 旧系统 MapleTR4J「试验视图规划」场景第 6/7 标签页（场景 gid=e71b2756）；本域为《test-planning-design.md》未决问题 9「统计与时序图」的落地 |

## 范围

- 图管理：全局时序图列表、查图、功能项选择列表、加前置关系（`/beforeFunTest`）、删线（`/removeFunItem`）。
- 飞机状态总表：查询、第三方同步（Mock client 保留接入点）。
- 开工条件计算（`/countDirgram`）：第三方装机清单与 AO 记录均以 Mock client 实现。

## 非范围（明确排除）

- 功能项时序图 tab（旧 `/getNodeLinkArr`，GoJS）、功能点时序图（`TPRD_T_POINTFUNITEM_SORT`）。
- 旧死接口 `/isExitsNoSeq`；总装表装机数量编辑 `/updateAirStatusNumber`（后续迭代）。
- 正式前端页面与菜单（本次仅交付 `docs/test-pages/timing-diagram.html` 测试页）。
- mermaid 渲染与 BLOB 存储（新系统返回结构化数据，渲染职责移交前端）。

---

## 一、旧系统结构挂接结论

本域无树，核心是「机型架次 → 图组 → 节点 → 连线」四级挂接链：

```
TPRD_T_AC_SORTIE(GID, MODEL_ID, SORTIE)         机型-架次组
  └─1:N─ TPRD_T_DIAGRAM_GROUP(GID, AC_SORTIE_ID)  图组（图断开时拆为多组）
          └─1:N─ TPRD_T_DIAGRAM_GROUP_LINK(GID, GROUP_GID, FUNITEM_ID)  节点
                  └─ TPRD_T_DIAGRAM_GROUP_LINK_LINE(FROM_LINK_ID, TO_LINK_ID, 冗余 FROM/TO_FUNITEM_ID)  连线
```

- **方向语义（关键）**：`LINE.FROM_LINK_ID = 当前功能项节点`，`TO_LINK_ID = 前置功能项节点`；渲染方向为 **前置 → 当前**（旧 mermaid 写 `TO_LINK_ID --> FROM_LINK_ID`，证据 `FunctionItemServiceImpl.java:3300`、`insertAdjacencyNode` `FunctionConstraintMapper.xml:231-233`）。
- 功能项来源是库表 `TPRD_T_FUNTESTITEM`（join `TPRD_T_PRDTESTITEM` 取 MODELID，过滤 `RELEASESTATE='1'` + `VALID IS NOT NULL`，架次范围由 `VALID` 字符串在 Java 内存解析，证据 `FunctionConstraintMapper.xml:189-216`、`FunctionItemServiceImpl.java:2805-2819`）。
- 节点唯一性：同一功能项在同一（机型,架次）下只有一个节点（加关系时按 `FUNITEM_ID` 查已有节点，证据 `getDiagramGroupLink` xml:44-53）。
- 图组不唯一：图不连通时拆为多个组（删线四情形之「拆图」），查图返回该架次全部组的并集。

**新系统简化（与旧结构差异）**：

1. 取消 `TPRD_T_AC_SORTIE` 中间表——`aircraft_diagram_group` 直接带 `model_id + sortie`。
2. 丢弃 `LINK.PREVIOUS_NODE/NEXT_NODE` 顺序链（旧系统仅建组首对节点写入、无任何读方，实质废弃）。
3. 废弃 `MARK_DOWN_STR` BLOB 存储（旧方案为性能 workaround 且半坏：`AC_SORTIE.MARK_DOWN_STR` 列不存在导致「计算后时序图」线上 ORA-00904）——改为动态计算返回结构化 nodes+edges。
4. `GROUP.NAME` 不迁移（旧库 5 行全空，代码从未写入）。

---

## 二、数据模型

### 2.1 总体约定

沿用 crud-business 范式：表名 snake_case；主键 `id CHAR(36) NOT NULL DEFAULT (REPLACE(UUID(), '-', ''))`（32 位无横杠 UUID）；每列中文注释；时间 `DATETIME`；审计列 `created_at` + `created_by`；关联主键列 `CHAR(36)`。

### 2.2 aircraft_diagram_group 时序图组表（一个连通分量为一个组）

| 列 | 类型 | 说明 |
| --- | --- | --- |
| id | CHAR(36) PK | 时序图组ID(UUID) |
| model_id | CHAR(36) NOT NULL | 机型ID |
| sortie | INT NOT NULL | 架次 |
| created_at | DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP | 创建时间 |
| created_by | CHAR(36) NULL | 创建人ID |

索引：`KEY idx_diagram_group_model_sortie (model_id, sortie)`

### 2.3 aircraft_diagram_node 时序图节点表（功能项在时序图中的节点）

| 列 | 类型 | 说明 |
| --- | --- | --- |
| id | CHAR(36) PK | 时序图节点ID(UUID) |
| diagram_group_id | CHAR(36) NOT NULL | 时序图组ID |
| fun_test_item_id | CHAR(36) NOT NULL | 功能项ID（aircraft_fun_test_items.id） |
| startup_satisfied | TINYINT NULL | 开工条件是否满足（1=满足/0=不满足/NULL=未计算；计算后落库，图变更时重置为 NULL） |
| created_at / created_by | — | 审计列 |

索引：`KEY idx_diagram_node_group (diagram_group_id)`、`KEY idx_diagram_node_fun_item (fun_test_item_id)`

### 2.4 aircraft_diagram_line 时序图连线表（边方向：to=前置 → from=当前）

| 列 | 类型 | 说明 |
| --- | --- | --- |
| id | CHAR(36) PK | 时序图连线ID(UUID) |
| diagram_group_id | CHAR(36) NOT NULL | 时序图组ID |
| from_node_id | CHAR(36) NOT NULL | 当前功能项节点ID |
| to_node_id | CHAR(36) NOT NULL | 前置功能项节点ID |
| from_fun_test_item_id | CHAR(36) NOT NULL | 当前功能项ID（冗余，便于前置列表查询） |
| to_fun_test_item_id | CHAR(36) NOT NULL | 前置功能项ID（冗余，便于前置列表查询） |
| created_at / created_by | — | 审计列 |

索引：`KEY idx_diagram_line_group (diagram_group_id)`、`KEY idx_diagram_line_from (from_node_id)`、`KEY idx_diagram_line_to (to_node_id)`

约束（service 层保证，不建 DB 约束）：同一功能项在同一（机型,架次）下仅一个节点；同组内同一方向（from_fun_test_item_id, to_fun_test_item_id）仅一条线；允许反向线与环（与旧库数据兼容）。

### 2.5 aircraft_air_status_template 飞机状态模板表（旧 TPRD_T_FUNTESTITEM_AST）

| 列 | 类型 | 说明 |
| --- | --- | --- |
| id | CHAR(36) PK | 状态模板ID(UUID) |
| name | VARCHAR(100) | 状态名称 |
| code | VARCHAR(100) | 状态编码（计算时与总装表 XH 匹配） |
| sort | INT | 排序 |
| created_at / created_by | — | 审计列 |

### 2.6 aircraft_fun_item_air_status 功能项飞机状态关联表（旧 TPRD_T_FUNTESTITEM_ASD，功能项的状态需求）

| 列 | 类型 | 说明 |
| --- | --- | --- |
| id | CHAR(36) PK | 关联ID(UUID) |
| template_id | CHAR(36) | 状态模板ID（aircraft_air_status_template.id） |
| fun_test_item_id | CHAR(36) | 功能项ID |
| status | VARCHAR(10) | 状态（计算时只取 status='F' 的有效需求） |
| air_number | INT | 装机数量（需求装机数，计算时与总装表 AJSL 消减） |
| remark | VARCHAR(200) | 备注 |
| created_at / created_by | — | 审计列 |

索引：`KEY idx_fun_item_air_status_fun_item (fun_test_item_id)`（计算时按功能项查需求）、`KEY idx_fun_item_air_status_template (template_id)`

> 旧 ISUSERING/ISLOADING 两列语义不明，经用户确认**取消**，不迁移。

### 2.7 aircraft_air_status_sync 飞机状态总装同步表（旧 TPRD_T_FUNTESTITEM_ASD_SYNC，第三方装机清单落地）

| 列 | 类型 | 说明 |
| --- | --- | --- |
| id | CHAR(36) PK | 同步记录ID(UUID) |
| jxbm | VARCHAR(10) | 机型编码（=机型 code，旧 TPR_M_PRODUCTMODEL.CODE1） |
| mc | VARCHAR(50) | 名称 |
| xh | VARCHAR(40) | 序号（飞机状态编号，计算时与状态模板 code 匹配） |
| th | VARCHAR(40) | 图号 |
| llsl | VARCHAR(20) | 理论数量 |
| ajsl | VARCHAR(20) | 实际数量（计算时 parse 为 int） |
| jxjc | VARCHAR(20) | 机型架次 |
| created_at | DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP | 创建时间 |

索引：`KEY idx_air_status_sync_jxbm_jxjc (jxbm, jxjc)`（同步时按 (jxbm,jxjc) 全量刷新，旧 `deleteAirStatusByJXBMandJXJC`）

### 2.8 旧表 → 新表字段映射

| 旧列 | 新列 | 说明 |
| --- | --- | --- |
| TPRD_T_DIAGRAM_GROUP.GID | aircraft_diagram_group.id | |
| AC_SORTIE_ID | (model_id + sortie 内联) | 取消中间表 |
| MODELID | model_id | |
| NAME | — | 不迁移（旧系统从未写入） |
| MARK_DOWN_STR | — | 不迁移（动态计算） |
| CREATEDATE | created_at | |
| LINK.GID | aircraft_diagram_node.id | |
| LINK.GROUP_GID | diagram_group_id | |
| LINK.FUNITEM_ID | fun_test_item_id | 旧 VARCHAR2(100) → 新 CHAR(36)，旧值不复用 |
| LINK.PREVIOUS_NODE / NEXT_NODE | — | 不迁移（废弃） |
| —（旧为 AC_SORTIE.MARK_DOWN_STR 计算结果落库） | aircraft_diagram_node.startup_satisfied | 新增列，承载「计算后落库」意图（旧落库目标列不存在，线上从未生效） |
| LINE.GID | aircraft_diagram_line.id | |
| LINE.FROM_LINK_ID / TO_LINK_ID | from_node_id / to_node_id | |
| LINE.FROM_FUNITEM_ID / TO_FUNITEM_ID | from_fun_test_item_id / to_fun_test_item_id | 冗余保留（旧前置列表按 FROM_FUNITEM_ID 查询） |
| AST.ID/NAME/CODE/SORT | aircraft_air_status_template.id/name/code/sort | |
| ASD.ID/TEMPLATEID/ITEMID/STATUS/AIR_NUMBER/REMARK | aircraft_fun_item_air_status.* | ISUSERING/ISLOADING 取消不迁移（用户确认） |
| ASD_SYNC.GID/JXBM/MC/XH/TH/LLSL/AJSL/JXJC/CREATED_DATE | aircraft_air_status_sync.* | AJSL/LLSL 保持字符串（与第三方 payload 一致，计算时 parse） |
| TPRD_T_AC_SORTIE | — | 不建表（见第一节） |
| TPRD_T_AO_ECUTION_RECORD | — | 不建表（Mock client 直返，见 3.9） |

### 2.9 DDL 落地方式

`sql/migrate_20261025_add_timing_diagram.sql`（幂等 `CREATE TABLE IF NOT EXISTS` + 权限点种子）+ 同步 `sql/schema_mysql.sql`（权威脚本）+ `sql/test_data.sql`（DELETE 清理 + 固定 32 位 UUID 种子）。

---

## 三、API 契约

### 3.0 通用约定

- 前缀 `/api/v1/diagrams`，单 Controller `AircraftDiagramController`。
- 返回 `ApiResponse<T>{success, data, message}`；失败时 HTTP 200 + `success:false` + 中文 message（非法参数校验抛 `IllegalArgumentException`，Controller catch 转 fail）。
- 认证：`Authorization: Bearer <token>`；接口级权限 `@PreAuthorize`，权限点 `diagram:query / diagram:add / diagram:delete / diagram:calculate`。
- 测试页直连网关 8080 跨域，由网关 globalcors 处理（落地清单）。

### 3.1 接口总览

| 接口 | 方法 | 权限 | 旧接口/旧功能 |
| --- | --- | --- | --- |
| /api/v1/diagrams | GET | diagram:query | 全局时序图列表（TVD_LIST_AC_SORTIE） |
| /api/v1/diagrams/graph | GET | diagram:query | getDiagramInfoByModelId（status=1/2） |
| /api/v1/diagrams/fun-test-items | GET | diagram:query | getFunTestItemByModelIdAndSortie |
| /api/v1/diagrams/lines | POST | diagram:add | beforeFunTest |
| /api/v1/diagrams/lines/{lineId} | DELETE | diagram:delete | removeFunItem |
| /api/v1/diagrams/air-status | GET | diagram:query | 飞机状态总表（TVD_AIR_SYNCLIST） |
| /api/v1/diagrams/air-status/sync | POST | diagram:calculate | getAirStatusInfo（第三方同步，Mock） |
| /api/v1/diagrams/startup-conditions/calculate | POST | diagram:calculate | countDirgram |

### 3.2 GET /api/v1/diagrams 全局时序图列表

- 参数：`modelId`（必填）
- 返回：`data = [{sortie, groupCount, nodeCount, lineCount}]`（按 group 的 sortie 分组统计；无图数据的架次不出现——与旧列表的差异见未决问题 9）
- 错误：「机型ID不能为空」

### 3.3 GET /api/v1/diagrams/graph 查图

- 参数：`modelId`（必填）、`sortie`（必填）、`withStartupStatus`（可选，默认 false）
- 返回：`data = {nodes:[{nodeId, funTestItemId, name, code, version, groupId, satisfied?}], lines:[{lineId, fromNodeId, toNodeId, fromFunTestItemId, toFunTestItemId, groupId}]}`（该架次全部组的并集；`satisfied` 仅 withStartupStatus=true **且已计算**时返回 true/false，未计算时不返回该字段，来自**已落库**的 node.startup_satisfied）
- 规则：节点关联 `aircraft_fun_test_items` 取 name/code/version；withStartupStatus=true 时读落库结果，**不重新计算**——替代旧 status=2 读 AC_SORTIE.MARK_DOWN_STR 的坏路径
- 错误：「机型ID不能为空」「架次必须是数字」

### 3.4 GET /api/v1/diagrams/fun-test-items 功能项选择列表

- 参数：`modelId`（必填）、`sortie`（必填）、`name`（可选，模糊）
- 返回：`data = [{funTestItemId, name, code, version, sortieRange, itemName}]`
- 规则：复用 `AircraftFunTestItemDomainService.listFunTestItems`（modelId + releaseState='released'——新库为 ENUM('draft','released')，对应旧 RELEASESTATE='1'）过滤 `validity IS NOT NULL`，再在内存按架次范围过滤：validity 为纯数字时相等；含 `-` 时按 `left <= sortie <= right` 解析（修复旧代码多位数单值走 split 崩溃的问题，见未决问题 8）；按 all_sort 排序；name 可选模糊过滤（名称/编号）
- 错误：「输入的架次不是数字！」（sortie 非数字）；「数据库中的架次范围不正确，拆分架次范围时出现异常！」（范围解析失败，旧消息保留）

### 3.5 POST /api/v1/diagrams/lines 加前置关系（旧 beforeFunTest）

- 参数：`{modelId, sortie, funItemId, beforeFunItemId}`
- 校验顺序（后端，旧系统缺失、本次补齐）：
  1. 四参数非空 → 「机型/架次/功能项/前置功能项不能为空」；sortie 非数字 → 「架次必须是数字」
  2. `funItemId == beforeFunItemId` → 「前置功能项不能是当前功能项！」（旧仅前端拦截）
  3. 两个功能项均须存在于 `aircraft_fun_test_items` 且 `model_id` 与参数一致 → 「功能项不存在！」/「功能项与机型不匹配！」（旧仅校验当前功能项，机型由功能项 MODEL 列推断；新显式传 modelId 并双向校验）
  4. 重复边：该（机型,架次）下已存在 `from=funItemId, to=beforeFunItemId` 的同向线 → 「该前置关系已存在！」（旧可重复插边）
- 业务分支（@Transactional）：
  - A. 两节点均不在该（机型,架次）任何组 → 新建 group + 2 个 node + 1 条 line
  - B. 同组 → 仅插 line
  - C. 分属不同组 → **前置组并入当前组**（前置组 node/line 的 group_id 改指当前组、删除前置组）→ 插 line。旧代码此分支线上从未成功（convertMarkDown 空列表取 get(0) 抛异常回滚），新实现按意图语义，见未决问题 2
  - D. 一方在组 → 为不在组的一方建 node 入该组 → 插 line
- 图变更规则：加关系成功后，该（机型,架次）全部节点的 `startup_satisfied` 重置为 NULL（图已变化，需重新计算）
- 返回：操作后该（机型,架次）的图快照（与 3.3 同构）
- 错误：系统异常 → 「操作失败！」

### 3.6 DELETE /api/v1/diagrams/lines/{lineId} 删线（旧 removeFunItem）

- 参数：`lineId`（path）
- 规则（@Transactional，旧语义四情形）：
  1. 线不存在 → 「连线不存在！」
  2. 取线（startNode=fromNodeId、endNode=toNodeId、groupId），删除该线
  3. 组内余下 nodes+lines 建无向邻接表；DFS(startNode) → startSet；rest = 全节点 − startSet；rest 非空则 DFS(endNode) → endSet
  4. 四情形：
     - a. rest≠∅ 且（一边仅 1 节点 且 另一边 >1）→ 删除孤立节点（1 节点那侧）
     - b. 两边都仅 1 节点 → 删除整组（group + 组内全部 node）
     - c. rest=∅（删线后仍连通）→ 无额外操作
     - d. 其他（两子集均 >1）→ startSet 的 node 及其 line 迁入新建 group（拆图）
- 图变更规则：删线成功后，该（机型,架次）全部节点的 `startup_satisfied` 重置为 NULL
- 返回：操作后该（机型,架次）的图快照（与 3.3 同构）
- 错误：系统异常 → 「操作失败！」

### 3.7 GET /api/v1/diagrams/air-status 飞机状态总表

- 参数：`modelCode`（必填，机型 code）、`sortie`（必填）
- 返回：`data = [{id, jxbm, mc, xh, th, llsl, ajsl, jxjc}]`（aircraft_air_status_sync where jxbm=modelCode and jxjc=sortie）
- 错误：「机型编号不能为空」「架次必须是数字」

### 3.8 POST /api/v1/diagrams/air-status/sync 第三方同步（Mock）

- 参数：`{modelCode, sortie}`
- 规则（@Transactional）：调 `AirStatusSyncClient.fetchAirStatusList(modelCode, sortie)`（Mock：内置数据；真实实现预留 POST `AIR_STATUS_URL`，header `{AIR_STATUS_TOKEN_KEY: AIR_STATUS_TOKEN}`，body `{platype, plano}`，返回 `{success:"true", content:[{jxbm,mc,xh,th,llsl,ajsl,jxjc}]}`）→ 按 (jxbm,jxjc) 全量 delete+insert → 「操作成功！飞机状态数据同步成功！」
- 预留错误：「通知功能无法连接其他系统,请通知管理员」「请求失败，对方系统返回的状态为false」

### 3.9 POST /api/v1/diagrams/startup-conditions/calculate 开工条件计算（旧 countDirgram）

- 参数：`{modelId, sortie, isNew}`（isNew='1' 先同步）
- 规则（@Transactional，**计算结果落库**到 node.startup_satisfied，再返回）：
  1. 参数校验；取机型 code（旧 `TPR_M_PRODUCTMODEL.CODE1`）与架次
  2. isNew='1' → 执行 3.8 同步
  3. AO = `AoRecordClient.fetchAoRecords(modelCode, sortie)`（Mock：内置数据，含 FUNCODE 等；旧 `gerAoLitByModelAndSortie`）——为空 → 「当前架次的机型中，AO记录为0，无法进行图计算」
  4. 总装表 = sync 表（jxbm+jxjc）——为空 → 「当前架次的机型中，飞机状态总装信息为0，无法进行图计算」
  5. 逐节点判定（旧 processLists 语义，判定方向忠实复刻）：
     - 取该功能项的飞机状态需求（aircraft_fun_item_air_status join template，**只取 status='F' 的有效需求**）；无有效需求或无状态编码/数量 → 不合格
     - 每条需求：总装表中找 `xh == 状态模板.code` 的行；无 → 不合格；`n3 = ajsl − air_number`；`n3 <= 0` → 该状态合格；`n3 > 0` → 不合格
     - 全部状态合格后：AO 记录中找 `FUNCODE == 功能项.code`；无 → 不合格
     - 通过 → satisfied=true
  6. 该（机型,架次）全部节点的 `startup_satisfied` 落库（含新加节点）；计算后图快照经 3.3（withStartupStatus=true）读取
- 消耗语义（用户已确认，按意图语义定稿）：**每功能项独立对照总装表初始快照、AO 仅匹配不消耗**——旧代码为混合语义（n3>0 时 AJSL 改写因共享 Map 变异跨功能项生效、n3<=0 行移除因局部变量重绑定不生效、AO removeAll 跨功能项生效），不照搬
- 返回：`data = {nodes, lines}`（含 satisfied，即本次落库结果）

### 3.10 落地约定（类文件清单）

```
com.aed.aircraft
├── entity/  DiagramGroupEntity、DiagramNodeEntity、DiagramLineEntity、
│            AirStatusTemplateEntity、FunItemAirStatusEntity、AirStatusSyncEntity
├── mapper/  对应 6 个 Mapper（extends BaseMapper<T>）
├── client/  AirStatusSyncClient、AoRecordClient（Mock，仿 ModelStructureSyncClient）
├── dto/     DiagramGraphData、DiagramNodeItem、DiagramLineItem、DiagramSortieSummary、
│            FunTestItemPickerItem、AirStatusSyncRecord、AddLineRequest、CalculateRequest
├── service/ DiagramDomainService（加关系分支/删线四情形/计算/同步）
└── controller/ AircraftDiagramController（8 接口，@PreAuthorize + @CrossOrigin 兜底）
docs: services/aircraft-service/docs/api/aircraft-service/07-时序图接口.md
```

---

## 四、前端页面结构（测试页）

正式前端本次不构建，交付单文件测试页 `docs/test-pages/timing-diagram.html`（零依赖：原生 JS + SVG，浏览器直接打开，直连网关 8080）。

### 4.1 功能分区

- 顶栏：模式切换（MOCK/API）、机型下拉、架次下拉、登录按钮与状态（API 模式）
- 左栏：功能项搜索框（名称/编号模糊，防抖）+ 选择列表（单选当前项、复选框/单选前置项）
- 中部：画布视觉与交互**复刻前端 `FunItemSequenceSample`**（`air_test_web_ai/src/test-planning/components/fun-item-sequence-sample.tsx`）——白色卡片节点（名称/编号/版本 + 阴影，132×58，选中连线端点或拖线时高亮 involved 态）、蓝色系连线（#3479C5 箭头 + 中部「前置」标签芯片 + 透明点击热区）、节点**右侧中部端口**、橙色对齐参考线（#E39B2B）、wire 虚线预览、连线选中详情面板（前置 → 当前 + 删除按钮）；satisfied 以节点右上角绿点徽标呈现。布局保留本域需求：**图组按节点数降序从左到右**（图变更后自动重排），组内自上而下分层 + 重心法排序（树形拓扑）；连线以射线法交于节点边框。交互：拖动节点（参考线 + 松手贴齐边缘/中线并提示）、「自动整理」恢复自动布局、从右侧端口拖到另一节点 = 加前置关系（拖出方为前置）、点击连线选中/点空白取消、单击节点设为当前功能项
- 右栏：操作面板（加前置关系按钮、前置关系列表 + 删除按钮）、信息提示区
- 底栏：飞机状态总表（表格 + 同步按钮）、开工条件计算按钮

### 4.2 数据 Provider 接口（双实现共用渲染层）

```js
provider.listDiagrams(modelId)                 // → [{sortie, groupCount, nodeCount, lineCount}]
provider.getGraph(modelId, sortie, withStartupStatus)
provider.listFunTestItems(modelId, sortie)
provider.addLine({modelId, sortie, funItemId, beforeFunItemId})
provider.deleteLine(lineId)
provider.getAirStatus(modelCode, sortie)
provider.syncAirStatus({modelCode, sortie})
provider.calculate({modelId, sortie, isNew})
```

- `MockDataProvider`：内存实现全部业务规则（自连/重复拦截、加关系四分支、删线四情形、计算判定），数据为内置样例（见 4.3）。
- `ApiDataProvider`：登录（POST /api/v1/auth/login，默认填 test_data.sql 测试账号）→ 存 token → fetch 上述接口，统一解包 `{success,data,message}`，失败弹层显示 message。
- 前端校验与后端一致：自连拦截提示「前置功能项不能是当前功能项！」（后端兜底）。

### 4.3 MOCK 数据设计

- 机型 2 个（含 code）、架次 1/2；功能项 10 个（validity 含 "1"、"1-2"、"2"，覆盖单值/区间/不匹配过滤）。
- 样例图（架次 1 共 3 个组）：g1 连通分量 5 节点 6 线（含一对双向线验证允许反向边；f6 液压仅一条桥边线）；g2/g4 各 1 个孤立节点（验证多组并集渲染）。架次 2 含 f8 独立组。
- 删线四情形演示路径：删双向线之一 → 情形 c（仍连通）；删桥边（航电←飞控）→ 情形 d（拆图）；删航电←液压线 → 情形 a（删孤立节点）；机型 B 先加 f9/f10 关系再删 → 情形 b（整组删）。
- 状态模板 4 条；功能项-状态关联含无状态需求样例（f7 环控——验证不合格路径）。
- 总装表 7 行（含无关状态编号样例）；AO 记录含 FUNCODE 缺失样例（GN-005——验证 AO 不合格路径）。
- 全部样例按 3.5/3.6/3.9 规则可达：自连被拦、重复被拦、并图（分支 C）、四情形删线、计算绿色/红色标记。

### 4.4 交付节奏

第一批只交付 MOCK 模式（用户审）；后端接口实现后切 API 模式（同一页面内切换开关）。

---

## 五、旧接口 → 新接口映射表

| 旧接口/功能 | 新接口 | 差异说明 |
| --- | --- | --- |
| beforeFunTest | POST /api/v1/diagrams/lines | 补自连/重复/存在性校验；modelId 显式传参；返回结构化图快照替代 mermaid 写库 |
| removeFunItem | DELETE /api/v1/diagrams/lines/{lineId} | 四情形语义等价（以意图为准） |
| getDiagramInfoByModelId(status=1) | GET /graph（withStartupStatus=false） | 结构化替代 BLOB |
| getDiagramInfoByModelId(status=2) | GET /graph（withStartupStatus=true） | 旧路径读不存在的列必报错，新路径动态计算 |
| getFunTestItemByModelIdAndSortie | GET /fun-test-items | 复用新功能项表；validity 复用作架次范围 |
| countDirgram | POST /startup-conditions/calculate | 不落库；第三方与 AO Mock |
| getAirStatusInfo（同步） | POST /air-status/sync | Mock client 保留接入点 |
| TVD_LIST_AC_SORTIE 列表 | GET /api/v1/diagrams | 按 group 统计；无空架次行 |
| TVD_AIR_SYNCLIST 总表 | GET /air-status | |
| openDiagramView(1/2)/rendering/openAirSYNCview | 测试页内对应操作 | 正式前端后续迭代 |

明确排除：`/getNodeLinkArr`（功能项时序图 tab）、`/isExitsNoSeq`（死接口）、`/updateAirStatusNumber`（后续迭代）、`deleteCompletelyFunTest` 的时序图清理（属功能项删除级联，后续迭代；当前建议删除功能项时校验时序图引用并阻断，沿用 crud-business「删除前 selectCount 校验引用」惯例）。

---

## 六、审核结论（2026-10-25 用户确认）

1. **validity 复用作架次范围**：确认。`aircraft_fun_test_items.validity` 直接承载旧 VALID 架次范围语义，不新增列。
2. **并图意图语义**：确认。两图组合并＝合并拓扑节点，前置组并入当前组（参考旧 removeFunItem 的图连通性算法思路）。
3. **计算后落库**：确认。计算结果落库到 `aircraft_diagram_node.startup_satisfied`（旧系统落库目标列不存在导致线上失败，新系统补全该意图）；查询 withStartupStatus=true 读落库结果、不重算；图变更（加/删关系）后重置为 NULL。
4. **processLists 消耗语义**：确认按意图语义——每功能项独立对照总装表初始快照、AO 仅匹配不消耗（计算只影响节点颜色，不做跨功能项数量消减）。
5. **ASD STATUS 过滤**：按新架构语义——计算时只取 `status='F'` 的有效状态需求。
6. **AO 记录不建表**：确认，Mock client 直返。
7. **GROUP.NAME 不迁移**：确认。
8. **VALID 多位数单值解析修复**：确认，按「纯数字=相等、含'-'=区间」解析。
9. **列表无空架次行**：确认。
10. **is_using/is_loading**：取消字段，不迁移。

---

## 附：旧系统关键证据路径

- 加前置关系：`MapleTR4J_springboot/mapletr4j-pro132/.../functionItem/service/impl/FunctionItemServiceImpl.java:2558-2745`
- 删线四情形：同文件 `:2835-2952`（DFS `:3164-3172`）
- 开工条件计算：同文件 `:2956-3142`（processLists `:3331-3457`）
- 架次范围解析：同文件 `:2786-2832`
- 图相关 SQL：`.../resources/mapper132/functionItem/FunctionConstraintMapper.xml:44-311`
- 第三方同步：`.../phase2/service/impl/AirStatusApplicationServiceImpl.java:75-143`、`AirStatusApplicationMapper.xml:6-47`
- 前端：`Web/Web/projects/h132/timingDiagram/js/funTestItemSortie.js`（263-334 加关系+自连拦截、373-427 删线）、`functionTimingDiagram.html`（mermaid 渲染）、`Web/Web/static/js/tdmproduct/design/testitem/testItemPlan.js:4050-4123`（4 事件）
- 场景配置：`MapleTR4J_springboot/场景配置-试验视图规划-e71b2756.json:613-800`
- 旧库结构（Oracle 19.3 实库取证 2026-10-24）：`TPRD_T_DIAGRAM_GROUP / TPRD_T_DIAGRAM_GROUP_LINK / TPRD_T_DIAGRAM_GROUP_LINK_LINE / TPRD_T_AC_SORTIE / TPRD_T_FUNTESTITEM / TPRD_T_FUNTESTITEM_AST / TPRD_T_FUNTESTITEM_ASD / TPRD_T_FUNTESTITEM_ASD_SYNC / TPRD_T_AO_ECUTION_RECORD`
