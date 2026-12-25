# 航空试验设计平台

航空试验设计管理系统：后端 Spring Boot 3.3 微服务 + 前端 Next.js（`air_test_web_ai/`）。

## 常用命令

```bash
# 编译单个服务及其依赖（-am 连带编译 common 模块）
mvn -pl services/aircraft-service -am compile

# 全量编译
mvn compile

# 打包单个服务
mvn -pl services/aircraft-service -am package -DskipTests
```

## 模块结构

- `common/common-core`、`common/common-web`、`common/common-security`：公共模块（`ApiResponse`、统一异常、JWT 鉴权等）
- `services/`：8 个微服务
  - gateway 8080 / auth 8081 / agent 8082 / aircraft 8083 / sortie 8084 / task 8085 / workflow 8086 / base 8087
- `sql/`：`schema_mysql.sql`（建表）、`test_data.sql`（测试数据）
- `docs/`：后端文档（接口总览、启动排障、联调手册）
- `air_test_web_ai/`：Next.js 前端

## 启动

- 推荐顺序：auth → aircraft → sortie → task → workflow → base → agent → gateway
- 开发期可关闭 Nacos：`--spring.cloud.nacos.discovery.enabled=false --spring.cloud.nacos.config.enabled=false`

## 关键约定

- **主键是 UUID 字符串**：数据库列为 `CHAR(36)`，实体用 `String id` + `@TableId(type = IdType.ASSIGN_UUID)`（生成 32 位无横杠 UUID）。禁止 `Long id` + `IdType.AUTO`
- 接口统一返回 `ApiResponse<T>{ success, data, message }`（见 `common/common-web/.../ApiResponse.java`）
- 文档用中文；代码、命令、变量名、路径用英文
- 接口层与service层，添加注释
- 接口 REST 风格。类级路径 `/api/v1/{模块接口名}/{类接口名}`：第三段是模块接口名，第四段是类接口名，例 `/api/v1/workflow/Design`。方法 Mapping 一般一层（一个 `/`），最多两层；超过两层须在注释和接口文档里说明。存量接口不要自行批量改路径
- 新增/修改接口需在模块内记录接口文档：`services/<module>/docs/api/<service>/NN-接口名.md`，含请求/返回参数、返回示例、错误示例（格式参照各模块已有文档）；设计结构改动同步更新对应文档
- 开启流程、审批流程、消息队列配置按三个目录组织：`startworkflow`、`approvalworkflow`、`rabbitmqconfig`。细则见 `.cursor/rules/workflow-packages.mdc`

## 中间件

MySQL、Redis、Kafka、Nacos。
