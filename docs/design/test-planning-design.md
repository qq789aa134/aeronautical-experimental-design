# 试验视图规划 设计文档

> 项目：aeronautical-experimental-design
> 落点服务：`services/aircraft-service`（包 `com.aed.aircraft`）
> 文档日期：2026-10-17
> 状态：设计稿（本文件只做设计，不含实现代码）
> 依据：旧系统 MapleTR4J_springboot 源码、菜单接口清单（`菜单接口清单-试验视图规划.md`）、运行时 TPC_BRC_NAVLEVEL 层级配置查询结果（只读，已查证）；新系统现有代码与规范（`CLAUDE.md`、`docs/数据库表清单.md`、`03-结构部件接口.md`、`sql/schema_mysql.sql`）
> 不确定或未查证的业务规则一律标注「**需人工确认**」，汇总见第六章。

**范围**（本期）：树查询、试验项（增删改查 + 发布/撤回）、功能项（增删改查 + 发布/撤回 + 排序）、功能点（增删改查 + 排序），共约 22 个接口。
**非范围**：检测委托域、PDF 导出、AO（架次执行）记录、飞机状态/维保域、需求与需求变更域、功能项模板/复用、统计与时序图，均不在本设计内（详见 5.2）。

---

## 一、树挂接结论（旧系统证据）

### 1.1 旧树配置实证（TPC_BRC_NAVLEVEL，NAVID = 44e62a62-3fd9-4c23-bf9a-343248740e02）

旧菜单「试验视图规划」（SYSTGH）打开场景「试验验证项管理」（APP_SCENE，GID = `e71b2756-2aa5-4144-89ce-1b74f59b0d04`，CODE `TVD_APP_TESTITEMPLAN`），使用场景树视图 `TVD_TREE_TESTVERITEM`。其四个层级的运行时配置（已从运行时库查询确认）如下：

| 层级 | 层级 GID | PARENTID | 数据表 TABLENAME | 挂接键 PARENTFIELD | 数据服务 DATASERVICE | 排序 SORTFIELD |
| --- | --- | --- | --- | --- | --- | --- |
| 型号层级 | 16a3d73c-f4e0-4145-9998-3d8a4987e84d | 44e62a62（导航根） | TPR_M_PRODUCTMODEL | （空） | `ModelPartRevData` | CREATED asc |
| 零部件层级 | 576b9fc5-1274-49c6-828f-4c2c40867ecd | 16a3d73c（型号层级） | X_PART_REVISION | **MODELID** | `MaxVersionData` | CREATED desc |
| 试验项层级 | f24662f3-6bc5-4e0e-b9f7-7d1dc8d78ab9 | **576b9fc5（零部件层级）** | TPRD_T_PRDTESTITEM | **PRODUCTID** | （空 → 通用 SQL 加载器） | SINDEX asc |
| 功能项层级 | 3faf3775-7c3d-4db8-964f-548626b1a06a | f24662f3（试验项层级） | TPRD_T_FUNTESTITEM | **ITEMID** | （空 → 通用 SQL 加载器） | SINDEX asc |

补充配置事实：

- 零部件层级 `LEVELTYPE=3`（自包含），`SELFINCLUDEPARENTID=PARTPARTID`，即部件下可继续挂子部件（对应新系统 `aircraft_models_part.parent_id` 自关联）。
- 树运行时机制：树根由 `ModelRootTree`（`tdm/product/tdmproduct-realize/.../tree/productcommon/ModelRootTreeServiceImpl.java`，IoC 名 `ModelRootTree`）按场景参数 `ModelId` 生成单一机型根节点；逐层由 `TreeLevelDispath` 分发器（`PartRevTreeLevelInstanceDataServiceImpl.java`）读取 `TPC_BRC_NAVLEVEL.DATASERVICE`：**配置了 IoC 名则调用对应数据服务，为空则走通用 SQL 加载器**（`mapletr4j-dmt/.../treeview/v2/service/runtime/DMTBRCLevelInstanceDataServiceImpl.java`：`select * from 表 where 1=1 + 过滤条件 + PARENTFIELD='点击父节点GID'` + 排序）。

### 1.2 型号 → 零部件：复用新系统现有两张表

- 旧系统零部件层展示的是 **X_PART_REVISION 的「最新已发布版本」**：`MaxVersionDataServiceImpl.java` 过滤 `isRevision=0`、取每部件 `getLastPartVision()` 最新发布版，并只保留 `CUTVERSION` 等于该机型最大值的版本行；节点 GID = 部件版本 GID，节点类型 `NodeType="PartRev"`。另一变体 `ModelPartRevData`（配置在型号层级上）展示全部已发布版本（本菜单实际由 MaxVersionData 承担部件层加载）。
- 新系统结构部件表 `aircraft_models_part` **没有版本概念**，树直接挂结构部件节点。旧「零部件节点 = 部件版本」到新「零部件节点 = 结构部件」的简化需人工确认是否可接受（见第六章第 10 条）。

**结论**：新树前两层为：机型（`aircraft_models`，树根 = 当前选定机型）→ 结构部件（`aircraft_models_part`，按 `parent_id` 自关联展开），两表均复用，不新建。

### 1.3 试验项挂接结论（核心问题）：**挂在「零部件」下，不挂在型号下**

证据链（三层印证）：

1. **树配置层**：试验项层级的 `PARENTID` 指向零部件层级 GID（576b9fc5-…），挂接键 `PARENTFIELD=PRODUCTID`（不是 MODELID）；旧表 `TPRD_T_PRDTESTITEM` 同时有 `MODELID` 与 `PRODUCTID` 两列，**树挂接用 PRODUCTID**。
2. **数据服务层**：`MaxVersionData` 把零部件节点 GID 设为 `X_PART_REVISION.GID`（NodeType=`PartRev`），因此试验项树节点的父 ID 是"零部件版本 GID"。
3. **前端新增逻辑**（`Web/Web/static/js/tdmproduct/design/testitem/testItemPlan.js` `addTestItem`）：选中节点必须是零部件节点（`treeNodeId = currTreeNode.GID`，注释「根据零部件ID获取零部件有效性」），新建试验项时写入：
   - `productId = treeNodeId`（= 零部件版本 GID，挂接键）
   - `modelId = 场景参数 ModelId`（= 型号 GID，仅用于机型维度过滤）
   - 初始值：`checkState='99'`（草稿）、`itemState=0`、`releaseState=0`、`version='1.0'`

**新系统外键设计**：

- `aircraft_test_items.part_id` → `aircraft_models_part.id`（树挂接键，NOT NULL）；
- `aircraft_test_items.model_id` → `aircraft_models.id`（机型冗余列，NOT NULL，由所属部件自动带出，用于按机型过滤与一致性校验）。

### 1.4 试验项 → 功能项

- 树配置：功能项层级 `PARENTID` 指向试验项层级，挂接键 `PARENTFIELD=ITEMID`。
- 前端 `addFunctionItem`：选中节点为试验项，新建功能项写入 `itemId = 选中试验项 GID`、`model = 场景机型 GID`、`state='0'`、`checkState='99'`、`allSort=1`、`version='1.0'`。
- **新系统外键**：`aircraft_fun_test_items.test_item_id` → `aircraft_test_items.id`（NOT NULL）；`aircraft_fun_test_items.model_id` → `aircraft_models.id`（冗余）。

### 1.5 功能项 → 功能点（不在树上）

- 功能点不出现在树里，展示在功能项节点右侧 Tab（列表 `TVD_LIST_FUNCTIONITEMPOINT`）。
- 旧表为 `TPRD_T_POINTFUNITEM`（实体 `PointFunctionItemEntity.java`）：`FUNCTIONID` = 所属功能项 GID、`ITEMID` = 所属试验项 GID（冗余）、`POINTID` = 功能点定义 ID。
- **注意**：任务清单中提到的表 `TPRD_T_FUNCTIONPOINT` 与代码实际使用的 `TPRD_T_POINTFUNITEM` 不一致——菜单相关代码（前端释放逻辑、`updateTestValueFunPoint` 更新语句、发布流程键 `PointDataRelease`）全部指向 `TPRD_T_POINTFUNITEM`；`TPRD_T_FUNCTIONPOINT` 疑为需求侧的功能点定义表。**需人工确认**（第六章第 4 条）。
- **新系统外键**：`aircraft_fun_test_points.fun_test_item_id` → `aircraft_fun_test_items.id`（NOT NULL）；`aircraft_fun_test_points.test_item_id` → `aircraft_test_items.id`（冗余）。

### 1.6 旧树过滤与草稿可见性（仅记录，新系统处理待确认）

旧试验项层级 `FILTERCODE` 为：

```sql
TPRD_T_PRDTESTITEM.GID in (
  select gid from TPRD_T_PRDTESTITEM where decode(CHECKSTATE,null,'99',CHECKSTATE)='99' and createdby={@currUserId}
  union
  select gid from TPRD_T_PRDTESTITEM where decode(CHECKSTATE,null,'99',CHECKSTATE)!='99'
)
```

