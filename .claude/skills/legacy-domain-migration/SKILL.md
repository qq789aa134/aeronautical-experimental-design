---
name: legacy-domain-migration
description: 从旧 MapleTR4J 低代码平台（D:/dev/project/companies/rainfe/132/code）把一个业务域/菜单/页面重构迁移到本工程时使用——含旧系统挖掘手法、设计、三路并行实现、审查清单与踩坑约束。用户提到"重构旧系统/旧平台某个菜单、页面、业务域"，或提到"试验视图规划"式的迁移任务，或需要从旧库（Oracle/MongoDB）取证表结构时，都应使用本 skill。
---

# 旧平台业务域迁移（MapleTR4J → 本工程）

把旧系统的一个业务域（典型单位：一个菜单及其页面、接口、表）迁移到本工程。本 skill 是 2026-10 迁移「试验视图规划」域全过程的经验固化；首次使用前建议读 `references/legacy-platform-map.md` 掌握旧系统地图。

## 总体原则

- **先盘点、再设计、后实现**：实现之前必须有书面设计文档（含旧代码证据），禁止边想边写。
- **契约对齐**：新接口 URL/参数/返回以设计文档为准；旧业务规则等价迁移，不确定处标「需人工确认」交给用户拍板，禁止编造。
- **本工程规范优先**：实现阶段遵守 `crud-business` skill（表/实体/Mapper/Service/Controller/文档范式），不要照搬旧代码风格。

## 阶段 0：旧域盘点（产出：接口清单文档）

目标：把"菜单 → 页面 → 接口 → 表"链路完整挖出。旧系统是低代码平台，接口不会乖乖待在代码里，按以下顺序挖掘：

1. **菜单定义**：菜单存数据库，代码里搜不到。用运行日志挖掘——`grep -oE '.{0,500}<菜单名>.{0,80}' MapleTR4J_springboot/logs/*.log`，从菜单 JSON 里拿 `actioncontent`（菜单 URL）与 `id`。拿到的 URL 中 `appId=xxx` 是场景配置 GID，`type=N` 决定页面行为分支。
2. **页面与 JS**：旧前端页面是"壳 + 同名 JS"结构（`pages/x/y.html` 壳约 100 行，逻辑在 `static/js/x/y.js`）。用 `grep -n "url:" <js文件>` 提取 ajax 调用。
3. **场景配置（低代码核心）**：场景页 `/pages/scene/index.html?gid=xxx` 的配置 JSON 存 **MongoDB**（本机 27017，库 TTS_USER_104，集合 `scheme`，`_id`=场景 GID）。用 `db.scheme.find({_id:"xxx"})` 导出 JSON，解析 `pageView.partViews`（视图组件与 viewCode）、`extendJs`（自定义 JS 列表，含各接口）、`beforeLoadEvent/afterLoadEvent`。列表视图配置在集合 `listConfiguration`。
4. **树视图配置**：存 Oracle——`TPC_BRC_NAVBASEINFO`（树定义，CODE 形如 TVD_TREE_XXX）+ `TPC_BRC_NAVLEVEL`（层级节点：NAME/LEVELTYPE/TABLENAME/DATASERVICE/FILTERCODE）。
5. **后端接口落点**：按接口前缀定位旧后端模块（如 `/functionItem132/*` → mapletr4j-pro132 的 functionItem 包；`/scene/*` → mapletr4j-dmt 的 SceneController；`/v1/*` → tdm 的 IoC 泛型接口）。
6. 产出**接口清单文档**（菜单信息 + 调用链路图 + 接口表[URL/方法/参数/返回/前端页面] + 表清单 + 证据路径），放旧仓库或迁移工作目录，作为设计与验收依据。

## 阶段 1：旧库取证（产出：真实表结构）

