# 航空试验设计平台后端文档

本目录用于存放后端项目文档，默认面向本地开发联调场景。

## 文档导航

**总览与规范**

- `docs/启动与排障指南.md`：IDEA 启动顺序、依赖项检查、常见错误处理
- `docs/接口总览.md`：当前已实现接口清单（按服务划分，含鉴权约定与网关路由）
- `docs/数据库表清单.md`：数据库全量表清单（表命名规范、模块分类、字段说明）
- `docs/端到端联调手册.md`：任务提交流程闭环联调步骤

**接口文档（按服务，权威契约）**

- `services/auth-service/docs/api/auth-service/`：登录与令牌、用户身份信息
- `services/aircraft-service/docs/api/aircraft-service/`：机型授权、机型、结构部件、字典、试验视图规划、功能项约束条件
- `services/sortie-service/docs/api/sortie-service/`：架次
- `services/task-service/docs/api/task-service/`：任务基础管理、任务提交与审批初始化
- `services/workflow-service/docs/api/workflow-service/`：工作流设计、流程运行、审批执行
- `services/base-service/docs/api/base-service/`：菜单、用户管理、文件（上传/预览/删除）

**设计与接入**

- `docs/design/test-planning-design.md`：试验视图规划设计档案（表设计、API 契约、旧系统映射、未决问题清单）
- `docs/接口授权认证改造方案.md`：RBAC 权限控制改造设计方案（已实施）
- `docs/前端授权接入说明.md`：前端按钮显隐接入规则与权限点目录（含可发给前端 Agent 的提示词）

## 项目概览

- 技术栈：Spring Boot 3.3、Spring Cloud Gateway、Spring Security、MyBatis-Plus、Flowable
- 运行环境：JDK 17、Maven 3.9+
- 数据库：MySQL 8.x
- 中间件：Redis、Kafka、Nacos（开发期可按需关闭）

## 微服务与端口

- `gateway-service`：8080
- `auth-service`：8081
- `agent-service`：8082
- `aircraft-service`：8083
- `sortie-service`：8084
- `task-service`：8085
- `workflow-service`：8086
- `base-service`：8087

## OpenAPI 地址

- 鉴权服务：`http://localhost:8081/swagger-ui/index.html`
- 智能体服务：`http://localhost:8082/swagger-ui/index.html`
- 机型服务：`http://localhost:8083/swagger-ui/index.html`
- 架次服务：`http://localhost:8084/swagger-ui/index.html`
- 任务服务：`http://localhost:8085/swagger-ui/index.html`
- 流程服务：`http://localhost:8086/swagger-ui/index.html`
- 基础服务：`http://localhost:8087/swagger-ui/index.html`
