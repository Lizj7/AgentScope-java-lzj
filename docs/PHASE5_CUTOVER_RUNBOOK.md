# 阶段 5 切换运行手册

## 当前状态

核对日期：2026-10-04。适用于当前代码的切换门禁；实际部署模式、旧会话数量与阻塞项
必须从目标环境配置及 `GET /api/v1/cutover/readiness` 获取。
默认配置为 `DRAIN`，不能据此认定正在运行的环境也是 DRAIN。
`DRAIN`、`SHADOW`、`ROLLBACK` 拒绝新建 Java Session；`CANARY` 和 `FULL` 在
启用 readiness enforcement 时需通过对应门禁。

原文 2026-10-02 的 legacy 会话数量和 ID 已过时，不作为排空依据。
迁入后先保存目标环境 readiness 输出，核对 `running`、`waiting_human` 和可恢复 `failed`。
不得自动把旧记录标记为失败、成功或删除。存在未排空 Python 会话时，须保留经过验证的
legacy worker 和按 runtime 路由；纯 Java 新环境也需按 API 返回结果完成各项门禁验证。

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
3. 当前三个业务 MCP 的注册配置已使用 `{java}`、`{application_jar}`、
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
4. 记录备份时间、TiDB 版本、实际表结构与已执行迁移清单、工具版本、存放位置和保留期限。
   Java 不使用旧 Alembic `0008` 标记判定结构；参见 [TiDB 表结构](TIDB_SCHEMA.md)。

本地运行文件备份包含 `skill-cache/`、`runtime-runs/` 及其相对路径。不得把 `.env.local`、
`target/`、日志或凭据打入归档。归档后生成 SHA-256 checksum，并抽样重新读取
`.snapshot.json` 和 SKILL 资源。

附件已使用 RustFS 对象存储，必须同步备份 bucket 中被数据库引用的对象及其 SHA-256。
数据库、对象存储和运行目录应形成同一可恢复备份集；本地缓存不能替代 bucket。
详见 [附件存储](SKILL_STORAGE_AND_PYTHON.md)。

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

数据库、RustFS 和本地运行目录恢复属于最后手段，必须先停止所有写入者并使用已演练的同一快照对；不能只
恢复数据库、bucket 或本地运行目录中的一部分。
