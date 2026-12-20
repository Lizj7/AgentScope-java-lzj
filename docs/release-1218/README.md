# 1218 内网大版本后续整改与上线说明

- **基线版本**：`5538780`（分支 `sync/20261218`，2026-12-18 内网同步大版本）
- **数据库 DDL 变更**：**有（3 项必执行 DDL）** — ① 将 `jng_agent_stage_result.content_markdown` 从 `TEXT`（64 KB）扩容至 `MEDIUMTEXT`（16 MB）；② **V0014**（`scripts/sql/migrations/V0014__async_service_job.sql`）补充 `jng_agent_session.status` 注释、写入 `jng_runtime_lock` 哨兵行（`async_job_dispatch`/`async_job_recovery`）并新建 `jng_async_service_job` 表；③ **V0015**（`scripts/sql/migrations/V0015__patrol_customer_relation_and_path.sql`）为 `bsg_news_patrol_customers` 新增可空列 `relation_desc varchar(255)` 与 `conduction_path varchar(1000)`（均须在部署新版后端前按序执行，详见 [sync-20261218-intranet.sql](./sync-20261218-intranet.sql)）
- **前端代码变更**包括 M3 的异步作业状态、轮询与实时进度条，Item 9 和 Item 10 的 PC 与手机端任务看板及默认折叠的思考过程，Item 11 的 PC 进度展示与耗时修复，以及 Item 13 的 PC 工作区产物统一「发邮件」按钮与 PDF/Excel 默认多选勾选。
- **已发布 SKILL 与智能体变更**：保留原 v1 智能体、已发布版本和历史快照。新版 `scripts/sql/intranet_seed_stage4_service_v2.sql` 支持首次安装和已有 v2 重入，将 `agent-risk-patrol-analyst-v2` 的 5 条绑定切换至 `version_no = 2`，可切回 v1。
- **配套 SQL 与独立资产文件**：
  - [sync-20261218-intranet.sql](./sync-20261218-intranet.sql)：与分支 `sync/20261218` 对应的内网执行 SQL 总清单（含只读核查、必执行 DDL `content_markdown` + V0014 + V0015、发版后独立 v2 种子导入指引、缺失资产指引与上线后回归核验）
  - [intranet-sql-checklist.sql](./intranet-sql-checklist.sql)：内网只读核查 SQL（含 V0014/V0015、v1/v2 绑定与 MCP 白名单对照、异步作业流水查询）及阶段二缺失 `scripts/validate_output.py`（`sast-event-valid-py-v1`）补齐 SQL
  - `scripts/sql/intranet_seed_stage4_service_v2.sql`：阶段四 Service 化独立可回滚 v2 智能体与 v2 SKILL 幂等种子 SQL（发版后执行）
  - [risk-event-analyze-validate_output.py](./risk-event-analyze-validate_output.py)：从 `scripts/sql/intranet_seed_agents_v1.sql` 原样还原并通过字节数（`11756`）与 SHA-256 校验的独立脚本文件，供内网工作台发新版时直接上传

---

## 一、整改总览与进度

针对内网舆情排查慢任务样本（`run-20261218-d1e5537178d0`，耗时 13 分 29 秒、43 次模型调用、阶段二单独耗时 398 秒占比 49%），按如下顺序分步整改：

| 阶段 | 整改项 | 状态 | 解决的核心问题 |
|---|---|---|---|
| 前置治理 | 跨阶段上下文管理 + 阶段内确定性压缩 | ✅ 已完成 | 四阶段共享全部历史导致上下文膨胀、Qwen 长上下文指令遵循下降；新增 Token 与压缩事件 |
| 第 1 步 | 门禁机制整改 | ✅ 已完成 | 首阶段漏调 `UpdateStage` 错位补搜、门禁拒绝返回 `SUCCESS`、拒绝后偷跑下一阶段业务、终态未校验 `exit_requires` |
| 第 2 步 | 沙箱路径和脚本整改（方案 A） | ✅ 已完成 | `/workspace` 与 `/home/app/nas-data/workspace` 冲突导致阶段二反复试探重写 JSON、缺失校验脚本未启动前发现、模型自写临时校验脚本替代官方脚本 |
| 第 3 步 | 阶段产物复用 | ✅ 已完成 | 阶段二、三落盘 JSON 后发布时重复生成导致耗时与数据漂移；支持 `artifact_file_ref` 零重复复用、兼容降级与唯一已校验文件自动兜底 |
| 联调修复 | SDK 回执解包、并发序号、正文扩容与重试恢复 | ✅ 已完成 | 修复 JSON 包装的 `Exit code: 0`/`Error:` 误判、TiDB `REPEATABLE-READ` 并发事件序号冲突、`content_markdown` 64 KB 截断、重试检查点残留 pending tool call 及 `conversationId` 丢失 |
| 第 4 步 | 阶段四 Service 化（M1~M4 全闭环） | ✅ 已完成 | 通用异步外部服务引擎（M1）+ 确定性四渠道排查 Service 与受控落库工具（M2）+ 前端 `waiting_async_job` 实时进度展示（M3）+ 独立可回滚 v2 智能体与 v2 SKILL（M4），门禁四件套 0 改动 |
| 报表导出 | 排查名单 Excel 样式与表头调整 | ✅ 已完成 | 统一各列左对齐，在用信余额表头标明单位 |
| 报表导出 | 排查报告 PDF 新模板重构与关联关系/传导路径扩展 | ✅ 已完成 | A4 横排、双字重思源宋体真粗体、页眉居中藏青「风险部预警监测中心」、经办人反查推送人、去二章且排查名单换页、PDF 10 列 & Excel 11 列（含关联关系/传导路径） |
| 沙箱兼容 | OpenSandbox 元数据标签合规清洗修复 | ✅ 已完成 | 兼容中文/全角等非 ASCII 智能体展示名（如 v2 `舆情风险排查（阶段四Service化）`），避免 OpenSandbox 创建沙箱报 `400 INVALID_METADATA_LABEL` |
| 前端体验 | PC 与手机端任务看板重构 + 「模型思考过程」默认隐藏（Item 9 / Item 10） | ✅ 已完成 | PC 工作台升级为单页三段式统一布局（取消双 Tab，顶部默认 1/3 高度可放大/拖拽任务看板 + 中区详情与默认折叠思考过程 + 底部固定工作区产物）；手机端全屏工作台任务看板与 `waiting_async_job` 轮询/误显修复（0 后端改动，0 新增依赖） |
| 运行时（Item 8） | 多 Run 时间线与阶段四回执 | ✅ 已完成 | 保留异步及人工恢复前的思考和进度，修复过程归档，补全分布统计与工具路径提示 |
| v2 编排（Item 8） | 四阶段 SKILL 耗时优化 | ✅ 已完成 | 交接已核验来源与传导依据，减少重复搜索、串行读取和恢复后反复查文件 |
| 任务耗时与进度（Item 11） | 多 Run 首次启动时间与 PC 进度展示 | ✅ 已完成 | 恢复后按首次启动时间计算耗时，兼容历史会话，移除重复的后台进度列表 |
| 日志与链路追踪（Item 12） | 全链路 MDC 透传与中文交易日志补全 | ✅ 已完成 | 跨线程池/Reactor/心跳/MCP 全链路透传 `[risk-agent,traceId,spanId]` 与 `[operNo\|convId\|sessionId\|runId\|jobId]`，补齐 9 大交易节点中文主线日志与耗时，消除 5 秒空转 INFO 刷屏与 `SandboxRenewResponse@xxx` 脏日志 |
| 邮件交互（Item 13） | PC 工作区产物统一「发邮件」按钮与默认勾选 | ✅ 已完成 | 移除产物每行重复「发邮件」按钮，在「工作区产物」顶栏「收起」左侧放置统一「发邮件」按钮，弹窗升级为对齐手机端的多选并默认勾选 `.pdf`/`.xlsx`/`.xls`、排除 `.md`（0 后端改动，0 新增依赖） |
| 聊天与任务准入 | 自由模式与受控工作流共用任务准入 | 分支验证通过，待审查 | 同步、SSE、意图路由、主控派发和独立建会话均在任务写入前检查，寒暄与纯能力咨询直接回复 |

---

## 二、分项改动说明与涉及文件

### （一）前置治理：跨阶段上下文管理与阶段内确定性压缩

#### 功能说明
1. **跨阶段上下文裁剪**：成功切换阶段后，模型仅收到系统提示词、原始用户问题、总控 SKILL、上游阶段摘要/关键结构化数据/文件引用、人工审核记录及当前阶段历史；完整 `AgentState` 继续保留用于审计与断点恢复。
2. **阶段内预算压缩**：每轮推理前估算 token 使用量，采用 Java 确定性处理（零额外模型调用）：
   - 60%：去除重复读取的同版本参考文件；
   - 75%：压缩已成功写入且可回查的 `write_file` 大段 JSON 入参；
   - 85%：压缩已成功执行的长命令与已解决的部分历史错误；
   - 超过已配置模型窗口（扣除输出预留）时停止请求并返回明确超限错误；始终保护最近 4 轮完整历史。
3. **SDK 状态恢复修复**：受控工作流改用独立 `InMemoryAgentStateStore`，避免 SDK 2.0.3 本机文件状态覆盖平台数据库检查点。
4. **监控事件与按需回查工具**：
   - 新增事件：`MODEL_CALL_END`（每轮输入/输出/缓存 token）、`CONTEXT_COMPACTED`（压缩原因、前后估算量、裁剪块数及是否超限）；
   - 新增工具：`ReadStageResult`（按需分页回查历史阶段完整产物）、`ReadStageInput`（按需回查已压缩的原始 `write_file`/`execute` 入参）。

#### 涉及文件
- 修改：`README.md`
- 修改：`src/main/java/com/hzbank/risk/newsagent/common/platform/constant/ErrorMessages.java`
- 修改：`src/main/java/com/hzbank/risk/newsagent/config/platform/PlatformProperties.java`
- 修改：`src/main/java/com/hzbank/risk/newsagent/runtime/AgentScopeRuntime.java`
- 修改：`src/main/java/com/hzbank/risk/newsagent/runtime/taskworkspace/StructuredToolResultOffloadMiddleware.java`
- 修改：`src/main/resources/application-local.yml`
- 新增：`src/main/java/com/hzbank/risk/newsagent/common/platform/exception/ContextBudgetExceededException.java`
- 新增：`src/main/java/com/hzbank/risk/newsagent/runtime/ReadStageInputTool.java`
- 新增：`src/main/java/com/hzbank/risk/newsagent/runtime/ReadStageResultTool.java`
- 新增：`src/main/java/com/hzbank/risk/newsagent/runtime/StageBudgetMiddleware.java`
- 新增：`src/main/java/com/hzbank/risk/newsagent/runtime/StageContextMiddleware.java`
- 新增：`src/main/java/com/hzbank/risk/newsagent/runtime/StageHistoryCompactor.java`
- 新增：`src/main/java/com/hzbank/risk/newsagent/runtime/StagePublication.java`
- 新增：`src/main/java/com/hzbank/risk/newsagent/runtime/StageTokenEstimate.java`
- 新增：`src/main/java/com/hzbank/risk/newsagent/runtime/StageToolHistory.java`
- 测试：`src/test/java/com/hzbank/risk/newsagent/runtime/StageBudgetMiddlewareTest.java`
- 测试：`src/test/java/com/hzbank/risk/newsagent/runtime/StageContextMiddlewareTest.java`

---

### （二）第 1 步：门禁机制整改

