# 旧系统地图速查（MapleTR4J，只读参考）

> 旧仓库根：`D:/dev/project/companies/rainfe/132/code`
> 本文件是 2026-10 实测总结的"旧系统在哪、怎么挖"，迁移前先读，能省大量摸索时间。

## 目录

1. 旧仓库结构
2. 前端：页面壳 + 同名 JS
3. 菜单挖掘（日志法）
4. 场景配置（MongoDB）
5. 树视图配置（Oracle）
6. 后端模块与接口落点
7. 数据库连接与旧表取证
8. 已有文档索引

## 1. 旧仓库结构

```
code/
├── MapleTR4J_springboot/   旧后端（Spring Boot 2.4.2 多模块，6.9GB 大部分是 target）
│   ├── mapletr4j-web/      聚合启动模块（port 2000，antrun 组装，前端不参与打包）
│   ├── mapletr4j-pro132/   132 项目业务（415 java，24 业务域，三套数据访问并存）
│   ├── mapletr4j-dmt/      低代码核心（898 java：场景/树/字典/业务编码）
│   ├── mapletr4j-dps/      账号/组织（341 java）
│   ├── tdm/                试验数据管理嵌套聚合（2199 java：product/product-pct/projects）
│   └── dbsql/              建表脚本（oracle 为主，152 表在初始化脚本Oracle20220126.sql）
└── Web/Web/                旧前端（layui 2.5.5，584 HTML，1346 业务 JS，IIS 托管）
    ├── pages/              业务页面（491 HTML）
    ├── projects/h132/      132 项目定制页（与 pro132 后端包同名对应）
    └── static/js/          业务 JS（与 pages 同名同层级）
```

旧系统关键事实：nginx 剥 `/api` 前缀转发 2000；登录 session 过滤 + `/api/v1/auth` 无对应物（旧是 /sso）；低代码自定义脚本 4 条 eval 路径（菜单 actiontype=3、场景事件字段、工作流扩展、表单/树 onclick）。

## 2. 前端：页面壳 + 同名 JS

- 页面 HTML 只是壳（约 100 行）：`layui.config({base:'/static/js/'}).extend(...)` + `layui.use(['模块'], init())`。
- 业务逻辑在 `static/js/<模块>/<页面名>.js`，与页面同名同层级。
- 提取接口：`grep -n "url:" static/js/xxx/yyy.js`；公共 ajax 封装是 mapletrutil（拼 baseUrl=/api）。
- 大页面例外：设计器类（pages/dmt/dmtApplicationModel/design.html 91KB）不能直接提交大模型，先拆。

## 3. 菜单挖掘（日志法）

菜单存数据库（接口 `/home/listusermenus` 返回），代码里搜不到菜单名。运行日志里有菜单 JSON：

```bash
grep -oE '.{0,500}试验视图规划.{0,80}' MapleTR4J_springboot/logs/maplet4j-dailyrolling.log
```

从 JSON 里取：`actioncontent`（菜单 URL，含 appId=场景GID、type=行为分支）、`id`、`alias`、`parentid`。日志是历史记录，线上菜单可能已改，需提示用户核对。

## 4. 场景配置（MongoDB）

- 本机 `mongodb://localhost:27017`，库 `TTS_USER_104`，无密码。
- 集合 `scheme`（941 docs，`_id`=场景 GID）：场景 JSON，关键字段 `pageView.partViews`（视图组件树，viewCode 指向表单/列表配置）、`extendJs`（自定义 JS 列表，接口调用在这里）、`parameter`、`beforeLoadEvent/afterLoadEvent`。
- 集合 `listConfiguration`（1059 docs）：列表视图配置（viewCode 对应）。
- 表单定义：`/htmlform/management/findHtmlFormViewByCode/{code}` 接口返回（存库）。
- Oracle 侧场景元数据在 `APP_SCENE` 表（GID/NAME/CODE/IS_PUBLISH/MODIFIED），配置 JSON 不在 Oracle。

## 5. 树视图配置（Oracle）

- `TPC_BRC_NAVBASEINFO`：树定义（NAME/CODE 如 TVD_TREE_XXX/EXTENDJS/URL）。
- `TPC_BRC_NAVLEVEL`：层级节点（NAME/LEVELTYPE/TABLENAME/KEYFIELD/DATASERVICE/FILTERCODE/PARENTFIELD——挂接键在这里）。
- 树结构加载接口：`/scene/dmt/treeView/find/setting/{treeGuid}`（dmt SceneController）。
- 节点点击后的视图配置在场景 JSON 的 `scModelOrInstance`（按 levelId 对应树节点，内含 SCTabView/SCFormView/SCListView/SCUrlView）。

## 6. 后端模块与接口落点

| 旧接口前缀 | 落点 |
|---|---|
| `/functionItem132/*` | pro132 functionItem 包（FunctionItemController 1843 行，功能项/试验项核心） |
| `/borrowreturn/*`、`/consign/*` | pro132 各业务包（与前端 h132 目录同名） |
| `/scene/*` | mapletr4j-dmt 的 SceneController（场景/树管理 14+ 接口） |
| `/v1/*`（如 /v1/Model/all） | tdm IoC 泛型接口（tdmproduct-controller，实体映射在 config/tdmproduct/ioc/tdm3000v1.xml） |
| `/htmlform/*` | 低代码表单（dmt 或相关模块） |

旧代码风格（不要照搬）：request.getParameter 取参、手工拼 JSON、三套数据访问（Hibernate/MyBatis/JdbcTemplate）并存、无 Swagger。

## 7. 数据库连接与旧表取证

- Oracle MCP：工具已配（连接名 oracle_MCP，127.0.0.1:1521/orcl，用户 TTS_USER_104），**只读查询**。
- 表结构取证：`SELECT table_name, column_name, data_type, data_length, nullable, column_id FROM user_tab_columns WHERE table_name IN (...) ORDER BY table_name, column_id`。
- 建表脚本在 `MapleTR4J_springboot/dbsql/oracle/`（初始化脚本Oracle20220126.sql 4825 行 152 表；增量脚本在 database/upgraded/），**部分表不在脚本里**（如资源借用 4 表），以库内实际结构为准。
- 表名前缀习惯：TPR_*（平台）、TPRD_T_*（试验数据）、TPC_BRC_*（业务关系/树）、ACT_*（工作流）、DET_*（检测）。

## 8. 已有文档索引（可直接引用）

- `MapleTR4J_springboot/菜单接口清单-试验视图规划.md`：完整迁移样例（菜单→接口→表→场景配置→树）
- `MapleTR4J_springboot/领域卡-借还设备台账.md`：单域接口清单样例
- `MapleTR4J_springboot/后端项目说明.md`、`Web/Web/项目说明.md`：旧系统全貌
- `code/project_architecture_analysis_and_refactor_plan.txt`：2026-04 全局架构分析
- 新工程侧样例：`aeronautical-experimental-design/docs/design/test-planning-design.md`（设计文档范本）、`docs/schema脚本与docker挂载说明.md`
