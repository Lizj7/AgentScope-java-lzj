# 阶段 5 切换运行手册

## 当前状态

阶段 5 当前固定在 `DRAIN`，尚未进入影子或灰度。`DRAIN`、`SHADOW`、`ROLLBACK`
都会拒绝 `POST /api/v1/sessions`；`CANARY` 和 `FULL` 只有在 readiness 门禁通过时才允许
创建 Java 会话。

2026-10-02 的只读基线显示：

| runtime | status | 数量 |
| --- | --- | ---: |
| legacy-or-unknown | running | 3 |
| legacy-or-unknown | waiting_human | 1 |
| agentscope-java | waiting_human | 1 |

当前 legacy 阻塞会话：

- `df40128d-5448-47c7-a045-dd1207d38b34`：`waiting_human`，阶段
  `entity_resolution`，有 1 个待处理交互。
- `bae2f2d6-a295-41a1-bd8f-38b483d9fdea`：`running`。
- `575bc734-f276-406a-8488-f87a939e50fd`：`running`。
- `9ec40641-6aef-442a-89e7-61a365f53a82`：`running`。

不得自动把这些记录标记为失败、成功或删除。无法排空时必须保留经过本手册验证的 Python
legacy worker。

## 配置与门禁

```properties
PLATFORM_CUTOVER_MODE=DRAIN
PLATFORM_CUTOVER_ENFORCE_READINESS=true
PLATFORM_CUTOVER_DATABASE_BACKUP_VERIFIED=false
PLATFORM_CUTOVER_DATA_BACKUP_VERIFIED=false
PLATFORM_CUTOVER_SHADOW_VERIFIED=false
PLATFORM_CUTOVER_LEGACY_ROUTING_VERIFIED=false
PLATFORM_CUTOVER_SECURITY_VERIFIED=false
PLATFORM_LEGACY_WORKER_ENABLED=false
```

模式语义：

| 模式 | 新建 Java Session | 用途 |
| --- | --- | --- |
| `DRAIN` | 拒绝 | 冻结入口、排查并处理旧会话 |
| `SHADOW` | 拒绝 | 只运行隔离的固定样例，不走用户 Session API |
| `CANARY` | readiness 通过后允许 | 由网关把少量新会话粘性路由到 Java |
| `FULL` | readiness 通过且 legacy 排空后允许 | 全部新会话进入 Java |
| `ROLLBACK` | 拒绝 | 停止创建 Java 会话；已有 Java 会话仍只能由 Java 恢复 |

只读检查：

```text
GET /api/v1/cutover/readiness
```

返回完整计数、阻塞原因、会话 ID、checkpoint 是否存在、待处理交互数和更新时间。只有
`state_json.runtime` 严格等于 `agentscope-java` 才归为 Java；缺失、未知值全部按 legacy
处理。`PLATFORM_CUTOVER_ENFORCE_READINESS=false` 只能用于事务回滚测试，禁止生产使用。

## 切换前必须先解决的对抗审查阻断项

1. Python legacy API 必须在 retry/respond 的任何写入之前拒绝
   `state_json.runtime == "agentscope-java"`。Python AgentScope 当前会忽略 Java envelope 的
   未知字段并从空状态继续，不能依赖 SDK 自然报错。
2. 网关必须按 Session 的持久化 runtime owner 做粘性路由：Java checkpoint 只到 Java，
   Python/未知 checkpoint 只到 legacy worker。两个方向都要有误路由回归测试。
3. 当前共享的两条业务 MCP 记录已使用 `{java}`、`{application_jar}`、
   `{application_root}`；旧 Python worker 不认识这些占位符。启用 legacy worker 前，必须让
   它支持这三个占位符并完成“Python checkpoint + Java MCP”真实恢复测试，或部署按 runtime
   隔离的 MCP 配置映射。
4. MCP 注册、修改和连接测试可以启动本地命令。生产切流前必须完成管理端认证授权、stdio
   可执行文件限制和子进程最小环境隔离，并确认业务 MCP 子进程不能读取 DeepSeek 等无关密钥。