#### 功能说明
1. **首阶段自动初始化**：两个会话创建入口（`RuntimeCommandService`、`SubagentTaskDispatcher`）直接初始化 `WorkflowState.initial(spec.initial())` 并同步写入 `jng_agent_session.current_stage`；兼容旧检查点 `currentStage == null` 自动落首阶段且保留 `stageStartedAtContextIndex = 0`；重复调用当前阶段 `UpdateStage` 幂等通过且不截断已有证据。
2. **业务拒绝状态修正与审计**：`UpdateStageTool` 与 `PublishStageResultTool` 业务拒绝时统一返回 `ToolResultState.ERROR`（不再伪装 `SUCCESS`），并落库 `WORKFLOW_GATE_REJECTED` 审计事件；修复 `final_report` 别名在非终态阶段误归一化的 bug（现仅 `isAtTerminalStage()` 为真时允许）；发布落库失败时回滚内存证据与解锁状态。
3. **拒绝后硬拦截与强制纠正（`WorkflowGateMiddleware`）**：
   - 基于 `WorkflowSpec`/`WorkflowState` 通用实现（无硬编码阶段名）；
   - `onActing` 支持**同批预检熔断**（失败 `UpdateStage` 或错误 `PublishStageResult` 后仅放行只读回查工具）与**跨轮次精准锁定**（按缺项类型区分处理，严禁偷跑加载下一阶段 SKILL）；
   - 终态保护：终态误调 `UpdateStage` 仍记录 `violations`、返回 `ERROR`、落审计事件及同批熔断，但不置位跨轮锁（且自动清除历史残留终态锁），避免终态永久锁死；
   - `onReasoning` 在锁定期间临时向 `SYSTEM` 消息注入 `<workflow-gate-correction>`，不污染检查点，解锁后自动消失。
4. **终态完整准出校验**：`canFinish(AgentState)` / `completionError(AgentState)` 同时校验终态标记与 `exit_requires`（工具、人工交互、阶段产物），返回 `terminal_stage_requirements_unmet`；`AgentScopeRuntime` 续跑/终态判定及 `RuntimeCommandService.retrySession` 全部升级使用检查点 `AgentState`。

#### 涉及文件
- 修改：`src/main/java/com/hzbank/risk/newsagent/workflow/platform/WorkflowState.java`
- 修改：`src/main/java/com/hzbank/risk/newsagent/workflow/platform/WorkflowGuard.java`
- 修改：`src/main/java/com/hzbank/risk/newsagent/repository/platform/SessionCommandRepository.java`
- 修改：`src/main/java/com/hzbank/risk/newsagent/service/platform/RuntimeCommandService.java`
- 修改：`src/main/java/com/hzbank/risk/newsagent/service/platform/SubagentTaskDispatcher.java`
- 修改：`src/main/java/com/hzbank/risk/newsagent/runtime/RuntimeExecutionContext.java`
- 修改：`src/main/java/com/hzbank/risk/newsagent/runtime/UpdateStageTool.java`
- 修改：`src/main/java/com/hzbank/risk/newsagent/runtime/PublishStageResultTool.java`
- 修改：`src/main/java/com/hzbank/risk/newsagent/runtime/AgentScopeRuntime.java`
- 新增：`src/main/java/com/hzbank/risk/newsagent/runtime/WorkflowGateMiddleware.java`
- 测试：`src/test/java/com/hzbank/risk/newsagent/runtime/WorkflowGuardAndGateTest.java`（17 个测试用例）

---

### （三）第 2 步：沙箱路径和脚本整改（方案 A）

#### 背景：内网 5 个已发布 SKILL 硬编码 `/workspace`
经排查 `scripts/sql/intranet_seed_agents_v1.sql`，以下 5 个 SKILL 正文硬编码了 `/workspace/...`，与内网 `application.yml` / `sit` / `lp` 中的 `workspace-root: /home/app/nas-data/workspace` 冲突：
- 总控：`risk-patrol-orchestrator`（`sver-risk-patrol-orch-v1`）
- 阶段二：`risk-event-analyze`（`sver-event-anayalize-v1`）
- 阶段三：`risk-transmission-analysis`（`sver-transmission-v1`）
- 阶段四：`risk-final-report-and-save`（`sver-risk-patrol-save-v1`）
- Python 沙箱总控：`python-sandbox-orchestrator`（`sver-python-sandbox-orch-v1`）

#### 方案 A 设计（不改各环境 `application*.yml` 挂载点、不改 DB 已发布 SKILL）
1. **工作目录统一与 `/workspace` 透明兼容**：
   - `SandboxWorkspacePathResolver` 集中处理路径规范化、任务卷挂载点一致性强校验（防止 `workspace-root` 与 `task-workspace.mount-path` 漂移）；
   - `AgentScopeRuntime.buildSystemPrompt` 与 `LoadPinnedSkillTool` 在**模型展示期**动态把 `/workspace` 渲染为当前生效的 `workspace-root`（不改磁盘文件，不影响 `packageChecksum`），并在 `<runtime-context>` 中列出全部已物化官方脚本的精确路径；
   - `OpenSandboxSandbox` 在 `uploadFile`、`downloadFile`、`execRaw` 层对遗留 `/workspace/...` 做安全边界透明重映射并记录 `WARN` 日志。
2. **启动前 SKILL 资产完整性预检 + 容器可见性探针**：
   - `SkillAssetIntegrityValidator` 在物化 `skills/` 之后、创建 MCP / Agent 之前，通用扫描全部绑定 SKILL 正文引用的 `scripts/`、`references/`、`assets/` 具体文件（自动忽略通配符、目录、`0x-` 等示例占位符），校验绑定包非空且宿主机磁盘真实可读；缺失时记录 `SKILL_ASSET_CHECK_FAILED` 审计事件并 **Fail-Fast 阻断启动**；
   - `OpenSandboxSandbox.doSetupWorkspace()` 在容器就绪后单次往返探针核验 `<workspaceRoot>/work` 可写、`skills/.snapshot.json` 与所有绑定 `scripts/*` 在容器内真实存在且可读。
3. **禁止模型自行替代正式校验脚本（三道硬防线）**：
   - 新增 `SandboxScriptGuardMiddleware` + `SandboxScriptPolicy`（与 `WorkflowGateMiddleware` 共用 `ToolBatchSupport` 回执派发，严格遵循 AgentScope 2.0.3 协议）：
     - **防线 A**：`skills/` 目录只读保护（拦截 `write_file`/`edit_file` 及写入/删除/覆盖 `skills/` 的 `execute` 命令）；
     - **防线 B**：禁止自造或执行替代校验脚本（仅当任务绑定了正式校验脚本时启用，不误伤正常 `work/process_data.py` 与自由沙箱任务）；
     - **防线 C**：正式校验脚本未通过禁止 `PublishStageResult`（当前阶段加载的 SKILL 若自带正式校验脚本，必须在本阶段有该正式脚本 `Exit code: 0` 的成功记录，且校验通过后未再次修改 `work/*.json`）。
   - 与第 1 步联动：`WorkflowGateMiddleware` 在仅缺产物锁定时允许补跑当前欠缺的正式校验脚本，避免两道门禁互相死锁。
   - 新增审计事件：`SKILL_ASSET_CHECK_FAILED`、`SANDBOX_SCRIPT_GUARD_BLOCKED`。

#### 涉及文件
- 新增：`src/main/java/com/hzbank/risk/newsagent/service/sandbox/opensandbox/SandboxWorkspacePathResolver.java`
- 新增：`src/main/java/com/hzbank/risk/newsagent/runtime/SkillAssetIntegrityValidator.java`
- 新增：`src/main/java/com/hzbank/risk/newsagent/runtime/SandboxScriptGuardMiddleware.java`
- 新增：`src/main/java/com/hzbank/risk/newsagent/runtime/SandboxScriptPolicy.java`
- 新增：`src/main/java/com/hzbank/risk/newsagent/runtime/ToolBatchSupport.java`
- 修改：`src/main/java/com/hzbank/risk/newsagent/config/platform/SandboxProperties.java`
- 修改：`src/main/java/com/hzbank/risk/newsagent/service/sandbox/opensandbox/OpenSandboxClient.java`
- 修改：`src/main/java/com/hzbank/risk/newsagent/service/sandbox/opensandbox/OpenSandboxClientOptions.java`
- 修改：`src/main/java/com/hzbank/risk/newsagent/service/sandbox/opensandbox/OpenSandboxState.java`
- 修改：`src/main/java/com/hzbank/risk/newsagent/service/sandbox/opensandbox/OpenSandboxSandbox.java`
- 修改：`src/main/java/com/hzbank/risk/newsagent/runtime/LoadPinnedSkillTool.java`
- 修改：`src/main/java/com/hzbank/risk/newsagent/runtime/WorkflowGateMiddleware.java`
- 修改：`src/main/java/com/hzbank/risk/newsagent/runtime/AgentScopeRuntime.java`
- 测试：`src/test/java/com/hzbank/risk/newsagent/runtime/SandboxPathAndScriptGuardTest.java`（28 个测试用例）
- 测试：`src/test/java/com/hzbank/risk/newsagent/runtime/AgentScopeRuntimeSandboxSpecTest.java`

---

### （四）第 3 步：阶段产物复用

#### 功能说明
1. **安全文件解析与无大小硬上限（`StageArtifactResolver`）**：
   - 统一支持 `foo.json`、`work/foo.json`、`<workspaceRoot>/work/foo.json` 及旧根 `/workspace/work/foo.json` 写法；
   - 严格防路径穿越（拒绝 `\0`、`\`、`..`）、逐级拒绝符号链接（`NOFOLLOW_LINKS`）、校验非空普通文件且为单个完整合法 JSON（局部启用 `FAIL_ON_TRAILING_TOKENS`，不污染共享 `ObjectMapper`）；
   - 按确认暂不限制单文件大小上限。
2. **发布时复用、兼容降级与自动兜底（`PublishStageResultTool`）**：
   - 新增可选参数 `artifact_file_ref`（顶层及 `data.artifact_file_ref` 均兼容），显式传入后后端直接读取磁盘 JSON 并水合落库 `data_json`（写入 `artifact_file_ref`、`artifact_sha256`、`artifact_bytes`，权威 JSON 字段不可被覆盖）和 `content_markdown`（未贴 ```` ```json ```` 时自动追加格式化 JSON 块，已贴则不重复追加）；
   - 显式 `artifact_file_ref` 校验失败时拒绝发布，返回 `ToolResultState.ERROR`（`invalid_stage_artifact_file`）并落库 `WORKFLOW_GATE_REJECTED`，不登记阶段输出、不解锁门禁；
   - **兼容降级与自动兜底**：未传 `artifact_file_ref` 且已内联 JSON 或 `data` 非空时按原逻辑放行；若既未传引用、也无 JSON 块且 `data` 为空，且当前阶段恰好存在唯一一份通过正式校验脚本且未被修改的 `work/*.json`，后端自动关联复用该文件并回执 `auto_bound_artifact: true`。
3. **跨阶段交接与摘要强校验回查（`StagePublication` / `StageContextMiddleware` / `ReadStageResultTool`）**：
   - `previous_stage_results` 交接摘要无损透传 `artifact_file_ref`、`artifact_sha256` 与 `artifact_container_path`（不占 `dataBudget`）；
   - `ReadStageResult` 回查复用产物时每页重新读取磁盘文件并校验 SHA-256，文件丢失或被后续修改时返回 `ERROR`，拒绝返回不一致数据。
4. **脚本门禁增强：确保“校验文件 == 发布文件”（`SandboxScriptPolicy` / `SandboxScriptGuardMiddleware`）**：
   - 从正式校验脚本命令行精准提取目标 `.json` 参数（排除 `-o/--output/--schema` 等辅助选项），并按具体文件追踪 `write_file`/`edit_file` 修改失效；
   - 发布文件与正式脚本校验目标不一致时拦截返回 `ToolResultState.DENIED`（`artifact_not_validated`）并落库 `SANDBOX_SCRIPT_GUARD_BLOCKED`；
   - 运行时提示词新增指引，引导模型落盘校验后直接通过 `artifact_file_ref` 轻量发布。

