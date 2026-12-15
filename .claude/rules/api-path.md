# 接口路径

新增和修改 Controller 时按下面规则设计路径。存量接口未按此规则的，不要自行批量改路径，除非用户点名要改。

## 类级路径

`/api/v1/{模块接口名}/{类接口名}`

- 第三段是模块接口名，例如 `workflow`
- 第四段是类接口名，例如 `Design`
- 例：`@RequestMapping("/api/v1/workflow/Design")`

## 方法路径

方法上的 `@GetMapping`、`@PostMapping`、`@PutMapping`、`@DeleteMapping`：

- 一般一层：一个 `/`，例如 `/models`
- 最多两层：例如 `/models/{id}`
- 超过两层属于特殊情况，必须在接口注释和接口文档里说明原因