即：**草稿（未检入 99）仅创建人可见，其他状态全员可见**。新系统是否保留该可见性规则，与检入/检出机制一起待确认（第六章第 2 条）。

### 1.7 旧 → 新 层级对照表

| 树层级 | 旧数据源 | 新数据源 | 节点挂接键（新） |
| --- | --- | --- | --- |
| 1 型号 | TPR_M_PRODUCTMODEL（单机型根） | `aircraft_models`（复用） | 根节点，无父 |
| 2 零部件 | X_PART_REVISION 最新已发布版本 | `aircraft_models_part`（复用，无版本概念） | `parent_id` 自关联 |
| 3 试验项 | TPRD_T_PRDTESTITEM（PARENTFIELD=PRODUCTID） | `aircraft_test_items`（新表） | `aircraft_test_items.part_id` |
| 4 功能项 | TPRD_T_FUNTESTITEM（PARENTFIELD=ITEMID） | `aircraft_fun_test_items`（新表） | `aircraft_fun_test_items.test_item_id` |
| （右侧）功能点 | TPRD_T_POINTFUNITEM（FUNCTIONID） | `aircraft_fun_test_points`（新表） | `aircraft_fun_test_points.fun_test_item_id` |

---

## 二、数据模型

### 2.1 总体约定

- 沿用平台规范（`sql/schema_mysql.sql` 头部注释、`docs/数据库表清单.md` 第一章、`.claude/skills/crud-business/SKILL.md`）：
  - 主键 `id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', ''))`（32 位无横杠 UUID），实体 `String id` + `@TableId(type = IdType.ASSIGN_UUID)`；
  - 时间统一 `DATETIME`；每列带 `COMMENT`；
  - **状态列用 `ENUM`**（依据：`schema_mysql.sql`「业务状态使用 ENUM 便于前后端对齐」及表清单规范第 6 条）；旧系统数值状态（`RELEASESTATE='0'/'1'` 等）在新模型中收敛为 `ENUM('draft','released')`；
  - 审计列 `created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP` + `created_by CHAR(36) NULL`；
  - 关联主键列 `xxx_id CHAR(36)` 加索引 `KEY idx_<表>_<列>`。
- **命名说明**：本域三张新表采用 `aircraft_test_items`（试验项）/ `aircraft_fun_test_items`（功能项）/ `aircraft_fun_test_points`（功能点），按「模块前缀_业务名」规范统一为 `aircraft_*` 前缀，与 aircraft-service 现有表（`aircraft_models`、`aircraft_models_part` 等）一致（第六章第 12 条已决议，2026-10-20 统一改名）。
- 字段范围以「保留旧表单承载的业务字段 + 收敛状态模型」为原则；旧系统检入/检出（CHECKSTATE）、Activiti 流程字段（WORKFLOWID）、版本组（VER_GROUP_ID）不迁移；飞机状态/维保、附件、需求等排除字段见 2.5。

### 2.2 aircraft_test_items（试验项表）

```sql
CREATE TABLE IF NOT EXISTS aircraft_test_items (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '试验项主键ID(UUID)',
  model_id CHAR(36) NOT NULL COMMENT '所属机型ID(UUID)，由所属结构部件自动带出',
  part_id CHAR(36) NOT NULL COMMENT '所属结构部件ID(UUID)，树挂接键(旧PRODUCTID)',
  template_id CHAR(36) NULL COMMENT '来源试验项模板ID(UUID)，可空(模板库是否纳入需人工确认)',
  code VARCHAR(64) NULL COMMENT '试验项编号',
  name VARCHAR(128) NOT NULL COMMENT '试验项名称',
  description TEXT NULL COMMENT '试验项描述',
  type_id CHAR(36) NULL COMMENT '试验类型(字典表sys_dict主键ID，旧TYPEID口径需人工确认)',
  test_type VARCHAR(64) NULL COMMENT '试验类型编码(旧TESTTYPE)',
  test_method VARCHAR(255) NULL COMMENT '试验方法',
  test_environment VARCHAR(255) NULL COMMENT '试验环境',
  validity VARCHAR(50) NULL COMMENT '有效性',
  secret_level VARCHAR(20) NULL COMMENT '密级',
  version VARCHAR(20) NOT NULL DEFAULT '1.0' COMMENT '版本号(本期固定1.0，不提供升版)',
  release_state ENUM('draft', 'released') NOT NULL DEFAULT 'draft' COMMENT '发布状态：draft未发布/released已发布',
  approval_status VARCHAR(32) NOT NULL DEFAULT 'none' COMMENT '审批状态：none未进入审批/pending审批中/approved已通过/rejected已拒绝/cancelled已取消',
  workflow_instance_id VARCHAR(64) NULL COMMENT '当前关联的流程实例ID（Flowable 生成）',
  sindex INT NULL COMMENT '排序号(同一结构部件下列表内排序，升序，空值在前)',
  created_by CHAR(36) NULL COMMENT '创建人用户ID(UUID)',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  released_by CHAR(36) NULL COMMENT '发布人用户ID(UUID)',
  released_at DATETIME NULL COMMENT '发布时间',
  KEY idx_aircraft_test_items_model (model_id),
  KEY idx_aircraft_test_items_part (part_id),
  KEY idx_aircraft_test_items_release_state (release_state),
  KEY idx_aircraft_test_items_approval_status (approval_status)
);
```

### 2.3 aircraft_fun_test_items（功能项表）

```sql
CREATE TABLE IF NOT EXISTS aircraft_fun_test_items (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '功能项主键ID(UUID)',
  test_item_id CHAR(36) NOT NULL COMMENT '所属试验项ID(UUID)(旧ITEMID)',
  model_id CHAR(36) NOT NULL COMMENT '所属机型ID(UUID)(旧MODEL，冗余)',
  template_id CHAR(36) NULL COMMENT '来源功能项模板ID(UUID)，可空(旧FUNCTIONID，模板库需人工确认)',
  stage_id CHAR(36) NULL COMMENT '试验阶段ID(UUID)(旧STAGEID，口径需人工确认)',
  code VARCHAR(64) NULL COMMENT '功能项编号',
  name VARCHAR(128) NOT NULL COMMENT '功能项名称',
  description TEXT NULL COMMENT '功能项描述',
  test_type VARCHAR(64) NULL COMMENT '试验类型(旧TESTTYPE)',
  safety_precautions TEXT NULL COMMENT '安全注意事项(旧SAFETYPRECAUTIONS)',
  test_model VARCHAR(64) NULL COMMENT '试验模式(旧TESTMODEL，口径需人工确认)',
  distribution_unit CHAR(36) NULL COMMENT '实施单位(旧DISTRIBUTIONUNIT，发布时必填校验，数据源需人工确认)',
  validity VARCHAR(50) NULL COMMENT '有效性',
  secret_level VARCHAR(20) NULL COMMENT '密级',
  test_environment VARCHAR(255) NULL COMMENT '试验环境(旧TESTENVIRONMENT)',
  test_duration VARCHAR(64) NULL COMMENT '试验时长(旧TESTDURATION，类型需人工确认)',
  experimental_resources VARCHAR(255) NULL COMMENT '试验资源(旧EXPERIMENTALRESOURCES)',
  personnel_requirements VARCHAR(255) NULL COMMENT '人员要求(旧PERSONNELREQUIREMENTS)',
  preconditions VARCHAR(255) NULL COMMENT '前置条件(旧PRECONDITIONS)',
  version VARCHAR(20) NOT NULL DEFAULT '1.0' COMMENT '版本号(本期固定1.0，不提供升版)',
  release_state ENUM('draft', 'released') NOT NULL DEFAULT 'draft' COMMENT '发布状态：draft未发布/released已发布',
  sindex INT NULL COMMENT '排序号(同一试验项下列表内排序，升序，空值在前)',
  all_sort INT NULL COMMENT '全局序号(旧ALL_SORT，本期无对应接口，字段保留)',
  created_by CHAR(36) NULL COMMENT '创建人用户ID(UUID)',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  released_by CHAR(36) NULL COMMENT '发布人用户ID(UUID)',
  released_at DATETIME NULL COMMENT '发布时间',
  KEY idx_aircraft_fun_test_items_test_item (test_item_id),
  KEY idx_aircraft_fun_test_items_model (model_id),
  KEY idx_aircraft_fun_test_items_release_state (release_state)
);
```

### 2.4 aircraft_fun_test_points（功能点表）