#### 涉及文件
- 新增：`src/main/java/com/hzbank/risk/newsagent/runtime/StageArtifactResolver.java`
- 修改：`src/main/java/com/hzbank/risk/newsagent/runtime/RuntimeExecutionContext.java`
- 修改：`src/main/java/com/hzbank/risk/newsagent/runtime/PublishStageResultTool.java`
- 修改：`src/main/java/com/hzbank/risk/newsagent/runtime/StagePublication.java`
- 修改：`src/main/java/com/hzbank/risk/newsagent/runtime/StageContextMiddleware.java`
- 修改：`src/main/java/com/hzbank/risk/newsagent/runtime/ReadStageResultTool.java`
- 修改：`src/main/java/com/hzbank/risk/newsagent/runtime/SandboxScriptPolicy.java`
- 修改：`src/main/java/com/hzbank/risk/newsagent/runtime/SandboxScriptGuardMiddleware.java`
- 修改：`src/main/java/com/hzbank/risk/newsagent/runtime/AgentScopeRuntime.java`
- 测试：`src/test/java/com/hzbank/risk/newsagent/runtime/StageArtifactReuseTest.java`（19 个测试用例）

---

### （五）排查名单 Excel 样式与表头调整

#### 功能说明
1. 排查名单 Excel 的 9 列表头和数据单元格全部左对齐，将 `用信余额` 列名改为 `用信余额（元）`。金额仍保留两位小数。
2. 部署后对新任务生成的 `<事件名>_排查名单.xlsx` 生效。历史已归档 Excel 不会自动重写。

#### 涉及文件
- 修改 `src/main/java/com/hzbank/risk/newsagent/service/platform/PatrolListExcelService.java`
- 修改 `src/main/java/com/hzbank/risk/newsagent/service/platform/RunArchiveService.java`（仅更新归档方法注释）
- 测试 `src/test/java/com/hzbank/risk/newsagent/service/platform/PatrolListExcelServiceTest.java`

#### 内网待执行 SQL
无。

---

### （六）排查报告 PDF 新模板重构与关联关系/传导路径字段扩展

#### 功能说明
1. **A4 横排与视觉版式重构**：排查报告 PDF 重构为 A4 横排页面，页眉居中显示藏青色「风险部预警监测中心」；引入双字重静态思源宋体（`NotoSerifSC-Regular.ttf` / `NotoSerifSC-Bold.ttf`，附 OFL 许可与说明），支持真正的粗体字重渲染。
2. **元数据与推送人反查**：去掉原报告元数据中的编号，新增基于经办人（`jng_agent_session.oper_no`）反查推送人姓名的机制（`PatrolPusherResolver` + `OperNameLookup` / `OperService`）；无姓名或查询失败时显示有效工号，空工号或 `default` 时读取 `platform.pdf.default-pusher`，未配置时显示 `-`。
3. **章节精简与强制分页**：移除原第二章「风险传导分析」，保留核心分析总结与排查名单；「三、排查名单」强制新起一页展示。
4. **PDF 10 列与 Excel 11 列扩展**：
   - 排查报告 PDF 名单表扩展为 **10 列**（新增「关联关系」列，取自 `relation_desc`）。排查名单 10 列表头与数据全部左对齐，与 Excel 保持一致（本次对齐调整内网 SQL：无）；
   - 排查名单 Excel 扩展为 **11 列**且全列左对齐（新增「关联关系」与「传导路径」列，分别取自 `relation_desc` 与 `conduction_path`）。
5. **上下游字段与落库兼容**：`bsg_news_patrol_customers` 表、`news_save_data` 独立 MCP Schema、平台控制器及 `NewsPatrolServiceImpl` 同步支持可选字段 `relationDesc`（`relation_desc varchar(255)`）与 `conductionPath`（`conduction_path varchar(1000)`）。写入时自动去首尾空白、空白写 `NULL`、超长按 Unicode 码点截断；历史行不回填，展示空值统一显示 `-`，已有 NAS 归档不重写。

#### 涉及文件
- 新增源码：
  - `src/main/java/com/hzbank/risk/newsagent/service/common/persistent/OperNameLookup.java`
  - `src/main/java/com/hzbank/risk/newsagent/service/platform/PatrolPusherResolver.java`
- 修改源码：
  - `src/main/java/com/hzbank/risk/newsagent/service/platform/PatrolReportPdfService.java`
  - `src/main/java/com/hzbank/risk/newsagent/service/platform/PatrolListExcelService.java`
  - `src/main/java/com/hzbank/risk/newsagent/service/platform/RunArchiveService.java`
  - `src/main/java/com/hzbank/risk/newsagent/service/common/persistent/OperService.java`
  - `src/main/java/com/hzbank/risk/newsagent/service/common/persistent/impl/NewsPatrolServiceImpl.java`
  - `src/main/java/com/hzbank/risk/newsagent/controller/mcp/NewsPatrolCustomerQueryController.java`
  - `src/main/java/com/hzbank/risk/newsagent/dto/tripartite/newspatrol/NewsPatrolCustomerItem.java`
  - `src/main/java/com/hzbank/risk/newsagent/entity/platform/BsgNewsPatrolCustomersEntity.java`
  - `src/main/java/com/hzbank/risk/newsagent/mapper/platform/BsgNewsPatrolCustomersMapper.java`
  - `src/main/resources/mapper/platform/BsgNewsPatrolCustomersMapper.xml`
  - `risk-news-mcp/src/main/java/com/hzbank/risk/mcp/platform/opinion/PublicOpinionAnalyzerMcpServer.java`
- 新增字体与许可文件：
  - `src/main/resources/fonts/NotoSerifSC-Regular.ttf`
  - `src/main/resources/fonts/NotoSerifSC-Bold.ttf`
  - `src/main/resources/fonts/NotoSerifSC-OFL.txt`
  - `src/main/resources/fonts/NotoSerifSC-README.md`
- 新增/修改 SQL 与文档：
  - 新增：`scripts/sql/migrations/V0015__patrol_customer_relation_and_path.sql`
  - 修改：`scripts/sql/tidb_schema.sql`
  - 修改：`scripts/sql/intranet_schema_upgrade.sql`
  - 修改：`docs/TIDB_SCHEMA.md`
  - 修改：`docs/release-1218/README.md`、`docs/release-1218/sync-20261218-intranet.sql`、`docs/release-1218/intranet-sql-checklist.sql`
- 新增/修改测试：
  - 新增：`src/test/java/com/hzbank/risk/newsagent/controller/mcp/NewsPatrolCustomerQueryControllerTest.java`
  - 新增：`src/test/java/com/hzbank/risk/newsagent/service/common/persistent/impl/NewsPatrolServiceImplTest.java`
  - 新增：`src/test/java/com/hzbank/risk/newsagent/service/platform/PatrolPusherResolverTest.java`
  - 修改：`src/test/java/com/hzbank/risk/newsagent/service/platform/PatrolReportPdfServiceTest.java`
  - 修改：`src/test/java/com/hzbank/risk/newsagent/service/platform/PatrolListExcelServiceTest.java`
  - 修改：`src/test/java/com/hzbank/risk/newsagent/service/platform/RunArchiveMarkdownTest.java`
  - 修改：`src/test/java/com/hzbank/risk/newsagent/service/platform/MultiReplicaRuntimeControlTest.java`

#### 内网待执行 SQL
- **必执行迁移**：`scripts/sql/migrations/V0015__patrol_customer_relation_and_path.sql`（已同步汇总至 [sync-20261218-intranet.sql](./sync-20261218-intranet.sql) 第 2.3 节与 `scripts/sql/intranet_schema_upgrade.sql`）：
  - 为 `bsg_news_patrol_customers` 新增可空列 `relation_desc varchar(255) DEFAULT NULL` 与 `conduction_path varchar(1000) DEFAULT NULL`；
  - **执行时机与部署顺序**：须在**部署新版平台后端之前**手工执行（紧随 V0014 之后），核对建表语句、行数、索引与外键无误后再部署新版平台后端，最后部署声明新可选字段的独立 MCP（`risk-news-mcp`）。

---

### （七）第 4 步：阶段四 Service 化（M1~M4 全闭环）

以**门禁四件套 0 改动**（`WorkflowGuard` / `WorkflowGateMiddleware` / `WorkflowState` / `WorkflowManifestValidator` 全程只读未动）与**原 v1 舆情智能体零改动可一键回滚**为前提，分 4 个里程碑完成阶段四 Service 化：

#### 1. M1：通用异步外部服务作业引擎（commit `63c873e`）
- **核心能力**：
  - 扩展会话状态 `waiting_async_job`，模型触发受控异步外部工具时安全挂起检查点、释放模型并发槽位与容器沙箱、写入 `jng_async_service_job`，在独立外部线程池（`asyncServiceJobExecutor`）基于 TiDB 行锁哨兵（`async_job_dispatch` / `async_job_recovery`）与租约认领异步执行；
  - 作业实时写回 `progress_json` 并按序落库 `ASYNC_SERVICE_DISPATCHED` / `ASYNC_SERVICE_PROGRESS` / `ASYNC_SERVICE_COMPLETED` / `ASYNC_SERVICE_FAILED` 审计事件；
  - 完成后自动高优（`priority=10`）重新入队触发 `async_job_resume` 恢复运行，若后续可达阶段无需容器命令则自动启用只读本地工作区恢复；支持跨副本取消同步与超时回收；
  - `AsyncServiceJobRegistry` 按现有 `WorkflowSpec.exit_requires.tools` 声明精确按需挂载受控工具，未声明的智能体（含 v1）与普通聊天绝不挂载。
- **涉及文件**：
  - SQL 与文档：`scripts/sql/migrations/V0014__async_service_job.sql`、`scripts/sql/tidb_schema.sql`、`docs/TIDB_SCHEMA.md`
  - 持久化与实体：`entity/platform/JngAsyncServiceJobEntity.java`、`mapper/platform/JngAsyncServiceJobMapper.java`、`resources/mapper/platform/JngAsyncServiceJobMapper.xml`、`resources/mapper/platform/JngAgentSessionMapper.xml`、`repository/platform/AsyncServiceJobRepository.java`、`repository/platform/SessionQueryRepository.java`、`repository/platform/SupervisorTaskRepository.java`
  - 异步框架与运行时：`runtime/async/{AsyncJobContext,AsyncJobOutcome,AsyncServiceJobHandler,AsyncServiceJobRegistry,AsyncServiceTool,ControlledToolProvider}.java`、`service/platform/{AsyncServiceJobDispatcher,AsyncServiceJobQueuedEvent,AsyncServiceJobService,RuntimeJournalService,RuntimeCommandService,SubagentTaskDispatcher,ChatService,SupervisorChatService}.java`、`runtime/{AgentScopeRuntime,RuntimeModels,RuntimeRecoveryService,SessionExecutionCoordinator,StageContextMiddleware,StageHistoryCompactor,StageToolHistory}.java`、`runtime/taskworkspace/StructuredToolResultOffloadMiddleware.java`、`runtime/supervisor/{CancelTaskTool,InspectTaskProgressTool,ListConversationTasksTool}.java`、`controller/platform/ChatController.java`、`dto/platform/{ChatDtos,SessionViews}.java`、`config/platform/{PlatformProperties,RuntimeExecutorConfiguration}.java`、`common/platform/constant/RecordStatus.java`
  - 测试：`runtime/AsyncServiceRuntimeTest.java`、`service/platform/AsyncServiceJobEngineTest.java`（及配套回归调整）

