# 功能项 PDF 导出接口

按功能项导出 PDF 文档：功能项表单属性、功能项约束条件（含图片/附件清单）、其下功能点表单属性与各功能点约束条件（含图片/附件清单）。支持单个导出（GET）与批量导出（POST，一个或多个功能项合并为一份 PDF，每个功能项从新页开始）。

说明：
- 实现：`AircraftTestPlanningController#exportFunTestItemPdf` / `#exportFunTestItemsPdf` + `AircraftFunItemPdfExportDomainService`。
- PDF 由 openhtmltopdf（`com.openhtmltopdf:openhtmltopdf-pdfbox`）以 HTML+CSS 渲染，字体为内嵌的阿里巴巴普惠体 3.0 子集（`resources/fonts/`，仅嵌入用到的字形，见 `fonts/FONT-LICENSE.txt`）。
- 约束条件**图片**经 base-service 文件预览接口（`/api/v1/file/preview/{fileId}`）取字节后内嵌；单张图片获取失败不影响导出（该位置输出「图片加载失败」占位）；`webp` 格式无法被 PDF 渲染库解码，输出「暂不支持内嵌」占位（jpg/jpeg/png/gif/bmp 正常内嵌）。**附件**仅输出附件清单（文件名），不内嵌文件内容。
- 约束条件图片最大显示 680×420px（96dpi），等比缩放、不放大。
- 导出范围仅功能项自身与其下功能点，不含功能项挂接的飞机状态/时序图等其他关联数据。
- 空值字段显示「—」；无约束条件/无功能点输出灰色占位提示。
- 文件命名（两个接口统一约定，各段以 `_` 分隔）：
  - 单个功能项：`{机型型号}_功能项文档（{功能项名称}）_{5位随机编码}.pdf`，如 `苍穹-10_功能项文档（前机身承压功能验证）_SJDCR.pdf`
  - 批量（N>1）：`{机型型号}_功能项文档（{N}项）_{5位随机编码}.pdf`，如 `苍穹-10_功能项文档（2项）_SJDCR.pdf`；跨机型时各机型名以 `_` 连接（如 `苍穹-10_远航-20_功能项文档（3项）_SJDCR.pdf`），封面追加「导出序号：i / N」
  - 机型型号取自 `aircraft_models.name`；机型型号/功能项名称含文件名非法字符时剔除、超 50 字截断；机型缺失以「未知机型」兜底
  - 随机编码由 `A-Z（不含I/O）` 与 `2-9` 组成，同批导出共用同一编码

---

## 1) 导出单个功能项 PDF

- **接口**：`GET /api/v1/test-planning/fun-test-items/{id}/export-pdf`
- **权限**：`testplan:query`
- **路径参数**：

| 参数 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| id | string | 是 | 功能项 ID（aircraft_fun_test_items.id） |

- **返回**：`200` + `application/pdf` 分块附件流（二进制，非 ApiResponse JSON 结构；不设置 Content-Length，PDF 直接写入响应流）
- **错误**：功能项不存在返回 `404` + 统一错误结构；线程池已满或堆内存达到暂停阈值返回 `503` + 统一错误结构，并带 `Retry-After: 10`

## 2) 批量导出功能项 PDF

- **接口**：`POST /api/v1/test-planning/fun-test-items/export-pdf`
- **权限**：`testplan:query`
- **Content-Type**：`application/json`
- **请求体参数**：

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| ids | array<string> | 是 | 功能项 ID 列表，一个或多个；按数组顺序导出，重复 ID 去重，任一不存在整批失败 |

- **请求示例**：

```json
{
  "ids": [
    "cccccccccccccccccccccccccccc0001",
    "cccccccccccccccccccccccccccc0011"
  ]
}
```

- **返回**：`200` + `application/pdf` 分块附件流（两个功能项合并为一份 PDF，第 2 个起从新页开始）
- **错误**：`400` + 统一错误结构（ids 为空 / 功能项不存在）；过载时同样返回 `503`（见下方并发限制）

## PDF 内容结构