```sql
CREATE TABLE IF NOT EXISTS aircraft_fun_test_points (
  id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '功能点主键ID(UUID)',
  fun_test_item_id CHAR(36) NOT NULL COMMENT '所属功能项ID(UUID)(旧FUNCTIONID)',
  test_item_id CHAR(36) NOT NULL COMMENT '所属试验项ID(UUID)(旧ITEMID，冗余)',
  point_id CHAR(36) NULL COMMENT '功能点定义ID(UUID)(旧POINTID，来源库需人工确认)',
  code VARCHAR(64) NULL COMMENT '功能点编号',
  name VARCHAR(128) NOT NULL COMMENT '功能点名称',
  target VARCHAR(500) NULL COMMENT '试验目标(旧TARGET)',
  content TEXT NULL COMMENT '试验内容(旧CONTENT)',
  note VARCHAR(255) NULL COMMENT '备注(旧NOTE)',
  bind_valid VARCHAR(50) NULL COMMENT '绑定有效性(旧BINDVALID，口径需人工确认)',
  sequences VARCHAR(64) NULL COMMENT '顺序(旧SEQUENCES，类型需人工确认)',
  description TEXT NULL COMMENT '描述(旧DESCRIPTION)',
  demand_id CHAR(36) NULL COMMENT '需求ID(UUID)(旧DEMANDID，需求域不在本期，字段保留)',
  validity VARCHAR(50) NULL COMMENT '有效性',
  secret_level VARCHAR(20) NULL COMMENT '密级',
  version VARCHAR(20) NOT NULL DEFAULT '1.0' COMMENT '版本号(本期固定1.0，不提供升版)',
  release_state ENUM('draft', 'released') NOT NULL DEFAULT 'draft' COMMENT '发布状态：draft未发布/released已发布',
  sindex INT NULL COMMENT '排序号(同一功能项下列表内排序，升序，空值在前)',
  created_by CHAR(36) NULL COMMENT '创建人用户ID(UUID)',
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  released_by CHAR(36) NULL COMMENT '发布人用户ID(UUID)',
  released_at DATETIME NULL COMMENT '发布时间',
  KEY idx_aircraft_fun_test_points_fun_test_item (fun_test_item_id),
  KEY idx_aircraft_fun_test_points_test_item (test_item_id),
  KEY idx_aircraft_fun_test_points_release_state (release_state)
);
```

### 2.5 旧 → 新 字段映射

映射来源：旧系统 JPA 实体（`tdm/product/tdmproduct-api/src/main/java/com/rainfe/tdm/product/api/domain/entity/design/`）。数据迁移脚本不在本文范围；映射表供后续迁移与字段口径核对使用（**需人工确认**迁移范围，第六章第 11 条）。

**（1）TPRD_T_PRDTESTITEM → aircraft_test_items（试验项）**

| 旧列 | 说明 | 新列 | 迁移说明 |
| --- | --- | --- | --- |
| GID | 主键 | id | UUID 重新生成（新系统 32 位无横杠） |
| PRODUCTID | 所属产品（零部件版本 GID） | part_id | 挂接键；迁移时需映射到新结构部件 ID |
| MODELID | 机型 GID | model_id | 机型 ID 映射 |
| ITEMID | 试验项模板 ID | template_id | 可空保留；模板库是否纳入需人工确认 |
| NAME / CODE / DESCRIPTION | 名称/编号/描述 | name / code / description | 直接迁移 |
| TYPEID | 试验类型(疑似字典) | type_id | 口径需人工确认 |
| TESTTYPE | 试验类型编码 | test_type | 直接迁移 |
| TESTMETHOD | 试验方法 | test_method | 直接迁移 |
| TESTENVIRONMENT | 试验环境 | test_environment | 直接迁移 |
| VALID | 有效性 | validity | 直接迁移（有效性联动机制见第六章第 15 条） |
| SECRETLEVEL | 密级 | secret_level | 直接迁移 |
| VERSION | 版本号 | version | 固定 '1.0'（升版机制不保留，需人工确认） |
| RELEASESTATE | 发布状态 0/1 | release_state | '1' → `released`，其他 → `draft` |
| ITEMSTATE | 流程状态（0/1/2/3/5，含审批中间态） | release_state | 中间态不迁移；最终态以 RELEASESTATE 为准 |
| CHECKSTATE / CHECKUSER | 检入/检出与检出人 | — | 不迁移（机制本期不保留，需人工确认） |
| VER_GROUP_ID（itemGid） | 版本组 ID | — | 不迁移（无升版/版本组概念） |
| WORKFLOWID | Activiti 流程实例 ID | — | 不迁移（审批机制待确认） |
| RSPIC | 用途不明 | — | 不迁移（用途需人工确认） |
| CREATEDBY / CREATED | 创建人/创建时间 | created_by / created_at | 直接迁移 |
| ID | 旧内部 ID | — | 不迁移（用途需人工确认） |

**（2）TPRD_T_FUNTESTITEM → aircraft_fun_test_items（功能项）**

| 旧列 | 说明 | 新列 | 迁移说明 |
| --- | --- | --- | --- |
| GID | 主键 | id | UUID 重新生成 |
| ITEMID | 所属试验项 GID | test_item_id | 挂接键 |
| MODEL | 机型 GID | model_id | 机型 ID 映射 |
| FUNCTIONID | 功能项模板 ID | template_id | 可空保留；模板库待确认 |
| STAGEID | 试验阶段 ID | stage_id | 口径需人工确认 |
| NAME / CODE / DESCRIPTION | 名称/编号/描述 | name / code / description | 直接迁移 |
| TESTTYPE | 试验类型 | test_type | 直接迁移 |
| SAFETYPRECAUTIONS | 安全注意事项 | safety_precautions | 直接迁移 |
| TESTMODEL | 试验模式 | test_model | 口径需人工确认 |
| DISTRIBUTIONUNIT | 实施单位 | distribution_unit | 发布必填校验 |
| VALID / SECRETLEVEL | 有效性/密级 | validity / secret_level | 直接迁移 |
| TESTENVIRONMENT | 试验环境 | test_environment | 直接迁移 |
| TESTDURATION | 试验时长 | test_duration | 类型需人工确认 |
| EXPERIMENTALRESOURCES | 试验资源 | experimental_resources | 直接迁移 |
| PERSONNELREQUIREMENTS | 人员要求 | personnel_requirements | 直接迁移 |
| PRECONDITIONS | 前置条件 | preconditions | 直接迁移 |
| VERSION | 版本号 | version | 固定 '1.0' |
| STATE | 流程状态（0/1/3/5/7/9/10） | release_state | 中间态不迁移；'released' 判定 = RELEASESTATE='1' |
| RELEASESTATE | 发布状态 0/1 | release_state | '1' → `released` |
| SINDEX | 列表内序号 | sindex | 直接迁移 |
| ALL_SORT | 全局序号 | all_sort | 字段保留，本期无接口 |
| CHECKSTATE / CHECKUSER / WORKFLOWID / VER_GROUP_ID（functGid）/ FUNTESTITEM_ID | 检入检出/流程/版本组 | — | 不迁移 |
| AIRCRAFTSTATUS、MAINTENANCECYCLE(_STATUS/_DATE)、MAINTENANCEEVENTS、SPOTCHECK(_STATUS) | 飞机状态/维保域 | — | 不迁移（排除范围，需人工确认） |
| OUTSIDEUNIT | 外部单位 | — | 不迁移（归属需人工确认） |
| FILE_INFO_ID / SXT_FILE_ID | 附件/文件 | — | 不迁移（附件域不在本期） |
| CREATEDBY / CREATED | 创建人/时间 | created_by / created_at | 直接迁移 |
| ID | 旧内部 ID | — | 不迁移 |

**（3）TPRD_T_POINTFUNITEM → aircraft_fun_test_points（功能点）**

| 旧列 | 说明 | 新列 | 迁移说明 |
| --- | --- | --- | --- |
| GID | 主键 | id | UUID 重新生成 |
| FUNCTIONID | 所属功能项 GID | fun_test_item_id | 挂接键 |
| ITEMID | 所属试验项 GID | test_item_id | 冗余直迁 |
| POINTID | 功能点定义 ID | point_id | 来源库需人工确认 |
| CODE / NAME | 编号/名称 | code / name | 直接迁移 |
| TARGET | 试验目标 | target | 直接迁移 |
| CONTENT | 试验内容 | content | 直接迁移 |
| NOTE | 备注 | note | 直接迁移 |
| BINDVALID | 绑定有效性 | bind_valid | 口径需人工确认 |
| SEQUENCES | 顺序 | sequences | 类型需人工确认 |
| DESCRIPTION | 描述 | description | 直接迁移 |
| DEMANDID | 需求 ID | demand_id | 字段保留（需求域不在本期） |
| VALID / SECRETLEVEL | 有效性/密级 | validity / secret_level | 直接迁移 |
| VERSION | 版本号 | version | 固定 '1.0' |
| STATE / RELEASESTATE | 流程状态/发布状态 | release_state | 同功能项合并规则 |
| SINDEX | 序号 | sindex | 直接迁移 |
| CHECKSTATE / CHECKUSER / WORKFLOWID / VER_GROUP_ID（pointGid） | 检入检出/流程/版本组 | — | 不迁移 |
| CREATEDBY / CREATED | 创建人/时间 | created_by / created_at | 直接迁移 |
| ID | 旧内部 ID | — | 不迁移 |

### 2.6 DDL 落地方式