#### 2. M2：阶段四确定性排查 Service 与两大受控工具（commit `a84cb4a`）
- **核心能力**：
  - `CustomerScreeningService` 实现确定性五步客户排查流水线：读取阶段三 `work/transmission_output.json` → `formal_screening_allowed` 开关判定（不支持正式排查时自动短路输出空名单与原因）→ 渠道 A 具名企业查号 → 渠道 B 行业检索 → 渠道 C 上下游拓展（支持企业名反查与可配置开关）→ 渠道 D 行内关联图谱扩围（默认仅对渠道 A 核心种子扩围，`expand-industry-customers-in-atlas` 默认 `false` 随时可开）→ 按最高传导级别（`直接 > 间接 > 传导`）与主渠道优先级（`A > C > D > B`）去重合并、宽表批量核验、生成逐户 `relation_desc` 与 `conduction_path`、精确汇总 `total_used_amt` 并原子落盘 `work/screening_result.json`（带 SHA-256 指纹）；
  - 通过 `CustomerLookupAdapter`（默认 `LuceneCustomerLookupAdapter`，local fallback 切换 `LocalSnapshotCustomerLookupAdapter`）与 `RelationAtlasAdapter`（`DefaultRelationAtlasAdapter`）封装外部查号与图谱差异，带任务内缓存、有界并发信号量、单次超时保护与取消响应；
  - 受控异步工具 **`ExecuteCustomerScreening`**（`ExecuteCustomerScreeningJobHandler`）仅回传精简统计摘要与前 N 条代表样例，且 `requiresSandboxOnResume` 返回 `false`；
  - 受控同步落库工具 **`SavePatrolReport`**（`SavePatrolReportTool` / `SavePatrolReportToolProvider`）强校验入参（含 `report_summary <= 300` 字）并核对 `work/screening_result.json` 与已完成排查作业的 `result_sha256` 指纹后直接从磁盘读取全量去重客户（含 `relation_desc` 与 `conduction_path`）执行会话级幂等落库，彻底杜绝模型手抄/漏抄/篡改客户名单。
- **涉及文件**：
  - 配置与适配：`config/platform/ScreeningProperties.java`、`config/platform/PlatformProperties.java`、`service/screening/{CustomerScreeningService,CustomerLookupAdapter,LuceneCustomerLookupAdapter,LocalSnapshotCustomerLookupAdapter,RelationAtlasAdapter,DefaultRelationAtlasAdapter,ScreeningAdapterConfiguration}.java`
  - 受控工具与接口：`runtime/screening/{ExecuteCustomerScreeningJobHandler,SavePatrolReportTool,SavePatrolReportToolProvider}.java`、`runtime/StageArtifactResolver.java`、`runtime/taskworkspace/StructuredToolResultOffloadMiddleware.java`、`repository/platform/AsyncServiceJobRepository.java`、`controller/platform/ChatController.java`
  - 测试：`service/screening/{CustomerScreeningServiceTest,ScreeningAdaptersTest}.java`、`runtime/screening/{SavePatrolReportToolTest,Stage4ScreeningHarnessE2ETest}.java`、`controller/platform/ChatControllerDetailTest.java`

#### 3. M3：前端 `waiting_async_job` 轮询与实时进度展示（commit `469d57a`）
- **核心能力**：
  - `StatusBadge`、会话任务卡片（`AgentTaskCard`）、运行进度面板（`RunProgressPanel`）、任务进度面板（`TaskProgressPanel`）与对话任务看板（`useConversationPolling` / `useConversationTaskBoard`）完整识别 `waiting_async_job` 为活跃状态并持续轮询；
  - 新增 `asyncJobUtils.js` 解析 `active_async_job` 与 `ASYNC_SERVICE_*` 实时进度事件，动态呈现步骤名称、已完成/总计计数进度条、取消操作与失败告警；保持与人工检查点（`waiting_human`）及原 v1 智能体完全兼容。
- **涉及文件**：
  - 工具与 Composable：`web/src/composables/sessions/{asyncJobUtils,sessionTaskUtils,useAgentTaskCard,useTaskStagesAndCot}.js`、`web/src/composables/conversation/{useConversationPolling,useConversationTaskBoard}.js`、`web/src/composables/history/useHistoryFormatting.js`
  - 组件与页面：`web/src/components/common/StatusBadge.vue`、`web/src/components/sessions/{AgentTaskCard,RunProgressPanel,StageResultsPanel,TaskProgressPanel}.vue`、`web/src/views/agentTask/index.vue`、`web/src/views/skillWorkbench/library.vue`
  - 测试：`web/tests/{asyncJobUtils.test.js,waitingAsyncJobComposables.test.js}`、`web/tests/helpers/{mock-apis,mock-element-plus,mock-loader,register-mocks}.mjs`、`web/package.json`

#### 4. M4：独立可回滚 v2 舆情智能体配置、v2 SKILL 与全量回归收口
- **核心能力**：
  - 以下为 M4 初始版本。新版脚本在初始化后执行第七节，最终绑定见本章（十一）。
    - 新增独立智能体 **`agent-risk-patrol-analyst-v2`**（显示名称 `舆情风险排查（阶段四Service化）`），前 3 阶段自动继承现网 v1 舆情智能体（`risk-patrol-analyst`）当前绑定的 SKILL 版本与模型参数；
    - 新增独立不可变 v2 总控 SKILL（`skill-risk-patrol-orch-v2` / `risk-patrol-orchestrator-v2` / `sver-risk-patrol-orch-v2`）：仅使用现有 `workflow` 语法（零 `builtin_tools` 扩展），前 3 阶段与 v1 100% 一致，仅第 4 阶段 `final_report_and_save` 的 `exit_requires.tools` 声明 `[ExecuteCustomerScreening, SavePatrolReport]`；
    - 新增独立不可变 v2 阶段四 SKILL（`skill-risk-patrol-save-v2` / `risk-final-report-and-save-v2` / `sver-risk-patrol-save-v2`）：清晰 3 步流程（`ExecuteCustomerScreening` → `SavePatrolReport` → `PublishStageResult`），严格对齐最新两节式 PDF 模板（仅撰写 `1. 舆情事件概述` 与 `2. 舆情事件解析`）并严禁手抄客户名单；
    - 权限层彻底隔离：v2 仅绑定 `risk-common-mcp` 的 `["bd_search"]`，移除 `lookup_customer_by_name` 与 `public-opinion-analyzer-mcp` 全部 6 个旧阶段四工具；原 v1 智能体与全部 v1 SKILL **零改动**。
  - 幂等补齐 `scripts/sql/intranet_schema_upgrade.sql` 中的 `V0014`；追加整合 `docs/release-1218/` 全部交接文档与 SQL 清单；
  - 新增 `Stage4V2SeedWorkflowValidationTest.java` 自动化校验 v2 YAML 合法性、阶段流转与发布要求、受控工具仅对 v2 挂载（v1 与普通聊天不挂载）、v2 阶段四正文约束及全量 SKILL 资产零误报。
- **涉及文件**：
  - 新增：`scripts/sql/intranet_seed_stage4_service_v2.sql`
  - 新增测试：`src/test/java/com/hzbank/risk/newsagent/runtime/screening/Stage4V2SeedWorkflowValidationTest.java`
  - 修改：`scripts/sql/intranet_schema_upgrade.sql`、`docs/release-1218/README.md`、`docs/release-1218/sync-20261218-intranet.sql`、`docs/release-1218/intranet-sql-checklist.sql`

---

### （八）沙箱元数据标签清洗修复（兼容非 ASCII 智能体名）

#### 功能说明
1. **OpenSandbox 适配层核心兜底（`OpenSandboxSandbox`）**：新增 `sanitizeMetadataLabels` 与 `sanitizeMetadataLabelValue`，在 `createSandbox()` 传入 `builder.metadata(...)` 前强制清洗所有标签值以严格满足 OpenSandbox / Kubernetes Label 规范（`^[A-Za-z0-9]([-A-Za-z0-9_.]{0,61}[A-Za-z0-9])?$`）：过滤空白键值、纯合规 ASCII 原值保留不变、非法字符转为 `-` 并折叠连续横杠及去除首尾非字母数字、清洗后为空（如纯中文/全角符号）降级为确定性短哈希（`h-<sha256前12位>`）、超 63 字符截断并附加短哈希保证唯一。
2. **Runtime 源头可读性优化（`AgentScopeRuntime`）**：`buildSandboxFilesystemSpec` 同步写入合规 ASCII `agent_id`（`definition.id()`），并对 `agent_name` 做标签清洗（非 ASCII 展示名优先以合规 `agent_id` 兜底），在保留前端及数据库中文展示名 `舆情风险排查（阶段四Service化）` 不变的前提下彻底消除 `400 SANDBOX::INVALID_METADATA_LABEL` 阻断。

#### 涉及文件
- 修改：`src/main/java/com/hzbank/risk/newsagent/service/sandbox/opensandbox/OpenSandboxSandbox.java`
- 修改：`src/main/java/com/hzbank/risk/newsagent/runtime/AgentScopeRuntime.java`
- 测试：`src/test/java/com/hzbank/risk/newsagent/service/sandbox/opensandbox/OpenSandboxIsolationTest.java`
- 测试：`src/test/java/com/hzbank/risk/newsagent/runtime/AgentScopeRuntimeSandboxSpecTest.java`
- 文档：`docs/release-1218/README.md`

#### 内网待执行 SQL
无。

---

### （九）前端体验重构：PC 与手机端任务看板重构 + 「模型思考过程」默认隐藏（Item 9）

#### 功能说明
1. **统一 4 态筛选口径（纯前端，0 后端改动，0 新增 npm 依赖）**：
   - PC 与手机端看板筛选统一收口为 4 个常驻 Tab：`全部` / `进行中`（含 `running`、`waiting_async_job`、`queued`）/ `已完成` / `异常中断`（`failed`、`stopped`、`cancelled`、`interrupted`）；
   - 仅当 `waitingHuman > 0` 时动态条件展示「待确认」筛选与入口，平时不空占空间，同时保留既有 `waiting_human` 兼容代码。
2. **PC 端任务看板重构（commit `1e8b2b2`）**：
   - 移除 `TaskProgressPanel.vue` 顶部 `.wb-task-switcher` 小胶囊墙，升级右侧工作台为 **「任务看板 ↔ 当前详情」双视图切换 + 一键「宽屏」展开**（常规分屏单列、拖宽 ≥640px 或宽屏态自适应 2~3 列网格；单任务默认进详情、≥2 子任务默认进看板）；
   - 聊天顶栏 `.claw-stat-badge` 改为可点击按钮，点击直达工作台看板对应筛选 Tab；
   - 新增 `TaskBoardView.vue` 与 4 层结构 `TaskBoardCard.vue`（状态+标题+智能体 / 阶段与异步进度条 / 耗时+更新时间+PDF/Excel/MD 快捷预览下载芯片 / 停止、取消排队、重试、发邮件、查看详情）；详情顶栏改为「← 返回看板 + 任务切换下拉器」并补齐失败「重试」与「去确认」入口；
   - `fileHelper.js` 与 `TaskMailDialog.vue` 将 `.xlsx/.xls` 细分为独立绿色 `Excel` 徽章；`useTaskStagesAndCot.js` 补齐 `props.task` 可选链空值防御。
   - **单页三段式统一布局重构（Item 10）**：取消 `[任务看板 N | 当前详情]` 双 Tab 切换与详情子导航，重构为极简统一顶栏 + **顶部任务看板**（≥2 个任务默认约 1/3 高度、单任务紧凑贴合、支持「放大列表 / 还原」至 70% 与垂直拖拽分隔条调高，双击恢复 1/3，动态钳制预留中区 ≥156px 防裁切；卡片收紧为紧凑 3 行且单击即联动选中，放大态双击或点「查看进展」还原聚焦）+ **中区当前选中任务详情**（单行任务头、独立滚动阶段区保底 `min-height: 76px`、默认折叠思考过程条，展开态限高且若上区放大或超过 45% 自动还原 1/3 防压扁）+ **底部固定工作区产物区**（常驻最底部独立滚动，支持作用域切换与当前任务产物高亮、PDF/Excel/MD 徽章与预览/下载/发邮件）。涉及 6 个 `web/` 文件，内网 SQL：无。
