# 1218 内网大版本后续整改与上线说明

- **基线版本**：`5538780`（分支 `sync/20261218`，2026-12-18 内网同步大版本）
- **数据库 DDL 变更**：**有（2 项必执行 DDL）** — ① 将 `jng_agent_stage_result.content_markdown` 从 `TEXT`（64 KB）扩容至 `MEDIUMTEXT`（16 MB）；② V0015（`scripts/sql/migrations/V0015__patrol_customer_relation_and_path.sql`）为 `bsg_news_patrol_customers` 新增可空列 `relation_desc varchar(255)` 与 `conduction_path varchar(1000)`（均须在部署新版后端前执行，详见 [sync-20261218-intranet.sql](./sync-20261218-intranet.sql)）
- **前端代码变更**：**无**（复用前端已有的 `ERROR` / `DENIED` 工具状态展示）
- **已发布 SKILL 正文变更**：**无**（全部通过运行时展示渲染与资产校验兼容，保留不可变快照）
- **配套 SQL 与独立资产文件**：
  - [sync-20261218-intranet.sql](./sync-20261218-intranet.sql)：与分支 `sync/20261218` 对应的内网执行 SQL 总清单（含只读核查、必执行 DDL、缺失资产指引与上线后回归核验）
  - [intranet-sql-checklist.sql](./intranet-sql-checklist.sql)：内网只读核查 SQL 及阶段二缺失 `scripts/validate_output.py`（`sast-event-valid-py-v1`）补齐 SQL
  - [risk-event-analyze-validate_output.py](./risk-event-analyze-validate_output.py)：从 `scripts/sql/intranet_seed_agents_v1.sql` 原样还原并通过字节数（`11756`）与 SHA-256 校验的独立脚本文件，供内网工作台发新版时直接上传

---

## 一、整改总览与进度

针对内网舆情排查慢任务样本（`run-20261218-d1e5537178d0`，耗时 13 分 29 秒、43 次模型调用、阶段二单独耗时 398 秒占比 49%），按如下顺序分步整改：

| 阶段 | 整改项 | 状态 | 解决的核心问题 |
|---|---|---|---|
| 前置治理 | 跨阶段上下文管理 + 阶段内确定性压缩 | ✅ 已完成（未提交） | 四阶段共享全部历史导致上下文膨胀、Qwen 长上下文指令遵循下降；新增 Token 与压缩事件 |
| 第 1 步 | 门禁机制整改 | ✅ 已完成（未提交） | 首阶段漏调 `UpdateStage` 错位补搜、门禁拒绝返回 `SUCCESS`、拒绝后偷跑下一阶段业务、终态未校验 `exit_requires` |
| 第 2 步 | 沙箱路径和脚本整改（方案 A） | ✅ 已完成（未提交） | `/workspace` 与 `/home/app/nas-data/workspace` 冲突导致阶段二反复试探重写 JSON、缺失校验脚本未启动前发现、模型自写临时校验脚本替代官方脚本 |
| 第 3 步 | 阶段产物复用 | ✅ 已完成（未提交） | 阶段二、三落盘 JSON 后发布时重复生成导致耗时与数据漂移；支持 `artifact_file_ref` 零重复复用、兼容降级与唯一已校验文件自动兜底 |
| 联调修复 | SDK 回执解包、并发序号、正文扩容与重试恢复 | ✅ 已完成（未提交） | 修复 JSON 包装的 `Exit code: 0`/`Error:` 误判、TiDB `REPEATABLE-READ` 并发事件序号冲突、`content_markdown` 64 KB 截断、重试检查点残留 pending tool call 及 `conversationId` 丢失 |
| 第 4 步 | 阶段四 Service 化 | ⏳ 待规划 | 固定客户查询、传导匹配、去重与名单生成逻辑，保障结果一致性 |
| 报表导出 | 排查名单 Excel 样式与表头调整 | ✅ 已完成 | 统一各列左对齐，在用信余额表头标明单位 |
| 报表导出 | 排查报告 PDF 新模板重构与关联关系/传导路径扩展 | ✅ 已完成 | A4 横排、双字重思源宋体真粗体、页眉居中藏青「风险部预警监测中心」、经办人反查推送人、去二章且排查名单换页、PDF 10 列 & Excel 11 列（含关联关系/传导路径） |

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
   - 排查报告 PDF 名单表扩展为 **10 列**（新增「关联关系」列，取自 `relation_desc`）；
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
- **必执行迁移**：`scripts/sql/migrations/V0015__patrol_customer_relation_and_path.sql`（已同步汇总至 [sync-20261218-intranet.sql](./sync-20261218-intranet.sql) 第 2.2 节与 `scripts/sql/intranet_schema_upgrade.sql`）：
  - 为 `bsg_news_patrol_customers` 新增可空列 `relation_desc varchar(255) DEFAULT NULL` 与 `conduction_path varchar(1000) DEFAULT NULL`；
  - **执行时机与部署顺序**：须在**部署新版平台后端之前**手工执行，核对建表语句、行数、索引与外键无误后再部署新版平台后端，最后部署声明新可选字段的独立 MCP（`risk-news-mcp`）。