- 建表以追加到 `sql/schema_mysql.sql` 为准（该文件为建表权威脚本）；同步在 `sql/test_data.sql` 补 `DELETE` 清理与固定 32 位测试 UUID 的种子数据（同一机型 → 结构部件 → 试验项 → 功能项 → 功能点各一条，覆盖 draft/released 两态）。
- 如需对已运行库做增量升级，按 `sql/migrate_20261014_add_structure_part_and_dict.sql` 的风格另写 `migrate_20261017_add_test_planning.sql` 迁移脚本（`CREATE TABLE IF NOT EXISTS`，幂等可重复执行）。

---

## 三、API 契约（AircraftTestPlanningController）

### 3.0 通用约定

- 单一控制器 `AircraftTestPlanningController`，`@RestController` + `@RequestMapping("/api/v1")`；路径族 `/api/v1/test-planning/**`。构造器注入、接口层与 service 层中文字注释（项目约定）。
- 统一返回 `ApiResponse<T>{ success, data, message }`；校验失败由业务层抛 `IllegalArgumentException`，控制器捕获后 `ApiResponse.fail(ex.getMessage())`（与 `AircraftModelPartController` 一致）。
- 错误文案尽量沿用旧系统原文案（见各接口规则），仅对单条操作场景做措辞适配（旧文案中「勾选/选中数据」改为单条对象表述）。
- 网关需新增路由：`/api/v1/test-planning/**` → aircraft-service（参照 `docs/接口总览.md` 第 6 节现有路由）。
- 接口文档落地：`services/aircraft-service/docs/api/aircraft-service/05-试验视图规划接口.md`（编号顺延 04），并同步更新根目录 `docs/接口总览.md`。

### 3.1 接口总览（22 个）

| # | 接口 | 方法与路径 | 说明 |
| --- | --- | --- | --- |
| 1 | 树查询 | GET `/test-planning/tree` | 四层树（机型→结构部件→试验项→功能项） |
| 2 | 试验项列表 | GET `/test-planning/test-items` | 按机型/部件等过滤 |
| 3 | 试验项新建 | POST `/test-planning/test-items` | 挂接到结构部件 |
| 4 | 试验项详情 | GET `/test-planning/test-items/{id}` | |
| 5 | 试验项更新 | PUT `/test-planning/test-items/{id}` | 仅未发布可更新 |
| 6 | 试验项删除 | DELETE `/test-planning/test-items/{id}` | 已发布/有子级拒绝 |
| 7 | 试验项发布 | POST `/test-planning/test-items/{id}/release` | 直接置为已发布 |
| 8 | 试验项撤回 | POST `/test-planning/test-items/{id}/recall` | 置回未发布 |
| 9 | 功能项列表 | GET `/test-planning/fun-test-items` | 按试验项过滤 |
| 10 | 功能项新建 | POST `/test-planning/fun-test-items` | 挂接到试验项 |
| 11 | 功能项详情 | GET `/test-planning/fun-test-items/{id}` | |
| 12 | 功能项更新 | PUT `/test-planning/fun-test-items/{id}` | 仅未发布可更新 |
| 13 | 功能项删除 | DELETE `/test-planning/fun-test-items/{id}` | 已发布/有子级拒绝 |
| 14 | 功能项发布 | POST `/test-planning/fun-test-items/{id}/release` | 校验实施单位；级联发布功能点 |
| 15 | 功能项撤回 | POST `/test-planning/fun-test-items/{id}/recall` | |
| 16 | 功能项排序 | POST `/test-planning/fun-test-items/sort` | 批量保存 SINDEX（旧 saveIndex） |
| 17 | 功能点列表 | GET `/test-planning/fun-test-points` | 按功能项过滤 |
| 18 | 功能点新建 | POST `/test-planning/fun-test-points` | 挂接到功能项 |
| 19 | 功能点详情 | GET `/test-planning/fun-test-points/{id}` | |
| 20 | 功能点更新 | PUT `/test-planning/fun-test-points/{id}` | 仅未发布可更新 |
| 21 | 功能点删除 | DELETE `/test-planning/fun-test-points/{id}` | 已发布拒绝 |
| 22 | 功能点排序 | POST `/test-planning/fun-test-points/sort` | 批量保存 SINDEX（旧 saveFunPointIndex） |

### 3.2 树查询

**接口 1：`GET /api/v1/test-planning/tree`**

- 查询参数：`modelId`（string，必填）
- 返回：四层嵌套树，`data` 为根节点数组（仅 1 个机型根节点）

节点结构：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | string | 节点 ID（机型/部件/试验项/功能项的 id） |
| nodeType | string | `model` / `part` / `testItem` / `funTestItem` |
| code | string | 编号（机型用机型编号） |
| name | string | 名称 |
| parentId | string | 父节点 ID（根为 null） |
| releaseState | string | 仅 testItem/funTestItem 有值：`draft` / `released` |
| sindex | int | 仅 testItem/funTestItem 有值，排序号 |
| children | array | 子节点，末层为空数组 |

数据组装规则：

1. 根节点取机型（`aircraft_models`），校验：`modelId` 为空 → `机型 ID 不能为空`；机型不存在 → `机型不存在`。
2. 结构部件：`aircraft_models_part` 按 `model_id = modelId` 查询，按 `code` 升序，按 `parent_id` 自关联组装多叉树（沿用现有 `listPartTree` 的 buildTree 模式）。
3. 试验项：`aircraft_test_items` 按 `part_id` 分组挂到部件节点，按 `sindex` 升序（空值在前）、`created_at` 升序。
4. 功能项：`aircraft_fun_test_items` 按 `test_item_id` 分组挂到试验项节点，排序同上。
5. 旧系统为点击逐层懒加载，新系统单机型数据量小，一次性返回整树（实现简单、交互快）；若后续单机型数据量增大，再改为按节点懒加载（可扩展，不作为本期问题）。

返回示例：

```json
{
  "success": true,
  "data": [
    {
      "id": "22222222222222222222222222222001",
      "nodeType": "model",
      "code": "SKY-10",
      "name": "SKY-10 试验机",
      "parentId": null,
      "releaseState": null,
      "sindex": null,
      "children": [
        {
          "id": "aaaaaaaaaaaaaaaaaaaaaaaaaaaa0001",
          "nodeType": "part",
          "code": "FUS-FRONT",
          "name": "前机身段",
          "parentId": "22222222222222222222222222222001",
          "releaseState": null,
          "sindex": null,
          "children": [
            {
              "id": "bbbbbbbbbbbbbbbbbbbbbbbbbbbb0001",
              "nodeType": "testItem",
              "code": "TI-001",
              "name": "前机身静力试验",
              "parentId": "aaaaaaaaaaaaaaaaaaaaaaaaaaaa0001",
              "releaseState": "draft",
              "sindex": null,
              "children": [
                {
                  "id": "cccccccccccccccccccccccccccc0001",
                  "nodeType": "funTestItem",
                  "code": "FI-001",
                  "name": "前机身承压功能验证",
                  "parentId": "bbbbbbbbbbbbbbbbbbbbbbbbbbbb0001",
                  "releaseState": "draft",
                  "sindex": 1,
                  "children": []
                }
              ]
            }
          ]
        }
      ]
    }
  ],
  "message": "OK"
}
```

错误示例：

```json
{ "success": false, "data": null, "message": "机型 ID 不能为空" }
```

```json
{ "success": false, "data": null, "message": "机型不存在" }
```

### 3.3 试验项接口（7 个）

**接口 2：`GET /api/v1/test-planning/test-items`**

- 查询参数（均可选）：`modelId`、`partId`、`name`（模糊）、`releaseState`（`draft`/`released`）
- 排序：`sindex` 升序（空值在前），其次 `created_at` 升序。
- 返回：`data` 为试验项实体数组（字段与 2.2 表结构一一对应，camelCase）。

**接口 3：`POST /api/v1/test-planning/test-items`**

- 请求体：

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| partId | string | 是 | 所属结构部件 ID |
| name | string | 是 | 试验项名称 |
| code | string | 否 | 试验项编号 |
| description | string | 否 | 描述 |
| typeId | string | 否 | 试验类型（字典 ID） |
| testType | string | 否 | 试验类型编码 |
| testMethod | string | 否 | 试验方法 |
| testEnvironment | string | 否 | 试验环境 |
| validity | string | 否 | 有效性 |
| secretLevel | string | 否 | 密级 |
| templateId | string | 否 | 来源模板 ID |
| createdBy | string | 否 | 创建人用户 ID |

- 业务规则：
  1. `partId` 为空 → `所属结构部件 ID 不能为空`；
  2. 结构部件不存在 → `所属结构部件不存在`；
  3. `name` 为空 → `试验项名称不能为空`；
  4. `model_id` 由所属结构部件自动带出（不接受前端传入，保证挂接关系一致）；
  5. 初始值：`release_state='draft'`、`version='1.0'`、`sindex` 为空（与旧系统一致；排序由排序接口维护）。
- 返回：新建后的试验项实体。

错误示例：

```json
{ "success": false, "data": null, "message": "所属结构部件不存在" }
```

**接口 4：`GET /api/v1/test-planning/test-items/{id}`**