3. **手机端全屏工作台任务看板与 `waiting_async_job` 全链路修复（`feat(mobile)` 提交）**：
   - 保留 `FSHeaderTagBar` 右侧入口（升级为 `工作台(N)`）打开全屏独立页面 `TaskOverviewView.vue`（`van-popup position="right" width:100% height:100%`），顶部内置分段 Tab **`任务看板 (N)` | `工作区产物 (M)`** + 4 态横向滑动筛选条 + 紧凑任务卡片（状态胶囊、异步进度条、耗时、产物快捷预览芯片、停止/重试/发邮件/查看详情），点击卡片进入全屏 `SubtaskProgressView.vue` 并保留看板筛选态；
   - 升级 `SubtaskProgressView.vue`：补齐 `waiting_async_job` 进度区块与停止按钮、挂载默认折叠的 `ThoughtProcess.vue`（`v-if="visible"` 确保重进与切换任务均自动重置）与本任务产物快捷入口；
   - 新增 `mobile/FS_riskagent/utils/asyncJobUtils.js`，补齐 `useTaskBoard.js`、`useConversationPolling.js`、`useTaskDisplay.js`、`useSubtaskCardView.js`、`SubtaskCard.vue`、`WorkspaceFilesPanel.vue`、`HistoryItem.vue`（合并 `waiting_async_job_count` 到「运行 N」角标），修复异步排查提前停轮询及误显「已终止」问题；
   - `SubtaskCard.vue` 人工确认提示条条件收紧为 `isWaitingHuman && task.pendingInteraction`，防止残留陈旧审核对象误显。
4. **「模型思考过程」默认隐藏、按需展开（PC + 手机端完全统一）**：
   - 默认一律收起（`false`），切换任务或重进页面强制重置收起，运行中绝不自动展开，仅在折叠条刷新「模型思考过程 · 共 N 条」+ 单行实时/历史摘要预览（`extractLatestCotPreview`），整条可点击；
   - PC 端折叠态释放空间给执行阶段与工作区产物区（`.wb-file-rows` `max-height` 提至 `210px`），展开态限高 `36% / max-height: 300px`，不再 50/50 强压阶段区；手机端 `ThoughtProcess.vue` 补齐 `task?.status` / `events?.length` 空值防御。

#### 涉及文件
- **PC 端 `web/`（commit `1e8b2b2`；Item 10 单页三段式重构涉及 6 个文件，内网 SQL：无）**：
  - 新增：`web/src/components/sessions/TaskBoardCard.vue`、`web/src/components/sessions/TaskBoardView.vue`
  - 修改：`web/src/components/sessions/TaskProgressPanel.vue`、`web/src/components/sessions/TaskMailDialog.vue`、`web/src/components/sessions/AgentTaskCard.vue`、`web/src/composables/sessions/sessionTaskUtils.js`、`web/src/composables/sessions/useTaskStagesAndCot.js`、`web/src/composables/agentTask/conversation/useConversationTaskBoard.js`、`web/src/utils/fileHelper.js`、`web/src/views/agentTask/index.vue`、`web/tests/waitingAsyncJobComposables.test.js`
  - Item 10 改动文件：`web/src/components/sessions/TaskBoardCard.vue`、`web/src/components/sessions/TaskBoardView.vue`、`web/src/components/sessions/TaskProgressPanel.vue`、`web/src/composables/agentTask/conversation/useConversationTaskBoard.js`、`web/src/views/agentTask/index.vue`、`web/tests/waitingAsyncJobComposables.test.js`
- **手机端 `mobile/`（`feat(mobile)` 提交）**：
  - 新增：`mobile/FS_riskagent/utils/asyncJobUtils.js`、`mobile/FS_riskagent/tests/asyncJobUtils.test.js`
  - 修改：`mobile/FS_riskagent/composables/riskTaskPage/conversation/useConversationPolling.js`、`mobile/FS_riskagent/composables/riskTaskPage/conversation/useTaskBoard.js`、`mobile/FS_riskagent/composables/riskTaskPage/taskDisplay/useSubtaskCardView.js`、`mobile/FS_riskagent/composables/riskTaskPage/taskDisplay/useTaskDisplay.js`、`mobile/FS_riskagent/views/riskScreening/component/history/HistoryItem.vue`、`mobile/FS_riskagent/views/riskTaskPage/components/drawer/SubtaskProgressView.vue`、`mobile/FS_riskagent/views/riskTaskPage/components/drawer/TaskOverviewView.vue`、`mobile/FS_riskagent/views/riskTaskPage/components/task/SubtaskCard.vue`、`mobile/FS_riskagent/views/riskTaskPage/components/thought/ThoughtProcess.vue`、`mobile/FS_riskagent/views/riskTaskPage/components/workspace/WorkspaceFilesPanel.vue`、`mobile/FS_riskagent/views/riskTaskPage/index.vue`
- **文档**：
  - 修改：`docs/release-1218/README.md`

#### 内网待执行 SQL
无。

---

### （十）多 Run 时间线、过程归档和阶段四回执（Item 8）

#### 功能说明
1. 会话详情与分析过程 Markdown 按运行创建时间、运行 ID 和事件序号汇总。保留最新运行、人工或异步挂起及成功的运行。失败、中断或停止的历史运行仅在本会话产生阶段结果时保留，排除无产出的重试片段。
2. SQL 先按事件类型过滤，再取最新记录并还原为时间升序。会话详情最多 2000 条，含思考、文本、工具、异步进度与门禁审计。归档最多 4000 条思考与文本增量。恢复后仍能看到窗口内的前序过程，对话详情按 Run 分别合并文本块。
3. `ExecuteCustomerScreening` 回执在 `summary_json` 增加 `tier_summary`（直接、间接、传导）、`industry_distribution`、`branch_distribution`。行业和机构按金额、户数降序列前十，其余合并为“其他”。全量核验数据的分组合计与总额一致，样例补充 `industry_agg`。
4. 只读恢复时 `read_file`、`list_files`、`grep_files`、`glob_files` 的根目录是 `work/`。启用卸载时 `task_read_json_page` 也使用不带 `work/` 的相对路径。`SavePatrolReport` 和 `PublishStageResult` 的文件引用保留 `work/`。官方脚本通过单条 `execute` 直接运行，省略 `working_directory` 或仅填 `.`，禁止追加 `; echo`、管道或 `||`。

#### 涉及文件
- 后端（`src/main/java/com/hzbank/risk/newsagent/`）修改 `mapper/platform/JngAgentRunEventMapper.java`、`repository/platform/SessionQueryRepository.java`、`service/platform/RunArchiveService.java`、`service/screening/CustomerScreeningService.java`、`runtime/AgentScopeRuntime.java`。
- Mapper 修改 `src/main/resources/mapper/platform/JngAgentRunEventMapper.xml`。
- 测试（`src/test/java/com/hzbank/risk/newsagent/`）新增 `service/platform/SessionTimelineEventsTest.java`，修改 `service/platform/RunArchiveMarkdownTest.java`、`service/screening/CustomerScreeningServiceTest.java`、`runtime/AgentScopeRuntimeSandboxSpecTest.java`。

#### 内网待执行 SQL
无新增 DDL。复用现有运行会话和事件序号索引。

---

### （十一）v2 智能体四阶段 SKILL 耗时优化（Item 8）

#### 功能说明
仅为 `agent-risk-patrol-analyst-v2` 切换以下 5 条固定绑定。各版本均为新发布的 `version_no = 2`，保留 v1 绑定、原版本及历史任务快照。只有 v2 专用总控与阶段四 SKILL 更新默认版本指针。

| 阶段 | 新版本 ID | 执行要求 |
|---|---|---|
| 总控 | `sver-risk-patrol-orch-v2-r2` | 阶段一仍强制 `bd_search`，阶段二按需补核，四阶段都必须发布产物，阶段四仍强制排查与保存 |
| 真实性核验 | `sver-news-truth-verify-v2` | 一轮并行搜索 2~3 次，通过 `verified_sources` 交接来源、日期、URL 和关键事实 |
| 事件理解 | `sver-event-anayalize-v2` | 并行读参考资料和取时间，复用来源，仅在硬事实缺口时一轮补搜至多 2 次，交接锚点与量化依据 |
| 传导分析 | `sver-transmission-v2` | 按锚点并行读取输入、规则和对应模板，禁止业务 MCP，交接核心链路 |
| 报告落库 | `sver-risk-patrol-save-v2-r2` | 恢复后结合 `previous_stage_results` 和排查回执撰写两节正文，依次保存、发布、回复，缺字段时再定向读取 |

#### 涉及文件
- 修改 `scripts/sql/intranet_seed_stage4_service_v2.sql`、`src/test/java/com/hzbank/risk/newsagent/runtime/screening/Stage4V2SeedWorkflowValidationTest.java`。
- 更新本目录 `README.md`、`intranet-sql-checklist.sql` 和 `sync-20261218-intranet.sql`。

#### 内网待执行 SQL
无新增 DDL。部署本次后端后，新装或已有旧版 v2 的环境均在同一连接执行新版 `scripts/sql/intranet_seed_stage4_service_v2.sql`。先按 [核查清单第 1.7 节](./intranet-sql-checklist.sql) 确认版本号 2 未被其他发布占用，事件理解和传导分析的初始版本分别具备 5 项和 10 项原始资产。若版本冲突或资产缺失，先核对发布记录，禁止覆盖已发布版本。执行后确认 `patrol_r2_ready = 1`，再核对绑定、校验和与资产数。

---

### （十二）多 Run 耗时与 PC 任务进度（Item 11）

1. **后端**在异步或人工恢复、重试及重新排队时保留会话首次 `started_at`，认领 Run 时补齐该轮启动时间。会话列表、详情和任务看板按已结束的前置 Run 校正历史耗时。看板批量查询启动时间与排队位次，单 Run 的首次排队时间不计入耗时。
2. **PC 端**移除执行阶段和任务卡片中多行重复的「后台服务进度更新」列表，保留实时步骤、计数和进度条。计时器兼容空格分隔的日期时间、ISO 时间和毫秒时间戳。

#### 涉及文件
- 后端 Java（相对 `src/main/java/com/hzbank/risk/newsagent/`）包括 `mapper/platform/JngAgentSessionMapper.java`、`mapper/platform/projection/SessionStartProjection.java`、`repository/platform/SupervisorTaskRepository.java`、`service/platform/RuntimeJournalService.java`、`service/platform/SupervisorChatService.java`。
- 后端 SQL 映射与测试包括 `src/main/resources/mapper/platform/JngAgentSessionMapper.xml`、`src/main/resources/mapper/platform/JngAgentRunMapper.xml`、`src/test/java/com/hzbank/risk/newsagent/service/platform/AsyncServiceJobEngineTest.java`。
- PC 组件包括 `web/src/components/sessions/AgentTaskCard.vue`、`web/src/components/sessions/TaskProgressPanel.vue`。
- PC 逻辑与测试包括 `web/src/composables/sessions/useAgentTaskCard.js`、`web/src/composables/sessions/useTaskElapsedTimer.js`、`web/src/composables/sessions/useTaskStagesAndCot.js`、`web/tests/waitingAsyncJobComposables.test.js`。

#### 内网待执行 SQL
本项无新增 SQL，无需回填历史数据。

---

### （十三）全链路跨线程 MDC 追踪与中文交易日志补全（Item 12）

