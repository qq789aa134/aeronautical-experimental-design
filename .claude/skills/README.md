# Skills

本目录存放项目级 Claude Code skills。

## 目录结构

每个 skill 一个子目录，内含一个 `SKILL.md`：

```
.claude/skills/
  <skill-name>/
    SKILL.md
```

## SKILL.md 格式

```markdown
---
name: <kebab-case-短横线命名>
description: <一句话描述，用于判断何时触发该 skill>
---

正文：skill 的具体指令、步骤、检查清单等。
```

## 触发方式

- 用户输入 `/<skill-name>`（斜杠命令）
- 或用户描述匹配 `description` 时自动触发

## 命名约定

- `name` 用 kebab-case（小写 + 短横线），例如 `aircraft-dev`、`db-init`
- `description` 写清「什么场景下用」，便于命中

## 已有 skills

| skill | 用途 |
|---|---|
| `crud-business` | 新增/扩展一套增删改查业务（表/实体/Mapper/Service/Controller/文档范式） |
| `legacy-domain-migration` | 从旧 MapleTR4J 平台迁移业务域到本工程（盘点→取证→设计→三路实现→审查），含旧系统地图速查 `references/legacy-platform-map.md` 与踩坑红线 |
