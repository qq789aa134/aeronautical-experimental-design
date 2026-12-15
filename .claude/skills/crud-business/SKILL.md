---
name: crud-business
description: 为后端微服务（services/*）新增或扩展增删改查业务时使用——按项目既定范式构建数据库表、实体、Mapper、Service、Controller 与接口文档
---

# CRUD 业务构建范式

在任一微服务中新增一套增删改查业务时，按以下顺序与规范执行。参考实现：aircraft-service 的 `AircraftModelPartEntity` / `SysDictEntity` 及其 Mapper/Service/Controller（结构部件 + 字典）。

## 1. 数据库（`sql/schema_mysql.sql` + `sql/test_data.sql`）

- 表名 snake_case；主键固定：`id CHAR(36) NOT NULL PRIMARY KEY DEFAULT (REPLACE(UUID(), '-', '')) COMMENT '...主键ID(UUID)'`（32 位无横杠 UUID）。
- 每列都加 `COMMENT '中文说明'`。
- 关联主键列用 `CHAR(36)`（存其他表主键 ID）；字符列用 `VARCHAR(n)`；排序用 `INT`；时间统一 `DATETIME`。
- 审计列：`created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP`（创建时间）、`created_by CHAR(36) NULL`（创建人用户 ID）；`updated_at` 视需要可选（本项目新业务默认不加）。
- 树形结构用 `parent_id CHAR(36) NULL COMMENT '父级ID'` 自关联，加 `KEY idx_..._parent (parent_id)`。
- 关联其他业务表用 `xxx_id CHAR(36)`，加 `KEY idx_..._xxx (xxx_id)`。
- 同步在 `test_data.sql` 补清理 `DELETE` 与固定 32 位测试 ID 的种子数据。

## 2. 实体（entity）

- `@TableName("snake_case")` + `@TableId(type = IdType.ASSIGN_UUID) private String id;`。
- 字段 camelCase（全局 `map-underscore-to-camel-case: true` 已开启，无需 `@TableField`）。
- 手写 getter/setter，**不用 Lombok**；时间字段用 `java.time.LocalDateTime`。

## 3. Mapper

- `@Mapper public interface XxxMapper extends BaseMapper<XxxEntity> {}`，放 `com.aed.<svc>.mapper` 包。

## 4. Service

- `@Service` + 构造器注入（final 字段，不用 Lombok）。
- 查询用 `LambdaQueryWrapper`（`eq` / `orderByAsc` / `selectCount`）。
- 业务错误抛 `IllegalArgumentException`，消息即返回给前端的失败原因。
- 删除前校验关联关系：`selectCount` 相关引用 > 0 则抛异常拒绝删除。
- 树形查询用内存 `buildTree`（参考 base-service `MenuDomainService.buildTree`，配合 `children` 列表 DTO）。

## 5. Controller

- `@RestController`，类级 `@RequestMapping("/api/v1/{模块接口名}/{类接口名}")`，返回 `common-web` 的 `ApiResponse<T>`。第三段是模块接口名，第四段是类接口名。例：`@RequestMapping("/api/v1/workflow/Design")`。
- 方法 Mapping 一般一层（一个 `/`，如 `/models`），最多两层（如 `/models/{id}`）。超过两层须在注释和接口文档里说明原因。存量接口未按此规则的，不要自行批量改路径。
- REST 风格：GET 列表/详情/树、POST 新建、PUT `/{id}` 更新、DELETE `/{id}` 删除。
- 捕获 `IllegalArgumentException` → `ApiResponse.fail(ex.getMessage())`。

## 6. 接口文档

- 在 `services/<module>/docs/api/<service>/NN-接口名.md` 新增文档，含请求/返回参数、返回示例、错误示例（格式参照 `01-机型授权接口.md`）。
- 同步更新根目录 `docs/接口总览.md` 的服务接口清单。

## 7. 验证

- `mvn -pl services/<module> -am compile` 编译通过。
- 确认网关（gateway-service）已路由该服务的新路径前缀（如 `/api/v1/parts/**`、`/api/v1/dicts/**`）。