- 试验项不存在 → `试验项不存在`；返回试验项实体。

**接口 5：`PUT /api/v1/test-planning/test-items/{id}`**

- 请求体同新建（`partId`、`modelId` 不可变更；`releaseState`、`sindex`、`version` 不接受更新）。
- 业务规则：
  1. 试验项不存在 → `试验项不存在`；
  2. 已发布 → `试验项已发布，不允许修改，请先撤回`（等效于旧系统"检出方能编辑、检入态不可编辑"约束的简化，旧系统编辑校验原文案为「当前数据已检入，您不能编辑！」——**需人工确认**，见第六章第 8 条）；
  3. 未传字段不更新（沿用 MyBatis-Plus `updateById` 忽略 null 的行为，与 `updatePart` 一致）。
- 返回：更新后的试验项实体。

**接口 6：`DELETE /api/v1/test-planning/test-items/{id}`**

- 业务规则（依据旧系统 `delCheckBefore`）：
  1. 试验项不存在 → `试验项不存在`；
  2. 已发布 → `试验项已发布，不允许删除`（旧文案「选中数据为已发布，不允许删除！」的单条适配）；
  3. 存在功能项 → `该试验项存在功能项，无法删除，请先删除功能项`（沿用本项目"存在子级不允许删除"约定，旧系统未明确此校验——**需人工确认**，见第六章第 16 条）。
- 返回：`{ "success": true, "data": null, "message": "OK" }`。

**接口 7：`POST /api/v1/test-planning/test-items/{id}/release`**

- 请求体（可空）：`{ "releasedBy": "发布人用户ID" }`
- 业务规则：
  1. 试验项不存在 → `试验项不存在`；
  2. 已发布 → `当前数据已发布，不能重复发布`（旧文案「勾选的数据存在已审批的数据，不能重复发起流程！」的新模型适配）；
  3. 成功：`release_state='released'`，记录 `released_by`/`released_at`；`approval_status='pending'`；
  4. **不级联**其下功能项（旧系统按层级分别发起发布，试验项发布完成不影响功能项状态——证据：`TestItemWorkflowListener` 无子级联动代码）；
  5. 事务提交后向 RabbitMQ 投递启动流程命令（`processKey=test_item_release`），由 workflow-service 开启审批实例。调用方仍立即拿到已发布实体；消息失败不回滚发布。
- 返回：发布后的试验项实体。

错误示例：

```json
{ "success": false, "data": null, "message": "当前数据已发布，不能重复发布" }
```

**接口 8：`POST /api/v1/test-planning/test-items/{id}/recall`**

- 业务规则：
  1. 试验项不存在 → `试验项不存在`；
  2. 未发布 → `当前数据未发布，不能撤回`；
  3. 成功：`release_state='draft'`，清空 `released_by`/`released_at`（如需保留发布历史，需引入发布日志表——**需人工确认**）；
  4. **不联动**其下功能项；「父级撤回、子级保持已发布」的状态组合处理**需人工确认**（第六章第 6 条）。
- 返回：撤回后的试验项实体。

### 3.4 功能项接口（8 个）

**接口 9：`GET /api/v1/test-planning/fun-test-items`**

- 查询参数（均可选）：`testItemId`、`modelId`、`name`（模糊）、`releaseState`
- 排序：`sindex` 升序（空值在前），其次 `created_at` 升序。
- 返回：功能项实体数组（字段同 2.3）。

**接口 10：`POST /api/v1/test-planning/fun-test-items`**

- 请求体：

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| testItemId | string | 是 | 所属试验项 ID |
| name | string | 是 | 功能项名称 |
| code | string | 否 | 编号 |
| description | string | 否 | 描述 |
| testType | string | 否 | 试验类型 |
| stageId | string | 否 | 试验阶段 ID |
| safetyPrecautions | string | 否 | 安全注意事项 |
| testModel | string | 否 | 试验模式 |
| testEnvironment | string | 否 | 试验环境 |
| testDuration | string | 否 | 试验时长 |
| experimentalResources | string | 否 | 试验资源 |
| personnelRequirements | string | 否 | 人员要求 |
| preconditions | string | 否 | 前置条件 |
| distributionUnit | string | 否 | 实施单位（发布时必填） |
| validity | string | 否 | 有效性 |
| secretLevel | string | 否 | 密级 |
| templateId | string | 否 | 来源模板 ID |
| createdBy | string | 否 | 创建人用户 ID |

- 业务规则：
  1. `testItemId` 为空 → `所属试验项 ID 不能为空`；试验项不存在 → `所属试验项不存在`；
  2. 所属试验项未发布 → `上一级未发布不能新增！`（旧系统 `checkParentState` 文案原文；该旧校验的调用位置不明确，是否保留**需人工确认**，第六章第 7 条）；
  3. `name` 为空 → `功能项名称不能为空`；
  4. `model_id`、`test_item_id` 由所属试验项自动带出；
  5. 初始值：`release_state='draft'`、`version='1.0'`、`all_sort=1`（沿用旧系统新建时置 1 的行为）、`sindex` 为空。
- 返回：新建后的功能项实体。

**接口 11：`GET /api/v1/test-planning/fun-test-items/{id}`**

- 功能项不存在 → `功能项不存在`。

**接口 12：`PUT /api/v1/test-planning/fun-test-items/{id}`**

- 请求体同新建（`testItemId`、`modelId` 不可变更；`sindex`、`allSort` 仅通过排序接口维护）。
- 业务规则：不存在 → `功能项不存在`；已发布 → `功能项已发布，不允许修改，请先撤回`；未传字段不更新。
- 返回：更新后的功能项实体。

**接口 13：`DELETE /api/v1/test-planning/fun-test-items/{id}`**

- 业务规则：不存在 → `功能项不存在`；已发布 → `功能项已发布，不允许删除`；存在功能点 → `该功能项存在功能点，无法删除，请先删除功能点`。
- 返回：`{ "success": true, "data": null, "message": "OK" }`。

**接口 14：`POST /api/v1/test-planning/fun-test-items/{id}/release`**

- 请求体（可空）：`{ "releasedBy": "发布人用户ID" }`
- 业务规则：
  1. 功能项不存在 → `功能项不存在`；
  2. 已发布 → `当前数据已发布，不能重复发布`；
  3. 未选择实施单位（`distribution_unit` 为空）→ `功能项未选择实施单位不能发布！`（旧系统原文案，证据：`testItemPlan.js` release(dataType=2)）；
  4. **级联发布功能点**：发布成功后，其下所有 `release_state='draft'` 的功能点一并置为 `released`（并记录同一发布人与时间）。旧系统行为：功能项审批流程通过后，将处于"已检入"状态的功能点自动置为已发布（`FunctWorkflowListener` → `updatePonitCtrlStatus`）；新系统无检入/检出概念，等价为**全量级联**——级联范围**需人工确认**（第六章第 6 条）；
  5. 旧系统发起流程前还有预检「您所勾选的功能项存在未检入的功能点，请检入后再次发布！」（`/functionItem132/isSubimt`），新系统无检入概念，该预检取消。
- 返回：发布后的功能项实体。

**接口 15：`POST /api/v1/test-planning/fun-test-items/{id}/recall`**

- 业务规则：
  1. 功能项不存在 → `功能项不存在`；
  2. 未发布 → `当前数据未发布，不能撤回`；
  3. 成功：`release_state='draft'`；
  4. 其下功能点**联动撤回**（已决议，2026-10-21）：级联把其下已发布（released）功能点置回 `draft` 并清空 `released_by`/`released_at`（与发布级联对称；未发布功能点不受影响）。
- 返回：撤回后的功能项实体。

**接口 16：`POST /api/v1/test-planning/fun-test-items/sort`**

- 请求体：

```json
{
  "items": [
    { "id": "cccccccccccccccccccccccccccc0001", "sindex": 1 },
    { "id": "cccccccccccccccccccccccccccc0002", "sindex": 2 }
  ]
}
```

- 业务规则（旧系统 `saveIndex` → `/functionItem132/updateTestValue`）：
  1. `items` 为空 → `当前序号没有需要保存的数据！`（旧系统原文案）；
  2. 任一 `sindex <= 0` 或非正整数 → `序号有误，请填写大于0的数字！`（旧系统原文案）；
  3. 任一 `id` 对应的功能项不存在 → `功能项不存在`；
  4. 按提交值逐条更新 `sindex`；不校验序号重复与连续性、不限制发布状态（与旧系统行为一致）。
- 返回：`{ "success": true, "data": null, "message": "OK" }`。

错误示例：

```json
{ "success": false, "data": null, "message": "序号有误，请填写大于0的数字！" }
```

### 3.5 功能点接口（6 个）

**接口 17：`GET /api/v1/test-planning/fun-test-points`**

- 查询参数（均可选）：`funTestItemId`、`testItemId`、`name`（模糊）、`releaseState`
- 排序：`sindex` 升序（空值在前），其次 `created_at` 升序。
- 返回：功能点实体数组（字段同 2.4）。