| 区块 | 内容 |
| --- | --- |
| 封面 | 文档标题、功能项名称、导出序号（批量时）、机型型号、所属试验项、文档编号（随机编码）、导出时间 |
| 1. 功能项信息 | 编号/名称/试验类型/试验模式/实施单位/试验环境/试验时长/试验资源/人员要求/前置条件/有效性/密级/版本/发布状态/创建时间/发布时间/安全注意事项/功能项描述 |
| 2. 功能项约束条件 | 逐条输出：图名/编号/重要程度/试验要求描述/约束条件 + 图片（内嵌） + 附件清单 |
| 3. 功能点信息 | 逐功能点输出：编号/名称/试验目标/试验内容/备注/绑定有效性/顺序/有效性/密级/发布状态/版本/创建时间/描述 + 该功能点约束条件（同上结构） |

- **成功响应头示例**：

```
HTTP/1.1 200
Content-Type: application/pdf
Content-Disposition: attachment; filename="fun-item-doc-SJDCR.pdf"; filename*=UTF-8''%E8%8B%8D%E7%A9%B9-10_%E5%8A%9F%E8%83%BD%E9%A1%B9%E6%96%87%E6%A1%A3%EF%BC%88%E5%89%8D%E6%9C%BA%E8%BA%AB%E6%89%BF%E5%8E%8B%E5%8A%9F%E8%83%BD%E9%AA%8C%E8%AF%81%EF%BC%89_SJDCR.pdf
```

- **文件名双参数说明**：`filename` 为 ASCII 兜底名（所有客户端可读）；`filename*` 为 RFC 5987 编码的中文展示名（现代浏览器优先使用，下载得到正确中文名；Postman 等按 `filename` 显示的工具显示 ASCII 兜底名，不会出现乱码）。

- **错误示例**：

```json
{ "success": false, "data": null, "message": "功能项不存在: cccccccccccccccccccccccccccc0001" }
```

```json
{ "success": false, "data": null, "message": "请至少选择一个功能项" }
```

```json
{ "success": false, "data": null, "message": "当前 PDF 导出任务过多，线程池繁忙（执行中 4/4，排队 8/8，同时受理上限 12），请稍后重试" }
```

```json
{ "success": false, "data": null, "message": "当前服务内存占用过高（已用 86%，暂停阈值 80%），已暂停 PDF 导出，请稍后重试" }
```

## 并发限制

两个导出接口共用同一套保护（`aircraft.pdf-export`，默认最多 4 个渲染线程、8 个排队，堆内存使用率达到 80% 暂停受理）：

- 渲染在独立线程池 `pdf-export-*` 上执行，PDF 经 16KB 缓冲直接写入响应流，不把整份文件再复制成 `byte[]`。
- 同时受理上限 = 最大线程数 + 队列容量。超过上限时直接返回 `503`。堆内存在受理前、以及装载完导出数据后各查一次，达到暂停阈值也不开始渲染，同样返回 `503` 和上面的说明。
- 内存占用按 JVM `(totalMemory - freeMemory) / maxMemory` 计算，尚未回收的垃圾会使读数偏高，从而更早拒绝。

---

## 前端调用建议

导出接口需鉴权，浏览器直接 `window.open` 无法携带 Authorization 头，建议 fetch + blob 下载（单个/批量同用，单个时 ids 传一项）：

```ts
const res = await fetch(`/api/v1/test-planning/fun-test-items/export-pdf`, {
  method: "POST",
  headers: { "Content-Type": "application/json", Authorization: `Bearer ${token}` },
  body: JSON.stringify({ ids }),
})
if (!res.ok) throw new Error((await res.json()).message)
const blob = await res.blob()
const url = URL.createObjectURL(blob)
const a = document.createElement("a")
a.href = url
a.download = decodeURIComponent(res.headers.get("Content-Disposition")?.match(/filename\*=UTF-8''([^;]+)/)?.[1] ?? "功能项文档.pdf")
a.click()
URL.revokeObjectURL(url)
```