- 表结构必须从旧 Oracle 库**只读导出**（MCP 工具 oracle_MCP，连接名 oracle_MCP），不要靠旧 entity 字段推断——旧 entity 常有废弃字段，建表脚本（dbsql/oracle/*.sql）也可能缺表。
- 用 `SELECT column_name, data_type, data_length, nullable, column_id FROM user_tab_columns WHERE table_name IN (...)` 导出目标表全部列。
- 树挂接关系（父子字段）同样要取证：先查 `TPC_BRC_NAVLEVEL` 的 PARENTFIELD/DATASERVICE，再读旧树数据服务代码（DMTBRCLevelInstanceDataServiceImpl 等）确认实际挂接键，**必须有代码证据**才能定新表外键。

## 阶段 2：设计文档（产出：docs/design/xxx-design.md）

内容章节（沿用 2026-10 试验视图规划设计文档的模板）：

1. **树/层级挂接结论**：每层父子关系怎么建立，附旧代码证据路径
2. **数据模型**：MySQL DDL（新表 snake_case、UUID 主键、列注释，风格见 crud-business skill）+ 旧表→新表字段映射表（不迁移的字段列明原因）
3. **API 契约**：单一 Controller 的每个接口：URL/方法/参数/返回结构/业务规则（发布回收排序等规则要具体到校验顺序与错误消息）
4. **前端页面结构**：路由、组件划分、API 调用层文件
5. **旧接口 → 新接口映射表**
6. **落地清单**：网关路由、权威 schema、种子数据、接口总览等需要同步的文件逐一点名
7. **未决问题清单**：标注「需人工确认」

设计文档写完后交给用户审核，用户拍板「需人工确认」项后再进入实现。

## 阶段 3：三路并行实现

可以并行派 3 个 agent（不同目录无冲突）：

1. **后端**：单 Controller + DomainService + Entity + Mapper + 接口文档（NN-xxx.md），严格按 crud-business skill；写完后 `mvn -pl services/<svc> -am compile` 验证。
2. **SQL**：`sql/migrate_YYYYMMDD_xxx.sql`（幂等 CREATE TABLE IF NOT EXISTS）+ 同步 `sql/schema_mysql.sql`（权威脚本）+ `sql/test_data.sql`（DELETE 清理 + 固定 32 位 UUID 种子，覆盖各状态态）。
3. **前端**：页面 + 组件 + `lib/services/xxx-service.ts` + 菜单。**请求层必须用本工程 `lib/http-client.ts` 的 `requestGatewayJSON`**（BFF 模式，path 不含 /api/v1），响应解包 `{success,data,message}`；不要引入新的 api-client。

## 阶段 4：交叉审查 + 验证

派审查 agent 对照设计文档，重点看：

- 接口 URL/参数/返回与设计契约一致；业务规则与旧代码语义等价（抽查旧 Controller 对照）
- SQL 表字段与 Entity 一一对应；schema_mysql.sql 与迁移脚本一致
- 前端请求路径与后端实际暴露接口一一对应

**易漏清单**（本次踩过的坑，审查必查）：

- 网关路由：`services/gateway-service/.../application.yml` 的 Path 列表要追加新前缀（漏了=全部 404）
- `docs/接口总览.md` 服务接口清单同步
- 前端 Tabs/列表等跨状态组件要加 `key`（React 复用实例导致面板空白）
- MyBatis-Plus 空 UPDATE：更新接口请求体无可更新字段时生成缺 SET 的 SQL → 500，需前置校验空更新
- 前端 API_BASE_URL 与环境匹配（本工程用 Next BFF 代理，无 CORS，不要直连服务端口）

验证门禁：后端 mvn compile、前端 `npx tsc --noEmit` 必须 0 错误。

## 协作红线（用户明确要求，违反会被打回）

1. **动手前先确认用户实际使用的工程路径**——本项目前端曾在错误的兄弟目录实现过一遍，正确路径以用户最新指示为准；不确定就问。
2. **不覆盖用户已有实现**：迁移页面/菜单前先 `git diff` 看现状；用户已有的菜单（改名前）和原型页面（src/ 下）一律保留，新实现用新路由/新菜单并存，由用户决定去留。
3. **旧工程只读**：不修改 companies/rainfe/132/code 下任何文件（产出文档另放）。
4. **DB 写操作、下载依赖、修改基础设施配置（docker-compose 等）前先问用户**。
5. 生产库数据只读查询，绝不 DML/DDL。

## 常见问题

- **旧系统接口查不到**：低代码平台的接口很多在数据库配置里（MongoDB scheme 集合的 extendJs/pageView、Oracle 树节点配置），代码和日志不全——这是正常现象，按阶段 0 的挖掘顺序找。
- **旧表没有新表该有的字段**：以旧库真实结构为准设计，挂接键必须来自旧代码证据，宁可标「需人工确认」也不猜测。