**接口 18：`POST /api/v1/test-planning/fun-test-points`**

- 请求体：

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| funTestItemId | string | 是 | 所属功能项 ID |
| name | string | 是 | 功能点名称 |
| code | string | 否 | 编号 |
| target | string | 否 | 试验目标 |
| content | string | 否 | 试验内容 |
| note | string | 否 | 备注 |
| description | string | 否 | 描述 |
| bindValid | string | 否 | 绑定有效性 |
| sequences | string | 否 | 顺序 |
| demandId | string | 否 | 需求 ID |
| validity | string | 否 | 有效性 |
| secretLevel | string | 否 | 密级 |
| pointId | string | 否 | 功能点定义 ID |
| createdBy | string | 否 | 创建人用户 ID |

- 业务规则：
  1. `funTestItemId` 为空 → `所属功能项 ID 不能为空`；功能项不存在 → `所属功能项不存在`；
  2. `name` 为空 → `功能点名称不能为空`；
  3. `test_item_id` 由所属功能项自动带出；初始值 `release_state='draft'`、`version='1.0'`；
  4. 新增功能点时是否要求所属功能项已发布：无旧代码证据，**默认不校验**（**需人工确认**，第六章第 7 条）。
- 返回：新建后的功能点实体。

**接口 19：`GET /api/v1/test-planning/fun-test-points/{id}`**

- 功能点不存在 → `功能点不存在`。

**接口 20：`PUT /api/v1/test-planning/fun-test-points/{id}`**

- 业务规则：不存在 → `功能点不存在`；已发布 → `功能点已发布，不允许修改，请先撤回`；`funTestItemId`、`testItemId` 不可变更；未传字段不更新。
- 返回：更新后的功能点实体。

**接口 21：`DELETE /api/v1/test-planning/fun-test-points/{id}`**

- 业务规则：不存在 → `功能点不存在`；已发布 → `功能点已发布，不允许删除`。
- 返回：`{ "success": true, "data": null, "message": "OK" }`。

**接口 22：`POST /api/v1/test-planning/fun-test-points/sort`**

- 请求体与业务规则同接口 16（旧系统 `saveFunPointIndex` → `/functionItem132/updateTestValueFunPoint`）；`id` 不存在时报 `功能点不存在`。
- 返回：`{ "success": true, "data": null, "message": "OK" }`。

**功能点发布/撤回**：提供独立发布/撤回接口（接口 23/24，2026-10-21 补充，第六章第 5 条已决议方案 c）：发布校验所属功能项已发布（旧系统文案「所选功能点所属功能项未发布，请先发布功能项！」）、直接置为已发布（无工作流，等价旧 `PointDataRelease` 的直接发布语义）；撤回置回未发布。独立发布用于「已发布功能项下新增功能点」场景，与功能项发布级联互补。旧系统功能点有独立审批流（`PointDataRelease`），新系统不迁移审批流，是否接入 workflow-service **需人工确认**。

### 3.6 状态机与规则汇总

**发布状态（三表统一）**：

```
draft ──发布──> released
  ^                │
  └──────撤回──────┘
```

旧系统多状态（试验项 `ITEMSTATE` 0/1/2/3/5、功能项 `STATE` 0/1/3/5/7/9/10、功能点 `STATE`，均为 Activiti 流程中间态）在新模型中收敛为两态；中间态不迁移。新系统是否需要在发布前加入审批流程（接入 workflow-service，Flowable），**需人工确认**（第六章第 1 条）。

**规则汇总表**：

| 操作 | 试验项 | 功能项 | 功能点 |
| --- | --- | --- | --- |
| 编辑/删除前提 | 未发布 | 未发布 | 未发布 |
| 删除前置校验 | 无功能项 | 无功能点 | 无 |
| 发布前置校验 | 无（不级联） | 实施单位非空；级联发布其下功能点 | 随功能项级联（另有独立发布接口 23） |
| 撤回联动 | 不联动子级 | 级联撤回其下 released 功能点 | 随功能项级联撤回（另有独立撤回接口 24） |
| 排序字段 | sindex（本期无排序接口） | sindex（接口 16） | sindex（接口 22） |
| 挂接键（不可变更） | part_id | test_item_id | fun_test_item_id |

### 3.7 落地约定（类文件清单）

| 层 | 类/文件 | 说明 |
| --- | --- | --- |
| Controller | `controller/AircraftTestPlanningController.java` | 22 个接口；中文注释；构造器注入 |
| Service | `service/AircraftTestPlanningTreeDomainService.java` | 树查询组装 |
| Service | `service/AircraftTestItemDomainService.java` | 试验项 CRUD/发布/撤回 |
| Service | `service/AircraftFunAircraftTestItemDomainService.java` | 功能项 CRUD/发布/撤回/排序 |
| Service | `service/AircraftFunTestPointDomainService.java` | 功能点 CRUD/排序；被功能项发布级联调用 |
| Entity | `entity/AircraftTestItemEntity.java`、`AircraftFunAircraftTestItemEntity.java`、`AircraftFunTestPointEntity.java` | `@TableName` + `@TableId(ASSIGN_UUID)`，手写 getter/setter |
| Mapper | `mapper/AircraftTestItemMapper.java`、`AircraftFunAircraftTestItemMapper.java`、`AircraftFunTestPointMapper.java` | `@Mapper extends BaseMapper` |
| DTO | `dto/AircraftTestPlanningTreeNode.java`、`dto/SortRequest.java`（含 `SortItem{id,sindex}`） | 树节点与排序请求 |
| 接口文档 | `services/aircraft-service/docs/api/aircraft-service/05-试验视图规划接口.md` | 格式参照 `03-结构部件接口.md` |

---

## 四、前端页面结构

前端为 Next.js（App Router，`air_test_web_ai/`），沿用既有 `(dashboard)` 路由组与 `lib/services` 数据服务层模式。

### 4.1 路由与入口

- 路由：`app/(dashboard)/test-planning/page.tsx` → `/test-planning`。
- 侧边栏：`components/app-sidebar.tsx` 新增「试验视图规划」菜单项，`href: "/test-planning"`。
- 机型上下文：支持查询参数 `?model=` 指定默认机型（与 `/structures` 页 `searchParams.get("model")` 约定一致）；无参数时页面顶部提供机型下拉选择（数据源为现有机型列表接口，即 `GET /api/v1/models`）；从 `/models` 列表页可携带 model 参数跳转进入（旧系统"先选型号再进入"的等效流程）。

### 4.2 页面布局与组件拆分

```
/test-planning 页面
├─ AppHeader（顶部栏）
└─ 主体（左右分栏）
   ├─ 左侧：实验树（TestPlanningTree）
   │    └─ 四层：机型（根）→ 结构部件 → 试验项 → 功能项
   │        节点显示：名称 + 发布状态徽标（StatusBadge：draft/released）
   └─ 右侧：Tab 视图（按选中节点类型切换）
        ├─ 选中 机型  → Tab [试验项概览]（按 modelId 全量试验项列表）
        ├─ 选中 结构部件 → Tab [试验项列表]
        ├─ 选中 试验项 → Tab [基本信息] [功能项列表]
        └─ 选中 功能项 → Tab [基本信息] [功能点列表]
```

组件清单（新增于 `components/`，参考现有 `structure-tree.tsx`、`structures/page.tsx` 的实现模式）：

| 组件文件 | 职责 |
| --- | --- |
| `components/test-planning-tree.tsx` | 四层树渲染、节点选中回调、发布状态徽标 |
| `components/test-planning/test-item-table.tsx` | 试验项列表（新建/编辑弹窗、发布/撤回/删除按钮、状态列） |
| `components/test-planning/test-item-form.tsx` | 试验项基本信息表单（Tab 内编辑） |
| `components/test-planning/fun-test-item-table.tsx` | 功能项列表（含序号可编辑列 + 保存排序按钮） |
| `components/test-planning/fun-test-item-form.tsx` | 功能项基本信息表单 |
| `components/test-planning/fun-test-point-table.tsx` | 功能点列表（含序号可编辑列 + 保存排序按钮） |
| `components/test-planning/fun-test-point-form.tsx` | 功能点基本信息表单 |

交互规则：

- 按钮可见性：发布按钮仅 `draft` 显示；撤回按钮仅 `released` 显示；删除/编辑按钮仅 `draft` 显示（与后端校验保持一致，避免无效操作）。
- 发布/撤回/删除前使用确认弹窗（`components/ui/dialog`）；失败时直接展示后端 `message`（如「功能项未选择实施单位不能发布！」）。
- 树刷新策略：发布/撤回/删除/新建成功后，联动刷新树与当前列表；排序保存后仅刷新当前列表与树（功能项排序影响树顺序）。
- 排序交互：列表中序号列渲染为可编辑输入框，顶部「保存排序」按钮收集 `{id, sindex}` 数组调用排序接口（旧页面 `saveIndex` 的等效交互）。

### 4.3 lib/services API 层