#### 功能说明
1. **全链路跨线程 MDC 追踪上下文透传底座**：
   - **Logback 格式升级与生产模板修正**：`logback-spring.xml` 与 `logback-spring-prd.xml` 统一升级为 `%d{yyyy-MM-dd HH:mm:ss.SSS} [${APP_NAME},%X{traceId:-},%X{spanId:-}] [%thread] [%X{operNo:--}|%X{convId:--}|%X{sessionId:--}|%X{runId:--}|%X{jobId:--}] %-5level %logger{60} - %msg%n`（保持行内日期时间前缀与 `[app,traceId,spanId]` 兼容）；同时修正 `logback-spring-prd.xml` 中遗留 `APP_NAME=micro-client-example` 为 `risk-agent`、`com.hzbank` 生产日志级别由 `DEBUG` 调整为 `INFO`。
   - **MDC 工具与切面缺陷修复**：修复 `MdcUtils.remove(String key)` 误删 `spanId` 的既有 Bug，新增 `MdcScope`（`AutoCloseable`，精确快照还原、空快照清理脏值、区分衍生子线程透传与新任务权威重建），重构 `MdcRunnable`/`MdcCallable`/`MdcSupplier` 与 `MdcThreadPoolExecutor`（消除双重包装）；`XxlJobAspect` 改为 `@Around` 并在 `finally` 清理 MDC。
   - **全线程池、Reactor、HTTP 与 MCP 透传**：新增 `ContextPropagatingTaskDecorator`（合并 `LaunchedClassLoader` TCCL 绑定与 MDC 透传）统一装配至 `agentRuntimeExecutor`、`asyncServiceJobExecutor`、`chatRuntimeExecutor`、`nasArchiveExecutor`、`chatHttpExecutor`；新增 `ReactorMdcPropagationConfiguration` 通过 `Schedulers.onScheduleHook("risk-agent-mdc", ...)` 解决 `boundedElastic-*`/`parallel-*` 脱链；新增 `TraceContextFilter` 全量兜底生成/复用 `traceId`/`spanId` 并回写 `trace-id` 响应头（覆盖 SSE 与文件下载）；`AuthJetInterceptor` 写入 `operNo`，`McpToolInvokeAspect`/`NewsPatrolCustomerQueryController` 绑定三级 ID，`McpClientFactory` 出站补齐 `traceparent`/`X-B3-*`；阶段四双并发池改用 `MdcThreadPoolExecutor`。
   - **零 DDL 同副本 `traceId` 延续**：新增有界缓存 `SessionTraceCache`（Caffeine TTL 2h，`sessionId -> originTraceId`），同副本异步出队延续源 HTTP `traceId`，跨副本/重启自动生成新 32 位 hex `traceId` 并依赖完整业务 MDC 100% 串联。
2. **9 大交易生命周期中文主线日志补全与降噪**：
   - 新增无状态日志脱敏与耗时辅助类 `LogSupport`（耗时 `costMs`、单行截断脱敏摘要 ≤200 字符、命令白名单摘要），覆盖 HTTP 对话受理、主智能体流式推理与工具派发、子任务调度限流、执行协调与心跳续租、运行时 SKILL/MCP 装配与瞬时重试、OpenSandbox 全生命周期/命令/文件传输、阶段流转与门禁拦截（`UpdateStageTool`/`PublishStageResultTool`/`WorkflowGateMiddleware`/`SandboxScriptGuardMiddleware` 仅补只读中文日志，逻辑与返回值 0 改动）、异步作业与阶段四客户排查汇总（仅打汇总计数与耗时，严禁客户明细）、产物归档（`[产物归档]`）/PDF/Excel 导出/故障恢复/命令入口与邮件耗时；
   - 删除 `OpenSandboxSandbox` 打印 `SandboxRenewResponse@xxx` 的脏日志；将 `SubagentTaskDispatcher` 每 5 秒空转心跳（`dispatched == 0`）与 `AuthJetInterceptor` `originUrl` 降级为 `DEBUG`，严禁流式 delta 打 `INFO`。

#### 涉及文件
- **日志配置**：`src/main/resources/logback-spring.xml`、`src/main/resources/logback-spring-prd.xml`
- **追踪核心与工具（相对 `src/main/java/com/hzbank/risk/newsagent/`）**：新增 `util/MdcScope.java`、`util/SessionTraceCache.java`、`util/LogSupport.java`、`config/TraceContextFilter.java`、`config/platform/ContextPropagatingTaskDecorator.java`、`config/platform/ReactorMdcPropagationConfiguration.java`；修改 `util/{MdcUtils,MdcRunnable,MdcCallable,MdcSupplier,MdcThreadPoolExecutor}.java`
- **线程池、Web 与切面**：修改 `config/platform/{RuntimeExecutorConfiguration,NasArchiveExecutorConfiguration,ChatWebConfiguration}.java`、`config/AuthJetInterceptor.java`、`controller/common/ResponseBodyAdviceController.java`、`controller/mcp/NewsPatrolCustomerQueryController.java`、`aop/aspect/{XxlJobAspect,McpToolInvokeAspect}.java`
- **交易生命周期 9 大节点**：修改 `controller/platform/ChatController.java`、`service/platform/{SupervisorChatService,SubagentTaskDispatcher,RuntimeCommandService,AsyncServiceJobService,AsyncServiceJobDispatcher,RunArchiveService,PatrolReportPdfService,PatrolListExcelService}.java`、`runtime/supervisor/DispatchSubagentTool.java`、`runtime/{SessionExecutionCoordinator,AgentScopeRuntime,McpClientFactory,UpdateStageTool,PublishStageResultTool,WorkflowGateMiddleware,SandboxScriptGuardMiddleware,RuntimeRecoveryService}.java`、`service/sandbox/opensandbox/{OpenSandboxSandbox,OpenSandboxLifecycleManager}.java`、`service/screening/CustomerScreeningService.java`、`service/ExternalCall/impl/MailServiceImpl.java`
- **专项测试（相对 `src/test/java/com/hzbank/risk/newsagent/`）**：新增 `util/MdcScopeAndUtilsTest.java`、`config/TraceContextFilterTest.java`、`config/platform/{ContextPropagatingTaskDecoratorTest,ReactorMdcPropagationTest}.java`、`runtime/SessionExecutionCoordinatorMdcTest.java`、`service/screening/CustomerScreeningMdcPropagationTest.java`

#### 内网待执行 SQL
无。

---

### （十四）PC 端工作区产物统一「发邮件」按钮与默认勾选 PDF/Excel（Item 13）

#### 功能说明
1. **统一顶栏「发邮件」按钮（对齐手机端 `WorkspaceFilesPanel.vue`）**：
   - 移除 `TaskProgressPanel.vue` 底部「工作区产物」每条文件行右侧重复的「发邮件」按钮与无用 `openFileMailDialog` 方法，保留「预览」「下载」；
   - 在「工作区产物」顶栏「收起 / 展开」紧邻左侧放置统一「发邮件」按钮（当当前筛选范围 `visibleFiles.length > 0` 且非「当前任务 + 活跃运行态」时显示），随当前作用域（当前任务 / 汇总 / 全部）发送对应产物集合，并保留看板卡片 `TaskBoardCard.vue` 的「发邮件」快捷入口。
2. **弹窗多选并默认勾选报告 PDF 与名单 Excel（对齐手机端 `SendMailDrawer.vue`）**：
   - 在 `web/src/utils/fileHelper.js` 抽离纯函数 `DEFAULT_MAIL_FILE_EXTS`、`getMailFileKey`、`isDefaultMailFile`、`selectDefaultMailFiles`、`buildMailAttachmentPayload`；
   - 打开 `TaskMailDialog.vue` 时升级为受控 `el-checkbox` 多选表格（含表头全选、半选态、整行点击切换与 `已选 N 个` 计数），默认精准勾选 `.pdf` / `.xlsx` / `.xls`（忽略大小写，按 `target` 去重），排除 `.md` 等分析过程文件，无 PDF/Excel 时安全返回 `[]`；
   - 提交时组装 `{ conversationId, sessionId, fileName, fileNames, files, receiverOperList }` 复用后端现有 `MailController` 多附件接口，0 后端改动。

#### 涉及文件
- 修改：`web/src/utils/fileHelper.js`、`web/src/composables/sessions/useTaskMailDialog.js`、`web/src/components/sessions/TaskMailDialog.vue`、`web/src/components/sessions/TaskProgressPanel.vue`
- 新增测试：`web/tests/taskMailSelection.test.js`
- 文档：`docs/release-1218/README.md`

#### 内网待执行 SQL
无。

---

### （十五）受控工作流 `@agent` 上下文隔离与入口前置准入门禁（Item 14）

#### 问题背景
1. 同一对话中切换 `@受控工作流智能体` 时，旧实现将跨智能体历史消息、已取消/停止/失败任务占位文本、主智能体实时任务看板与对话摘要（`summary`）全部拼入 `input`，导致无关旧事件污染新任务；
2. 用户显式 `@受控工作流智能体` 但仅输入“你好”“在吗”“测试”等纯寒暄或无具体任务对象内容时，仍直接创建 `jng_agent_session` 并拉起容器沙箱与多阶段流程，造成资源浪费。

#### 核心方案
1. **对话上下文严格隔离（`ChatService` / `ChatLimits`）**：
   - **受控工作流智能体**（绑定声明 `workflow` 清单的总控 SKILL）：`input` 仅传本轮原话和有效附件的识别结果，不拼接历史消息与 `summary`；
   - **自由模式智能体**：仅保留同 `agentId` 的成功成对消息，按 `requestId` 剔除关联 `cancelled`/`stopped`/`failed` 任务的消息对与主智能体静态任务看板，移除跨智能体 `summary`，字符上限收紧为 `FREE_AGENT_MAX_HISTORY_CHARACTERS = 3000`。
2. 初版仅检查显式选择的受控工作流，主控开启时将被拦截的消息交回主控。这部分已由下节的共享准入替代。保留请求级总控画像缓存，供准入与任务上下文隔离复用。

#### 涉及文件
- **后端生产代码（相对 `src/main/java/com/hzbank/risk/newsagent/`）**：
  - 新增：`config/platform/WorkflowIntakeGateProperties.java`、`service/platform/WorkflowIntakeGateService.java`
  - 修改：`common/platform/constant/ChatLimits.java`、`controller/platform/ChatController.java`、`repository/platform/RuntimeConfigurationRepository.java`、`service/platform/ChatService.java`
- **配置**：修改 `src/main/resources/application.yml`（不改动 `application-local.yml`）
- **测试（相对 `src/test/java/com/hzbank/risk/newsagent/`）**：
  - 新增：`controller/platform/ChatControllerIntakeDowngradeTest.java`、`service/platform/ChatServiceContextIsolationTest.java`、`service/platform/WorkflowIntakeGateServiceTest.java`
  - 修改：`controller/platform/ChatControllerDetailTest.java`
- **文档**：修改 `docs/release-1218/README.md`

#### 新增配置项及默认值（`application.yml`，前缀 `platform.workflow-intake-gate`）
- `enabled`: `true`（环境变量 `PLATFORM_WORKFLOW_INTAKE_GATE_ENABLED`）
- `max-llm-check-chars`: `120`（环境变量 `PLATFORM_WORKFLOW_INTAKE_GATE_MAX_CHARS`）
- `llm-timeout-ms`: `3000`（环境变量 `PLATFORM_WORKFLOW_INTAKE_GATE_TIMEOUT_MS`）

#### 内网待执行 SQL
无（零 DDL，不改动任何 SKILL、前端或门禁四件套）。

### （十六）所有子智能体共用新任务准入

**状态**　`749dba5` 已通过独立复审。以下为后端行为及离线验证基线，独立探针使用模拟依赖，不代表真实模型、OCR、数据库或容器联调结果。