以上验证完成前不得把 `PLATFORM_CUTOVER_LEGACY_ROUTING_VERIFIED`、
`PLATFORM_CUTOVER_SECURITY_VERIFIED` 或 `PLATFORM_LEGACY_WORKER_ENABLED` 设为 `true`。

## 备份

备份目录必须位于仓库和 `data/` 之外，权限设为 `0700`。数据库密码通过权限为 `0600` 的
MySQL client 配置文件或密钥管理器提供，不得出现在命令行、shell 历史或备份文件名中。

数据库备份至少包含 `agentscope_platform` 的全部 `bsg_`、`pmg_`、`jng_` 表；使用与当前
TiDB 版本兼容的逻辑备份工具和一致性快照选项。备份完成后：

1. 检查命令退出码和文件非空。
2. 生成 SHA-256 checksum 和表/行数清单。
3. 在隔离的恢复环境执行恢复演练；不得在现有库上验证恢复。
4. 记录备份时间、TiDB 版本、schema `0008`、工具版本、存放位置和保留期限。

`data/` 备份只包含 `skill-cache/`、`runtime-runs/` 及其相对路径。不得把 `.env.local`、
`target/`、日志或凭据打入归档。归档后生成 SHA-256 checksum，并抽样重新读取
`.snapshot.json` 和 SKILL 资源。

只有恢复演练成功后，才能设置：

```properties
PLATFORM_CUTOVER_DATABASE_BACKUP_VERIFIED=true
PLATFORM_CUTOVER_DATA_BACKUP_VERIFIED=true
```

## 影子验证

影子验证必须在隔离入口运行固定样例，不得调用用户 `POST /sessions`，也不得把 Java 输出
写入用户可见消息。每个 fixture 同时保存 Python 基线与 Java 结果，并逐项比较：

- 阶段顺序、终态和 workflow exit requirements；
- MCP 完整工具名、短工具名、调用次数和结构化参数；
- HITL 请求、响应后的同一 tool call 恢复；
- StageResult 的 Markdown、结构化证据、模拟数据免责声明；
- 最终报告的关键事实、金额精度和来源标记。

至少覆盖正常完成、人工检查点恢复、恢复失败后重新打开检查点三条路径。模型文本允许做空白和
无关顺序归一化，但不得忽略工具、阶段、金额、证据或免责声明差异。当前工程尚未提供隔离的
完整 workflow shadow runner，所以 `PLATFORM_CUTOVER_SHADOW_VERIFIED` 必须保持 `false`。

## 灰度与全量

1. readiness 的 `ready_for_canary` 为 `true` 后切到 `CANARY`。
2. 网关只路由预先定义的小比例新建请求；retry/respond 必须按 Session owner 粘性路由，
   不能按比例随机路由。
3. 监控创建失败、运行失败、HITL 恢复失败、阶段缺失、MCP 超时、队列拒绝、租约失效和
   Java/Python 输出差异。一次只提升一个档位并保留观察窗口。
4. legacy `running`、`waiting_human`、可恢复 `failed` 全部归零，且备份、影子、安全和
   路由门禁均通过后，readiness 的 `ready_for_full_cutover` 才会为 `true`。
5. 切到 `FULL` 后继续保留旧部署和备份，直至观察期结束。

## 回切

先将 Java 服务改为 `ROLLBACK`，停止创建新的 Java Session，再由网关停止向 Java 分配新建
请求。回切只改变新流量，不改变 checkpoint owner：

- `agentscope-java` 会话的 retry/respond 仍路由到 Java。
- Python 或无 runtime 标记的会话仍路由到 Python legacy worker。
- 禁止复制、剥离或改写 `state_json.runtime` 来跨语言恢复。

数据库和 `data/` 恢复属于最后手段，必须先停止所有写入者并使用已演练的同一快照对；不能只
恢复数据库或只恢复 `data/`。