新增 `lib/services/test-planning-service.ts`（参照 `data-service.ts` 的 `requestJSON` 封装：`NEXT_PUBLIC_API_BASE_URL` 基础地址、统一 JSON 头、解包 `ApiResponse`，`success=false` 时抛出 `message` 供页面 toast）。与 `data-service.ts` 不同：本域新接口直接真实调用，不提供 mock 回退。

函数清单（与 22 个接口一一对应）：

| 函数 | 对应接口 |
| --- | --- |
| `getTestPlanningTree(modelId)` | 1 树查询 |
| `listTestItems(params)` / `createTestItem(payload)` / `getTestItem(id)` / `updateTestItem(id, payload)` / `deleteTestItem(id)` / `releaseTestItem(id, releasedBy)` / `recallTestItem(id)` | 2–8 试验项 |
| `listFunTestItems(params)` / `createFunTestItem(payload)` / `getFunTestItem(id)` / `updateFunTestItem(id, payload)` / `deleteFunTestItem(id)` / `releaseFunTestItem(id, releasedBy)` / `recallFunTestItem(id)` / `sortFunTestItems(items)` | 9–16 功能项 |
| `listFunTestPoints(params)` / `createFunTestPoint(payload)` / `getFunTestPoint(id)` / `updateFunTestPoint(id, payload)` / `deleteFunTestPoint(id)` / `sortFunTestPoints(items)` | 17–22 功能点 |

### 4.4 类型定义

在 `lib/types.ts` 增补（或新建 `lib/types/test-planning.ts` 并在 `types.ts` 汇总）以下类型：

- `TestPlanningNodeType = "model" | "part" | "testItem" | "funTestItem"`
- `AircraftTestPlanningTreeNode { id, nodeType, code, name, parentId, releaseState?, sindex?, children }`
- `TestItem`、`FunTestItem`、`FunTestPoint`（字段与第二章三张表 camelCase 一一对应）
- `SortItem { id: string; sindex: number }`、`SortRequest { items: SortItem[] }`

---

## 五、旧接口 → 新接口 映射表

### 5.1 映射总表

说明：旧系统证据路径均相对 `D:/dev/project/companies/rainfe/132/code/`。旧系统前端为配置驱动（场景/列表/表单配置存 Oracle/MongoDB），核心交互在 `Web/Web/static/js/tdmproduct/design/testitem/testItemPlan.js`，数据读写经 `productdataexchange`、后端 `/functionItem132/*`（`MapleTR4J_springboot/mapletr4j-pro132/.../functionItem/controller/FunctionItemController.java`）。

| # | 旧接口/能力 | 旧实现与位置 | 新接口 | 差异说明 |
| --- | --- | --- | --- | --- |
| 1 | 树数据（逐层懒加载） | 场景树视图 `TVD_TREE_TESTVERITEM`；`GET /scene/dmt/treeView/find/setting/{treeGuid}` + 树数据服务（`ModelRootTree`/`TreeLevelDispath`/`MaxVersionData` + 通用 SQL 加载器） | 接口 1 `GET /test-planning/tree` | 懒加载改整树返回；零部件层由"最新已发布部件版本"简化为结构部件节点 |
| 2 | 试验项列表 | 列表配置 `TVD_LIST_PRDTESTITEM`（MongoDB listConfiguration 驱动） | 接口 2 `GET /test-items` | 过滤/排序规则服务端显式实现 |
| 3 | 试验项新增 | `testItemPlan.js addTestItem` → `productdataexchange.save("PrdTestItem")` | 接口 3 `POST /test-items` | 去掉检入/检出初始化；模板改为可空 `templateId`（需人工确认） |
| 4 | 试验项详情/编辑 | `productdataexchange.getDataById/save`（PrdTestItem） | 接口 4/5 `GET/PUT /test-items/{id}` | 编辑权限由 CHECKSTATE 判断改为 `release_state` 判断 |
| 5 | 试验项删除 | `testItemPlan.js delCheckBefore` + 删除 | 接口 6 `DELETE /test-items/{id}` | 保留"已发布不允许删除"；新增子级校验（需人工确认） |
| 6 | 试验项发布 | `release(dataType=1)`：`TVD_LIST_PRDTESTITEM` + Activiti 流程 `TestDataRelease`；完成后 `TestItemWorkflowListener` 置 `RELEASESTATE=1` | 接口 7 `POST /test-items/{id}/release` | 仍直接置为已发布；成功后异步启动 `test_item_release` 审批，回调只更新 `approval_status` |
| 7 | 试验项撤回 | 前端 `testWkBack`/流程撤回后事件 `objWkBack` | 接口 8 `POST /test-items/{id}/recall` | 同上 |
| 8 | 功能项列表 | `TVD_LIST_TESTITEMFUNCTION` | 接口 9 `GET /fun-test-items` | 同 #2 |
| 9 | 功能项新增 | `addFunctionItem` → `save("FunctionTestItem")` | 接口 10 `POST /fun-test-items` | 保留"上级未发布不能新增"校验待确认 |
| 10 | 功能项详情/编辑 | `productdataexchange`（FunctionTestItem） | 接口 11/12 `GET/PUT /fun-test-items/{id}` | 同 #4 |
| 11 | 功能项删除 | `delCheckBefore` + 删除 | 接口 13 `DELETE /fun-test-items/{id}` | 同 #5 |
| 12 | 功能项发布 | `release(dataType=2)`：`FunctDataRelease`；预检 `/functionItem132/isSubimt`；流程通过后 `updatePonitStatus`/`updatePonitCtrlStatus` 联动功能点 | 接口 14 `POST /fun-test-items/{id}/release` | 预检（未检入功能点）取消；级联范围改为全量（需人工确认） |
| 13 | 功能项撤回 | 前端 `funWkBack` + `/functionItem132/updatePonitAndCtrlStatus` | 接口 15 `POST /fun-test-items/{id}/recall` | 功能点级联撤回已决议（2026-10-21，与发布级联对称） |
| 14 | 功能项排序 | `saveIndex` → `/functionItem132/updateTestValue`（`UPDATE TPRD_T_FUNTESTITEM SET SINDEX`） | 接口 16 `POST /fun-test-items/sort` | 行为一致（逐条更新） |
| 15 | 功能项全局排序 | `saveAllSort` → `/functionItem132/updateAllSort`（`ALL_SORT`） | 本期不提供 | `all_sort` 字段保留；是否纳入后续迭代需人工确认 |
| 16 | 功能点列表 | `TVD_LIST_FUNCTIONITEMPOINT` | 接口 17 `GET /fun-test-points` | 同 #2 |
| 17 | 功能点新增 | `testItemPlan.js` → `save("PointFunctionItem")` | 接口 18 `POST /fun-test-points` | 同上 |
| 18 | 功能点详情/编辑 | `productdataexchange`（PointFunctionItem） | 接口 19/20 `GET/PUT /fun-test-points/{id}` | 同 #4 |
| 19 | 功能点删除 | `delCheckBefore` + 删除 | 接口 21 `DELETE /fun-test-points/{id}` | 同 #5 |
| 20 | 功能点发布 | `release(dataType=3)`：`PointDataRelease`；校验「所选功能点所属功能项未发布，请先发布功能项！」 | 接口 23 `POST /fun-test-points/{id}/release`（无工作流直接置状态）+ 功能项发布级联 | 审批流是否恢复需人工确认 |
| 21 | 功能点撤回 | 前端 `pointWkBack` + `/updatePonitAndCtrlStatus` | 接口 24 `POST /fun-test-points/{id}/recall` + 功能项撤回级联 | 同上 |
| 22 | 功能点排序 | `saveFunPointIndex` → `/functionItem132/updateTestValueFunPoint` | 接口 22 `POST /fun-test-points/sort` | 行为一致 |
| 23 | 试验项排序 | `saveFunItemIndex` → `/functionItem132/updateTestValueFunItem`（`UPDATE TPRD_T_PRDTESTITEM SET SINDEX`） | 本期不提供 | 任务范围未含；是否补充需人工确认 |
| 24 | 上级发布校验 | `checkParentState("01")`（「上一级未发布不能新增！」），导出供表单页使用 | 并入接口 10 新增校验（待确认） | 旧调用位置不明确 |
| 25 | 编辑前校验 | `editCheckBefore`（检入/检出状态判断） | 并入接口 5/12/20 的 `release_state` 校验 | 等价简化，需人工确认 |
| 26 | 删除前校验 | `delCheckBefore`（已发布/已升版/已变更三类） | 并入接口 6/13/21 | "已升版""已变更"依赖的版本组与 Control 表机制不保留 |

### 5.2 明确排除的旧能力（不在本期）