#### 功能和执行顺序
- 同步 `/messages` 与 SSE `/messages/stream` 共用 `ChatController.processMessage`。先由 `ChatService.inspectIncoming` 校验操作员与对话归属、原请求身份和并发状态，再读附件、加载意图上下文和写识别日志。需要 OCR 或自动路由时，在短事务内用 `active_request_id` 和 `active_since` 临时占用会话，外调不持有行锁。消息事务校验并接管占用，失败或查询短路只释放自己的临时占用。
- `TurnInput` 区分原请求与服务端衍生信息。用户消息保留原话和显式目标，助手消息记录实际路由目标。附件路径、识别文本及本轮请求 ID 通过已有图片日志关联。直连 `rawInputText` 为原话，任务输入附加识别内容。仅自由模式可补充同目标已成功的历史。主控收到原话和识别结果，派发工具仍负责编写子任务摘要。
- 已保存请求重放按会话、请求 ID、正文、显式目标、指定模型及原始附件路径核对。一致则复用已有视图，不重复识别、留痕或派发。不同内容复用同键返回 409。仅最新失败轮次允许原位重试，复用已绑定的识别结果与助手消息实际目标。已有会话重试、人工检查点、异步恢复和调试 `/runs` 不创建新子任务，保持原有处理方式。
- 自由模式和受控工作流均先按完整语句区分寒暄、无对象输入、询问能力范围与要求执行具体操作。明确咨询只引用目标公开名称和说明，缺少说明时如实提示，未指定目标时引导选择，不探测环境、不显示内部提示或判定理由。直答完成一对消息，不创建任务卡、任务会话、队列项、沙箱或归档产物，不回流主控。SSE 返回 `accepted`、`complete`。主控关闭时显式选择、意图路由和默认目标同样适用。
- 无显式目标且开启主控时，明确的寒暄或能力咨询在注册工具前直答。简短同意仅在当前用户同一会话中，紧邻成功的主控执行确认问题时有效。`dispatch_subagent` 先查目标白名单及已有派发键，再对新任务按用户原话判定。工具改写或引用不能充当用户请求。写入或编辑主控文档前复用本轮准入状态。拒绝后不能再次派发或写入文件。
- 无主控且意图为 `FOLLOWUP_QUERY` 时，仅已有可跟进任务且明确询问进度、无新附件的消息在两种入口直接返回当前视图。误分为跟进的能力咨询继续按目标公开说明直答。
- 独立 `POST /api/v1/sessions` 绑定对话时先核验归属，使用 `raw_input_text`，缺省使用 `input_text`。拒绝返回 HTTP 422 及公开答复，不写聊天消息。通过后保留 201。聊天和独立建会话请求兼容 snake_case 和现有驼峰字段。

#### 重试和咨询边界
- **B1　图片重试**　只有通过归属校验、对话中最新的 `failed` 轮次，才允许 PC 使用相同 `request_id`、正文、显式目标和原模型，省略 `filePath`（或传 `null`）原位重试。复用该会话该请求已绑定的原图路径与成功识别文本，不重新读图、调用 OCR 或路由。原图路径显式传空串或换图、请求载荷不符、已出现更新消息，均返回 409。带图的 `pending` 和 `succeeded` 重放仍须传原路径，省略则返回 409。越权访问返回 404。无法取得已绑定的有效识别文本时返回 422。
- **B2　主控开关**　`platform.supervisor.enabled=false` 且失败轮次没有原先的子智能体目标时，同步和 SSE 预检均返回 HTTP 409、`application/json`，响应为 `{"detail":"主智能体已关闭，无法原位重试。请指定智能体后作为新消息发送。"}`。此时不建流、不切换目标、不派发。已有显式目标或历史路由目标的失败轮次仍可原位重试。主控开启时，未指定目标且无历史子目标的重试可进入主控。
- **B3　能力与执行**　快筛要求范围疑问词紧跟能力动词。“你能查恒大什么报告？”“能帮我查万科什么数据？”等带实体的查询进入正常业务判定。“你能生成PDF吗？”“你能分析Excel文件吗？”“你能生成多少种文件格式？”只询问能力，不调用准入模型，不建任务、沙箱或产物。“请生成PDF”“你能分析这份Excel文件吗？”“你能分析report.pdf吗？”按明确执行请求处理。
- **422 契约**　聊天入口的能力咨询正常返回会话或 SSE 直答。独立建会话接口没有对话消息对，准入拒绝时以 HTTP 422 JSON 的 `detail` 返回答复。首次图片不可用或识别无效时，同步返回 422，已建立的 SSE 发送 `error` 并结束。

#### 修复前后证据
`749dba5` 的四类核心专项 161 项全部通过。开发专项另含详情和异步作业两类，共 181 项，均已计入全量验证。独立复审扩展探针 80/80 通过。下表记录模拟依赖下的主要回归场景。

| 检查项 | 修复前 | 修复后与测试位置 |
| --- | --- | --- |
| 能力范围与执行 | “你能生成哪些文件格式？”“你能分析哪些文件？”“你能运行什么代码？”会触发任务，“请分析一下”被当作明确执行 | `WorkflowIntakeGateServiceTest`、`ChatControllerIntakeDowngradeTest.scopeQuestionNeverCreatesSessionInSyncOrStream` 与 `SubagentIntakeDispatchTest` 验证模型不可用时仍直答，派发改写不建任务。含具体对象的问句、混合请求、短算式与“恒大暴雷”有放行对照 |
| 确认和时序 | “是否要重试？”“是否继续分析恒大暴雷？”“需要我生成报告吗？”之后的“好的”被拦 | `shortConsentOnlyConfirmsAnImmediateExecutionQuestion`、`noConsentForStaleFailedOrOtherTargetQuestions` 覆盖上述确认及失败、过时、其他目标和普通聊天反例 |
| 归属及错误响应 | 两种入口在拒绝前已读图、做意图识别或留痕。流式客户端仅接受 SSE 时预检异常还会触发内容协商错误 | `ownershipIsRequiredBeforeOcrOrRouting` 验证拒绝前无上述调用。`ssePreflightRejectsConflictsAndUnauthorizedRequestsBeforeStartingStream` 用真实请求头验证流建立前返回 409 或 404 JSON |
| 附件和重放 | OCR 覆盖用户约束，重放发生识别或目标漂移，缺失附件也可能建任务 | `successfulOcrRetainsUserInstructionAndOnlyEnrichesExecution`、`sameRequestReplaysWithoutOcrOrRoutingAndRejectsChangedPayload`、`failedLatestAttachmentReusesBoundOcrAndTargetWithoutRouting` 验证原文与识别结果分离、跨入口重放只有一次识别和建任务、异载荷拒绝、失败原位重试 |
| 其他入口 | 跟进短路在两个入口行为不同，主控可能先写文件，独立接口 snake_case 原话未生效 | `progressQueryWithActiveTaskShortCircuitsOnBothTransports`、`capabilityOverridesMisclassifiedFollowupOnBothTransports`、`rejectionBeforeWorkspaceWritePreventsArchiveAndSubsequentDispatch` 及 MockMvc 双接口用例通过 |

#### 涉及文件
以下 Java 路径分别相对 `src/main/java/com/hzbank/risk/newsagent/` 与 `src/test/java/com/hzbank/risk/newsagent/`。
- 新增生产文件 `common/platform/constant/IntakeMessages.java`。
- 修改生产文件 `common/platform/exception/ApiExceptionHandler.java`、`config/platform/WorkflowIntakeGateProperties.java`、`controller/platform/{ChatController,SessionQueryController}.java`、`dto/platform/{ChatDtos,RuntimeRequests}.java`、`repository/platform/{ChatRepository,JngAigcImageParseLogRepository}.java`、`runtime/supervisor/{DispatchSubagentTool,WorkspaceEditFileTool,WorkspaceWriteFileTool}.java`、`service/platform/{WorkflowIntakeGateService,ChatService,SupervisorChatService,SubagentTaskDispatcher}.java`。
- 新增测试 `service/platform/SubagentIntakeDispatchTest.java`。
- 修改测试 `controller/platform/{ChatControllerDetailTest,ChatControllerIntakeDowngradeTest}.java`、`service/platform/{ChatServiceContextIsolationTest,WorkflowIntakeGateServiceTest,AsyncServiceJobEngineTest}.java`。
- 发布说明 `docs/release-1218/README.md`。

#### 配置与限制
- 沿用上一节 `platform.workflow-intake-gate` 的三个配置项及环境变量。默认开启，关闭时跳过准入，仍校验归属、附件和幂等。工作流核心门禁、SKILL、前端、依赖和本地配置均未改动。
- 未命中快筛的短文本交轻量模型判定。超过配置长度、超时、队列满、异常或响应非法时沿用原策略放行。少见措辞可能被误判，能力回复取决于目标公开说明。主控处理不确定请求时，工具调用之前已发出的流式文本无法撤回。
- 空白正文仍由 `@NotBlank` 拒绝。只有成功读取、有非空识别结果且有日志 ID 的附件可作为执行依据。附件身份按原始路径比较，不比较文件字节。失败重试省略路径的例外见 B1。旧版已丢失的原话或原始目标无法回填，重放不匹配时返回 409。停用的普通问答开关 `web_search_enabled` 不参与当前智能体链路的幂等判定。
- 外调预占期间并发请求返回 409，异常退出沿用会话过期回收机制。预处理失败、查询短路等未保存消息的请求没有可复用的消息对，重新提交仍可能产生识别留痕。
- 独立复审未启动真实 Docker OpenSandbox 或访问业务库。部署前应在隔离环境复核同步、SSE、附件重试和派发链路。

#### 内网待执行 SQL
无。无需 DDL、数据迁移或种子脚本。

---

## 三、SQL 执行顺序与内网缺失 `.py` 资产说明

- **数据库表结构与发版严格执行顺序**：
  本次 `sync/20261218` 内网升级请严格按以下 4 步顺序执行（详见 [sync-20261218-intranet.sql](./sync-20261218-intranet.sql)）：
  1. **【部署前 DDL ①】`content_markdown` 扩容 + `V0014__async_service_job.sql`**：
     - `ALTER TABLE jng_agent_stage_result MODIFY COLUMN content_markdown mediumtext NOT NULL ...`，解决阶段三产物 JSON 水合落库超 `TEXT`（64 KB）上限问题；
     - 执行 `scripts/sql/migrations/V0014__async_service_job.sql`：更新 `jng_agent_session.status` 注释增加 `waiting_async_job`，在 `jng_runtime_lock` 幂等插入 `async_job_dispatch` / `async_job_recovery` 哨兵行，新建 `jng_async_service_job` 表（23 列、4 索引）。
  2. **【部署前 DDL ②】`V0015__patrol_customer_relation_and_path.sql`**：
     - 执行 `scripts/sql/migrations/V0015__patrol_customer_relation_and_path.sql`：为 `bsg_news_patrol_customers` 新增可空列 `relation_desc varchar(255)` 与 `conduction_path varchar(1000)`，支撑排查报告 PDF（10 列）与 Excel（11 列）展示逐户关联关系与传导路径；
     - 存量基线整包升级脚本 `scripts/sql/intranet_schema_upgrade.sql` 与全量建表脚本 `scripts/sql/tidb_schema.sql` 均已完整同步包含 `V0014` 与 `V0015`。
  3. **【应用发版 ③】部署新版平台后端 + 前端 + 独立 MCP（`risk-news-mcp`）**：
     - 完成所有后端多副本升级后再启用声明异步工具的 v2 编排，避免旧副本消费新版本恢复队列；
     - 前端同步发版以支持 `waiting_async_job` 状态轮询与实时进度条；
     - 独立 MCP（`risk-news-mcp`）同步发版以兼容新可选字段 `relationDesc` / `conductionPath`。
  4. **【发版后独立种子 ④】执行 `scripts/sql/intranet_seed_stage4_service_v2.sql`**：
     - 首次安装和旧版 v2 升级均执行新版种子，按第二章（十一）核验 5 个不可变版本和 15 项复制资产；
     - **对原 v1 智能体（`agent-risk-patrol-analyst`）与全部 v1 SKILL 零改动**，不影响现网在途任务，随时可一键切回 v1。
  - 同时，运行代码已将 `findNextEventSequence`/`findNextStageSequence`/`findNextMessageSequence` 改为 `ORDER BY sequence_no DESC LIMIT 1 FOR UPDATE` 当前读，消除 TiDB `REPEATABLE-READ` 并发序号冲突；并在 `StageArtifactResolver` 中增加 8 MB UTF-8 极端体积保护。