---

## 三、SQL 与内网缺失 `.py` 资产说明

- **数据库表结构（必执行 DDL）**：
  - 本次 `sync/20261218` 升级须在部署新包前按序执行 [sync-20261218-intranet.sql](./sync-20261218-intranet.sql) 中的两项 DDL：
    1. `ALTER TABLE jng_agent_stage_result MODIFY COLUMN content_markdown mediumtext NOT NULL ...`，解决阶段三产物 JSON 水合落库超 `TEXT`（64 KB）上限问题；
    2. `scripts/sql/migrations/V0015__patrol_customer_relation_and_path.sql`（`ALTER TABLE bsg_news_patrol_customers ADD COLUMN IF NOT EXISTS relation_desc varchar(255) ... / conduction_path varchar(1000) ...`），为排查报告 PDF（10 列）与 Excel（11 列）提供关联关系和传导路径字段；
    同步已更新 `scripts/sql/tidb_schema.sql` 与 `scripts/sql/intranet_schema_upgrade.sql`。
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
    2. **方式 A（推荐，遵循不可变版本规范）**：若已有历史任务快照引用了当前版本，在前端 SKILL 工作台基于当前 `risk-event-analyze` 版本克隆新版本，上传本目录下的 [risk-event-analyze-validate_output.py](./risk-event-analyze-validate_output.py) 到 `scripts/validate_output.py`，发布并切换智能体绑定；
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
```

---

## 五、上线后核查顺序

1. **上线前**：执行 [intranet-sql-checklist.sql](./intranet-sql-checklist.sql) 只读核查并补齐阶段二缺失的 `scripts/validate_output.py`（如有缺失）。
2. **部署新包**：保持内网现有 `application.yml` / `sit` / `lp` 的 `workspace-root` 与 `mount-path` 不变；重启后端服务。
3. **跑一笔回归舆情排查任务**，核查事件表（SQL 见 [intranet-sql-checklist.sql](./intranet-sql-checklist.sql) 第 1.4 节）：
   - 确认不再出现 `SKILL_ASSET_CHECK_FAILED`、`SANDBOX_SCRIPT_GUARD_BLOCKED`；
   - 确认阶段一不再因漏调 `UpdateStage` 出现反复 `WORKFLOW_GATE_REJECTED` 和补搜；
   - 确认阶段二一次写入正确路径并通过官方 `validate_output.py`（不再出现两次 `write_file` 和多轮 `execute` 探查路径）；
   - 对比 `MODEL_CALL_END` / `CONTEXT_COMPACTED` 事件，确认内网网关是否返回流式 token usage 及耗时改善幅度。
4. **紧急回退开关**：若内网某特殊环境临时需要跳过严格资产校验或脚本门禁，可通过配置中心/环境变量将 `platform.sandbox.strict-asset-check` 或 `platform.sandbox.enforce-official-validation-script` 设为 `false`，无需回滚代码。

---

## 六、本地验证基线

- **Java 17 平台 `mvn verify`**：`BUILD SUCCESS`（162 项测试：161 通过，0 失败，0 错误，1 跳过需显式开启的真实 Docker 沙箱测试）
- **Java 17 独立 MCP `mvn -f risk-news-mcp/pom.xml verify`**：`BUILD SUCCESS`（2 项测试：2 通过，0 失败，0 错误，0 跳过）
- **专项测试覆盖**：
  - `PatrolReportPdfServiceTest`：4/4 通过
  - `PatrolListExcelServiceTest`：3/3 通过
  - `NewsPatrolServiceImplTest`：2/2 通过
  - `PatrolPusherResolverTest`：3/3 通过
  - `NewsPatrolCustomerQueryControllerTest`：1/1 通过
  - `RunArchiveMarkdownTest`：4/4 通过
  - `AsyncServiceRuntimeTest`：6/6 通过
  - `AsyncServiceJobEngineTest`：14/14 通过
  - `StageArtifactReuseTest`：21/21 通过
  - `SandboxPathAndScriptGuardTest`：29/29 通过
  - `WorkflowGuardAndGateTest`：19/19 通过
  - `StageContextMiddlewareTest` + `StageBudgetMiddlewareTest`：14/14 通过
- **真实内网种子校验**：用 `scripts/sql/intranet_seed_agents_v1.sql` 中全部 7 个 SKILL、15 条资产校验零误报；移除阶段二 `scripts/validate_output.py` 或宿主机文件后均精准报出唯一缺失项。