| 排除项 | 旧能力/证据 | 原因 |
| --- | --- | --- |
| 检测委托域 | `consignRegisterPct.js`、`/consign/*` 15+ 接口 | 任务范围外 |
| PDF 导出/预览 | `exportFunItemDoc`、`previewFunPdf`、`delCachePdfFile` | 任务范围外 |
| AO（架次执行）记录与统计 | `/informationV3/getAOImplementation`、`TVD_LIST_AC_SORTIE`、AO 场景跳转 | 任务范围外 |
| 飞机状态/维保 | `addFunTestItemAircraftStatus`、`checkInAirStatus`、`TVD_LIST_AIRSTATUS`、`TVD_AIR_SYNCLIST` | 任务范围外 |
| 通知 | `updateFuntestItemNoticeStatus`、`FunTestItemNoticeInfo` | 任务范围外 |
| 复用（试验项/功能项/功能点） | `reuseFunItem`、`reuseFunPoint` | 功能点复用已实现（接口 25，2026-10-21：复制功能点+约束条件+图片附件文件，文件复制生成新 fileId）；试验项/功能项复用依赖模板库，仍待定 |
| 功能项模板库、功能点定义库 | `templateId`/`pointId` 来源（旧选择弹窗 `APP_SELECT_POINT_REUSE` 等） | 需人工确认 |
| 需求与需求变更 | `TVD_LIST_TESTITEMDEMAND`、`/informationV2/functionChangeNotice`、`demand_id` 相关 | 任务范围外（字段保留） |
| 统计/时序图 | `countDirgram`、`functionTimingDiagram.html`、`funTestItemSortie.html`、`saveAllSort` 的全局时序 | 任务范围外 |
| 变更申请 | `changeApply.js` 各场景跳转 | 任务范围外 |

---

## 六、未决问题清单（需人工确认）

以下条目在本设计中有默认处理（正文已标注），确认后如有调整需同步修订本文档与接口文档。

1. **发布审批机制**：旧系统发布走 Activiti 审批流（流程键 `TestDataRelease`/`FunctDataRelease`/`PointDataRelease`）。新平台有 workflow-service（Flowable，现用于任务审批）。本期设计为**直接发布/撤回**（无审批）；是否需要为试验项/功能项发布接入审批流程，需人工确认。
2. **检入/检出（CHECKSTATE）机制**：旧系统草稿仅创建人可见（树 FILTERCODE）、检出人独占编辑。新系统默认**不保留**该机制（所有数据所有用户可见、直接编辑）；是否需要草稿可见性/编辑互斥，需人工确认。
3. **模板库范围**：旧系统新增试验项/功能项需从模板库选择（`ITEMID`/`FUNCTIONID`/`POINTID` 指向定义库）。本期设计 `template_id`/`point_id` 可空、不实现模板库；是否纳入（含复用功能 `reuseFunItem`/`reuseFunPoint`）需人工确认。
4. **功能点表名歧义**：任务清单中的 `TPRD_T_FUNCTIONPOINT` 与旧代码实际使用的 `TPRD_T_POINTFUNITEM` 不一致（本设计采用后者语义）。两者关系（定义库 vs 实例表）需人工确认。
5. **功能点独立发布/撤回**（已决议，2026-10-21）：采用方案 c——恢复功能点独立发布/撤回接口（接口 23/24，无工作流、直接置状态，发布时校验所属功能项已发布，旧系统文案），用于「已发布功能项下新增功能点」的发布场景，与功能项发布级联互补。
6. **级联规则细节**：b) 已决议（2026-10-21）：功能项撤回时**联动撤回**其下已发布功能点（置回 draft 并清空发布审计字段，与发布级联对称）。其余仍待人工确认：a) 功能项发布时功能点级联范围（旧系统仅自动发布"已检入"功能点，新系统默认全量）；c) 试验项撤回时是否联动其下功能项；d) "父级未发布、子级已发布"的状态组合是否允许。
7. **"上一级未发布不能新增"约束**：旧代码 `checkParentState("01")`（「上一级未发布不能新增！」）调用位置不明确。本设计默认：新增功能项时校验所属试验项已发布；新增功能点时不校验。是否保留、适用范围需人工确认。
8. **已发布数据编辑/删除约束**：本设计以 `release_state='1'` 等效旧系统"已检入不可编辑"的约束（旧系统编辑校验仅判断检入/检出）。该等效简化、以及是否保留旧"升版"机制（`VERSION`/`VER_GROUP_ID`，旧删除校验「当前数据已升版，不允许删除！」）与变更机制（`TPRD_T_*_CTRL` 控制表，旧校验「选中数据已变更过，不允许删除！」）需人工确认。
9. **排序语义**：a) `sindex` 是否要求唯一/连续（旧系统逐条 set，不校验）；b) 已发布数据是否允许排序（旧系统未限制）；c) 新建记录 `sindex` 为空、排序时排最前是否符合预期；d) 全局序号 `ALL_SORT` 及其对应界面（全局时序图）是否纳入后续迭代。
10. **零部件版本概念**：旧树零部件层是"零部件版本"（X_PART_REVISION 最新已发布版），新系统结构部件无版本概念（直接挂部件）。是否可接受该简化、未来是否引入部件版本管理（会影响试验项挂接键设计），需人工确认。
11. **数据迁移**：旧库 `TPRD_T_*` 数据是否迁移、范围（全量/指定机型）、旧 GID 到新 UUID 的映射策略、草稿/流程中间态数据的取舍，需人工确认。本设计只定义新模型与字段映射，不含迁移脚本。
12. **表名前缀**（已决议，2026-10-20）：原方案新表以 `test_` 为域前缀（`test_items`/`fun_test_items`/`fun_test_points`），与《数据库表清单》「模块前缀_业务名」规范不一致；已决议统一改名并落地为 `aircraft_test_items`/`aircraft_fun_test_items`/`aircraft_fun_test_points`（存量库执行 `sql/migrate_20261020_rename_test_planning_tables.sql` 重命名）。
13. **机型授权过滤**：是否需要按机型授权关系（`aircraft_model_users`）校验/过滤试验视图规划数据的可见性与操作权限。旧系统经菜单权限与场景参数控制（`ModelId` 由入口带入），新系统未设计鉴权上下文，需人工确认。
14. **功能项字段范围**：飞机状态/维保相关字段（`AIRCRAFTSTATUS`、`MAINTENANCECYCLE*`、`SPOTCHECK*` 等）按任务范围排除；`OUTSIDEUNIT`（外部单位）、`FILE_INFO_ID`/`SXT_FILE_ID`（附件）的归属与去向，以及试验项 `RSPIC` 字段的真实用途，需人工确认。
15. **有效性（validity）集成**：旧系统有效性经 `TPRD_T_VALIDITY` 扩展表联动（扩展 JS `validityExtend.js`、`/functionItem132/docSaveAfter`），带有效性码（如 LBJ/SYX/GNX）。新系统 `validity` 仅作字符串存储、无联动逻辑；是否需要引入有效性扩展机制，需人工确认。
16. **删除子级约束**：旧系统删除校验（`delCheckBefore`）未包含子级存在性判断；本设计沿用本项目「存在子级不允许删除」约定（试验项→功能项→功能点逐级删除）。是否可接受需人工确认。

---

## 附：本设计引用的旧系统关键证据路径

（相对 `D:/dev/project/companies/rainfe/132/code/`）

| 证据 | 路径 |
| --- | --- |
| 菜单接口清单（场景配置解析） | `MapleTR4J_springboot/菜单接口清单-试验视图规划.md` |
| 核心前端 JS（发布/撤回/排序/删除校验） | `Web/Web/static/js/tdmproduct/design/testitem/testItemPlan.js` |
| 树初始化 | `Web/Web/static/js/tdmproduct/part/xPartRevision/modelRootTree.js` |
| 树分发器 | `MapleTR4J_springboot/tdm/product/tdmproduct-realize/src/main/java/com/rainfe/tdm/product/realize/v1/service/part/tree/partassembly/PartRevTreeLevelInstanceDataServiceImpl.java` |
| 树根服务 | `.../tree/productcommon/ModelRootTreeServiceImpl.java` |
| 零部件层数据服务（最新版本） | `.../tree/productcommon/MaxVersionDataServiceImpl.java` |
| 通用树数据加载器 | `MapleTR4J_springboot/mapletr4j-dmt/src/main/java/com/rainfe/mapletr/view/component/treeview/v2/service/runtime/DMTBRCLevelInstanceDataServiceImpl.java` |
| 域接口（发布/排序/联动） | `MapleTR4J_springboot/mapletr4j-pro132/src/main/java/com/rainfe/pro132/functionItem/controller/FunctionItemController.java` |
| 域实现 | `.../functionItem/service/impl/FunctionItemServiceImpl.java` |
| 试验项实体 | `MapleTR4J_springboot/tdm/product/tdmproduct-api/src/main/java/com/rainfe/tdm/product/api/domain/entity/design/PrdAircraftTestItemEntity.java` |
| 功能项实体 | `.../entity/design/FunctionAircraftTestItemEntity.java` |
| 功能点实体 | `.../entity/design/PointFunctionItemEntity.java` |
| 发布流程监听器 | `MapleTR4J_springboot/tdm/product/tdmproduct-realize/src/main/java/com/rainfe/tdm/product/realize/v1/service/workflowlistener/TestItemWorkflowListener.java`、`FunctWorkflowListener.java`、`PointWorkflowListener.java` |