- **内网缺失 `.py` 资产（必须上线前核查！）**：
  - 在样本 `run-20261218-d1e5537178d0` 中，模型在阶段二提示找不到 `scripts/validate_output.py`（阶段三存在）。
  - 仓库 `scripts/sql/intranet_seed_agents_v1.sql` 第 85 行实际包含该文件：
    - `id`: `sast-event-valid-py-v1`
    - `skill_version_id`: `sver-event-anayalize-v1`
    - `relative_path`: `scripts/validate_output.py`
    - `size_bytes`: `11756`
    - `checksum`: `e4e96fbfdf9077d639d708d8d83573d5cc6feadcac06203dc50a64136161df02`
  - **上线前动作**：
    1. 先执行 [intranet-sql-checklist.sql](./intranet-sql-checklist.sql) 第一节的只读查询 SQL，核实内网库当前绑定版本是否缺 `scripts/validate_output.py`；
    2. **方式 A（推荐，遵循不可变版本规范）**：若已有历史任务快照引用了当前版本，先核对第 1.7 节版本号与资产。若初始资产不完整，暂停执行 Item 8 种子并协调适配，克隆版本不会补齐初始版本的资产。在前端 SKILL 工作台基于当前 `risk-event-analyze` 版本克隆新版本，上传本目录下的 [risk-event-analyze-validate_output.py](./risk-event-analyze-validate_output.py) 到 `scripts/validate_output.py`，发布并切换智能体绑定；
    3. **方式 B（仅限初始化漏导补录）**：若确认当前仍是初始 `sver-event-anayalize-v1` 且确实漏导该行资产，经 DBA 审批后取消注释并执行 [intranet-sql-checklist.sql](./intranet-sql-checklist.sql) 第二节中的 `INSERT` 语句，再执行复核查询。
  - ⚠️ **重要提醒**：第 2 步默认开启 `platform.sandbox.strict-asset-check: true`。如果内网未补齐阶段二 `scripts/validate_output.py`，发版后发起舆情排查任务会在启动阶段 **Fail-Fast 立即报错阻断**（并写入 `SKILL_ASSET_CHECK_FAILED` 事件），不会再白跑数分钟到阶段二。

---

## 四、新增运行时配置项（均已带默认值，无需强制改 YAML）

```yaml
platform:
  # 前置上下文治理（已默认开启）
  stage-context-enabled: true
  stage-context-data-chars: 6000
  stage-budget-enabled: true
  # 第 2 步沙箱路径和脚本门禁（已默认开启，可作紧急降级开关）
  sandbox:
    strict-asset-check: true
    enforce-official-validation-script: true
  # 排查报告 PDF 默认推送人（可选；仅在经办人工号为空或 default 时兜底，未配置显示 '-'）
  pdf:
    default-pusher: ""
  # 阶段四异步外部服务作业线程池（M1，均有默认值）
  async-job-core-pool-size: 4
  async-job-max-pool-size: 8
  # 阶段四确定性客户排查 Service 配置（M2，绑定 ScreeningProperties，均有默认值）
  screening:
    per-task-concurrency: 3                    # 单任务内部 Lucene / 关联图谱有界并发数
    expand-industry-customers-in-updown: true  # 渠道 B 行业命中客户是否进入渠道 C 上下游拓展
    expand-industry-customers-in-atlas: false  # 渠道 B 行业命中客户是否进入渠道 D 关联图谱扩围（默认关闭，随时可开）
    enable-updown-name-reverse-lookup: true    # 渠道 C 无客户号的关联企业是否按企业名反查客户号
    single-call-timeout-ms: 30000              # 单次远端 Lucene 或关联图谱调用超时保护（毫秒）
    preview-sample-limit: 15                   # 回传给模型的精简摘要代表客户样例条数上限
  # 所有子智能体新任务准入（兼容 Item 14，绑定 WorkflowIntakeGateProperties，均有默认值）
  workflow-intake-gate:
    enabled: true                              # 门禁总开关（含自由模式、工作流、路由与主控派发）
    max-llm-check-chars: 120                   # 超过该字数跳过轻量 LLM 判定
    llm-timeout-ms: 3000                       # 轻量 LLM 判定超时阈值（毫秒），超时按 fail-open 放行
```

---

## 五、上线后核查与一键回滚指引

### 5.1 上线与验证步骤
1. **上线前准备**：执行 [sync-20261218-intranet.sql](./sync-20261218-intranet.sql) 第一节只读核查，补齐阶段二缺失的 `scripts/validate_output.py`（如有缺失），并按序执行第二节全部必执行 DDL（`content_markdown` 扩容 → **V0014** → **V0015**）后核对表结构与行数。
2. **部署新包**：保持内网现有 `application.yml` / `sit` / `lp` 的 `workspace-root` 与 `mount-path` 不变；升级全部平台后端副本、前端静态资源与独立 MCP（`risk-news-mcp`）。
3. **导入独立可回滚 v2 智能体**：执行 `scripts/sql/intranet_seed_stage4_service_v2.sql`，再执行 [intranet-sql-checklist.sql](./intranet-sql-checklist.sql) 第 1.7 节对照 SQL，确认：
   - v1（`agent-risk-patrol-analyst`）与 v2（`agent-risk-patrol-analyst-v2`）并存且 v1 零改动；
   - v2 已启用的 5 条绑定均指向第二章（十一）所列版本，`version_no = 2`，正文校验通过；
   - v2 MCP 绑定仅保留 `risk-common-mcp` 的 `["bd_search"]`。
4. **独立灰度验证 v2**：
   - 在聊天框通过 **`@舆情风险排查（阶段四Service化）`**（或会话 API 指定 `agent_id = agent-risk-patrol-analyst-v2`）发起一笔回归舆情排查任务；
   - 核查页面与数据库（SQL 见 [sync-20261218-intranet.sql](./sync-20261218-intranet.sql) 第五节）：
     - 阶段一交接来源，阶段二按需补核，阶段二、三使用官方脚本校验，无 `SKILL_ASSET_CHECK_FAILED` / `SANDBOX_SCRIPT_GUARD_BLOCKED` / 首阶段 `WORKFLOW_GATE_REJECTED`；
     - 进入阶段四后触发 `ExecuteCustomerScreening`，会话切换为 `waiting_async_job` 且前端实时展示 A/B/C/D 步骤进度条；
     - 异步排查完成后核对会话和对话详情中的跨 Run 思考块与异步进度，确认自动恢复并执行 `SavePatrolReport` → `PublishStageResult`，`jng_async_service_job` 记录 `status = completed` 与 `result_sha256`；
     - 下载归档 PDF 与 Excel，核实 A4 横排 10 列 PDF（两节分析总结 + 换页排查名单含关联关系）与 11 列 Excel（含关联关系与传导路径）数据与 `work/screening_result.json` 100% 一致。
5. **（可选）主智能体默认切流**：验证通过后，如需主智能体（Super-Agent）默认派发 v2，在配置中心 `platform.supervisor.allowed-subagents` 中追加或替换为 `agent-risk-patrol-analyst-v2` 即可。

### 5.2 一键回滚步骤（零代码回滚）
1. **智能体层一键回滚（秒级）**：若 v2 灰度验证发现任何业务口径或外部接口适配异常，**无需回滚代码或删表**——直接切回原 v1 舆情排查智能体（`@risk-patrol-analyst` / `agent-risk-patrol-analyst`）；若已调整过 `platform.supervisor.allowed-subagents`，改回仅保留 `agent-risk-patrol-analyst` 即可立即恢复 v1 链路。
2. **排查渠道微调开关**：可通过配置中心动态调节 `platform.screening.expand-industry-customers-in-updown` / `expand-industry-customers-in-atlas` / `enable-updown-name-reverse-lookup` / `per-task-concurrency` / `single-call-timeout-ms` 控制排查范围与并发，无需发版。
3. **沙箱门禁紧急降级开关**：若某特殊环境临时需要跳过严格资产校验或脚本门禁，可将 `platform.sandbox.strict-asset-check` 或 `platform.sandbox.enforce-official-validation-script` 设为 `false`，无需回滚代码。

---

## 六、本地验证基线

- **Java 17 平台 `mvn -o verify`** 在 `749dba5` 构建成功，共 371 项，369 通过、0 失败、0 错误、2 跳过。跳过的两项为 `OpenSandboxIsolationTest` 中需显式开启 `-DrunOpenSandboxLive=true` 的 Docker 测试。
- **Java 17 独立 MCP `mvn -f risk-news-mcp/pom.xml verify`**：`BUILD SUCCESS`（**2 项测试：2 通过，0 失败，0 错误，0 跳过**）
- **前端 `web/` 回归**：
  - `pnpm test` 共 24 项通过，0 失败，0 跳过（`asyncJobUtils.test.js`、`taskMailSelection.test.js` 和 `waitingAsyncJobComposables.test.js`）。
  - `pnpm build`：`vite build --mode production` 构建成功（0 构建错误）
- **专项测试覆盖**：
  - 共享准入核心专项共 161 项通过，含 `WorkflowIntakeGateServiceTest` 86 项、`ChatControllerIntakeDowngradeTest` 57 项、`SubagentIntakeDispatchTest` 12 项、`ChatServiceContextIsolationTest` 6 项。开发专项增加 `ChatControllerDetailTest` 1 项与 `AsyncServiceJobEngineTest` 19 项，合计 181 项通过。
  - `Stage4V2SeedWorkflowValidationTest`：3/3 通过（v2 YAML 合法性、5 个新版本校验和与资产复制、受控工具仅对 v2 挂载不对 v1/普通聊天挂载、v2 阶段四两节约束与 SKILL 资产零误报）
  - `Stage4ScreeningHarnessE2ETest`：3/3 通过
  - `CustomerScreeningServiceTest`：11/11 通过
  - `SessionTimelineEventsTest`：4/4 通过（含最新事件截取及顺序还原）
  - `SavePatrolReportToolTest`：7/7 通过
  - `ScreeningAdaptersTest`：2/2 通过
  - `AsyncServiceRuntimeTest`：6/6 通过
  - `AsyncServiceJobEngineTest` 19/19 通过，覆盖恢复、排队回滚与历史启动时间校正。
  - `OpenSandboxIsolationTest`（含真实容器 `liveDockerSandboxIsolationPythonAndCleanup` 与 `liveDockerSandboxAcceptsNonAsciiMetadataLabelsAndCleansUp`）：10/10 通过
  - `AgentScopeRuntimeSandboxSpecTest`：5/5 通过
  - `PatrolReportPdfServiceTest`：4/4 通过
  - `PatrolListExcelServiceTest`：3/3 通过
  - `NewsPatrolServiceImplTest`：2/2 通过
  - `PatrolPusherResolverTest`：3/3 通过
  - `NewsPatrolCustomerQueryControllerTest`：1/1 通过
  - `RunArchiveMarkdownTest`：4/4 通过
  - `StageArtifactReuseTest`：21/21 通过
  - `SandboxPathAndScriptGuardTest`：29/29 通过
  - `WorkflowGuardAndGateTest`：19/19 通过
  - `StageContextMiddlewareTest` + `StageBudgetMiddlewareTest`：14/14 通过
  - Item 12 新增 6 个 MDC 专项测试类（`MdcScopeAndUtilsTest` 3/3、`ReactorMdcPropagationTest` 1/1、`ContextPropagatingTaskDecoratorTest` 1/1、`TraceContextFilterTest` 2/2、`SessionExecutionCoordinatorMdcTest` 1/1、`CustomerScreeningMdcPropagationTest` 1/1）：9/9 通过
- **TiDB 7.5.3 隔离临时副本表幂等验证**：
  - 在 `8.0.11-TiDB-v7.5.3` 隔离临时副本表上对 `V0014__async_service_job.sql`、`V0015__patrol_customer_relation_and_path.sql` 与 `scripts/sql/intranet_seed_stage4_service_v2.sql` 均连续执行 2 遍 0 报错且完全幂等，原 v1 智能体与 SKILL 零改动，验证后所有临时表已彻底清理（残留 0）。
- **门禁四件套核验**：`WorkflowGuard.java`、`WorkflowGateMiddleware.java`、`WorkflowState.java`、`WorkflowManifestValidator.java` 在阶段四全里程碑（M1~M4）**0 改动**。
