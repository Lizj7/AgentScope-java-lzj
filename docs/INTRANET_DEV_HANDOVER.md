# 内网开发人员改造变更与上线交付说明

本文档面向内网 `SUBSYS_RISK_AGAS`（后端平台 + `risk-news-mcp`）与 `SUBSYS_RISK_AGWB`（前端）开发及运维人员，基于内网 `origin/sit`（含最新沙箱提交 `92cdd0c`）与当前开发分支的实际代码差异，逐项说明**功能与架构调整内容、逐模块代码变更、内置字体方案、内网 SQL 交付包（DDL + v1 双 Agent 与配套 SKILL）、Nacos 配置改动、回内网还原清单及上线验收步骤**。

---

## 一、核心改造内容总览（相对内网 `sit` 基线）

| 领域 | 原内网 `sit` 基线 | 本次改造后 |
| --- | --- | --- |
| **对话入口与任务调度** | 前置 LLM 意图识别硬路由，单条消息最多绑定 1 个任务，无并发排队 | **主子智能体（Super-Agent / Claw）统一入口**：主智能体自主直答或单轮并发派发 1~N 个子智能体；内置**单对话（2）/ 单操作员（4）/ 全局（8）三级并发限流**与优先级队列（人工恢复 `priority=10` 优先）；保留 `platform.supervisor.enabled=false` 开关可回退 |
| **OpenSandbox 挂载方式** | 刚切到 BatchSandbox 声明式 `volumes`，按 `conversationId` 挂载 `/home/app/nas-data/workspaces/{conversationId}` 与只读 `archives` | **完全对齐 `sit` BatchSandbox `VolumeMount` + `volumes` 声明式模型并增强隔离**：<br>1. 按四级目录隔离挂载当前任务最小子树：`sub-path: "workspaces/{taskSubPath}"` → `mount-path: /workspace`（仅暴露 `tasks/<sessionId>`，不暴露 `archives/` 与兄弟任务）；<br>2. 同时支持本地 Docker `hostPath` 与内网 K8s `claimName`+`subPath`；<br>3. 存在 `volumes` 挂载时**代码层自动剔除互斥 `extensions.poolRef`**，防止服务端 400；<br>4. 自动预建宿主机真实 NAS 目录（绝不误建容器 `/workspace`）；<br>5. 销毁沙箱时挂载目录跳过 `rm -rf` 防误删，`apiKey` 标记 `@JsonIgnore` 严禁落快照；<br>6. 收紧沙箱提示词边界：中间脚本与数据写 `/workspace/work/`，除非 SKILL 或用户明确要求，禁止随意往 `/workspace/output/` 写额外文件 |
| **大工具结果治理** | MCP 返回大 JSON 直接进 LLM 上下文，容易截断漏查 | 新增 `StructuredToolResultOffloadMiddleware` 自动将大 JSON 落盘至 `tasks/<sessionId>/work/tool_results/`，并注入 5 个路径受限分页/过滤/排查台账覆盖率核验工具 |
| **运行产物与中文 PDF** | 以纯文本/阶段结果为主，无正式中文 PDF 报告 | 任务终态同步归档 2 份标准产物：`{短标题}_排查报告.pdf` + `{短标题}_分析过程.md`（结构化 Markdown，兼容历史 `_分析过程.txt`）；登记 `jng_task_artifact` 与 `jng_file_asset` |
| **PDF 中文字体** | 仅扫描宿主机系统字体路径，内网 Linux 容器易缺字体导致中文乱码 | **项目内置 `src/main/resources/fonts/ArialUnicode.ttf`** 随 Fat JAR 打包，`PatrolReportPdfService` 按 `platform.pdf-font-path` → classpath 内置字体 → 系统兜底字体三级顺序加载，内网 Linux 容器开箱即用 |
| **主智能体工作区** | 无主智能体文件读写能力 | 新增 `SupervisorWorkspaceService` 与 4 个主智能体文件工具：只读查阅子任务 PDF（内置 PDFBox 提取文本）/MD/TXT 产物，仅可在 `supervisor/` 目录下撰写或修订汇总文档 |
| **独立 MCP 服务** | 仅支持单户 `query_cust_info_by_cust_no`，行业检索未返回 `industryAgg` | 新增批量宽表查询工具 `batch_query_cust_info_by_cust_nos`（后端对应 `/whiteList/mcp/riskProfile/batchQueryCustInfoByCustNos`）；`search_risk_profile_by_industry` 补齐 `industryAgg` 并增加确定性排序 |
| **前端工作台与会话** | 单任务展示；新建会话默认未读（`read_status=1`）；无会话归档/重命名 | 支持单消息多任务并发卡片与排队位次、右侧多任务切换、大屏 Blob 预览（PDF/MD/TXT/图片）与下载、历史会话归档/重命名/后台完成未读红点浮顶、移动端会话详情接口兼容；拆分为 17 个组合式函数（`web/src/composables/`） |

---

## 二、逐模块代码变更明细

### 2.1 后端主服务（`src/main/java`、`src/main/resources`）

#### A. 新增核心模块
- **主子智能体编排与调度**：
  - `config/platform/SupervisorProperties.java`
  - `service/platform/SupervisorChatService.java`、`SupervisorContextAssembler.java`、`SupervisorPromptService.java`、`SupervisorWorkspaceService.java`、`SubagentTaskDispatcher.java`、`SubagentSlotReleasedEvent.java`
  - `repository/platform/SupervisorTaskRepository.java`
  - `runtime/supervisor/` 下 11 个工具与上下文类：`DispatchSubagentTool`、`ListConversationTasksTool`、`InspectTaskProgressTool`、`CancelTaskTool`、`WorkspaceListFilesTool`、`WorkspaceReadFileTool`、`WorkspaceWriteFileTool`、`WorkspaceEditFileTool`、`SupervisorWebSearchTool`、`SupervisorExecutionContext`、`SupervisorToolSupport`
  - `src/main/resources/prompts/supervisor-system-prompt.md`（数据库缺失时的兜底主控提示词）
- **大工具结果落盘与确定性台账**：
  - `runtime/taskworkspace/` 下 8 个类：`StructuredToolResultOffloadMiddleware`、`TaskWorkspaceDataService`、`TaskListWorkFilesTool`、`TaskReadJsonPageTool`、`TaskFilterJsonTool`、`TaskRecordScreeningDecisionsTool`、`TaskVerifyScreeningLedgerTool`、`TaskWorkspaceToolSupport`
- **终态归档与 PDF 报告（含内置字体）**：
  - `service/platform/RunArchiveService.java`（终态同步输出 `_排查报告.pdf` + `_分析过程.md`）
  - `service/platform/PatrolReportPdfService.java`（CommonMark + OpenHTMLToPDF，支持 classpath 内置字体）
  - `service/platform/TitleGenerateService.java`、`config/platform/NasArchiveExecutorConfiguration.java`
  - `storage/NasTextWriter.java`、`storage/ByteArrayMultipartFile.java`
  - `src/main/resources/fonts/ArialUnicode.ttf`（内置中文字体，约 22MB，已在 `pom.xml` 配置 `maven-resources-plugin` 免过滤保护）
- **持久化实体与 Mapper（对应新增 2 张 `jng_` 表）**：
  - `entity/platform/JngChatMessageTaskEntity.java`、`JngTaskArtifactEntity.java`、`JngFileAssetEntity.java`
  - `mapper/platform/JngChatMessageTaskMapper.java`、`JngTaskArtifactMapper.java`、`JngFileAssetMapper.java`
- **批量客户画像接口与数据清理**：
  - `dto/tripartite/riskprofile/RiskProfileBatchCustNoQueryRequest.java`、`RiskProfileBatchCustInfoResult.java`
  - `controller/platform/FileAssetController.java`、`schedule/xxljob/DataCleanupSchedule.java`、`service/common/impl/DataCleanupServiceImpl.java`
- **仅外网/本地调试用（回内网按第 5 节屏蔽/不启用）**：
  - `controller/mcp/ExternalRegressionMcpController.java`、`service/platform/ExternalWebSearchService.java`、`application-local.yml`、`bootstrap-local.yml`

#### B. 关键已有模块修改
- **OpenSandbox BatchSandbox 挂载适配**：
  - `service/sandbox/opensandbox/VolumeMount.java`、`OpenSandboxClient.java`、`OpenSandboxClientOptions.java`、`OpenSandboxSandbox.java`、`OpenSandboxState.java`、`config/platform/SandboxProperties.java`
  - 统一 `volumes` 多卷声明、动态占位符（`{taskSubPath}`/`{taskRootDir}`/`{operNo}`/`{conversationId}`/`{sessionId}`）、`poolRef` 互斥剔除、`hasMountedWorkspace()` 防 `rm -rf` 保护、`apiKey` 的 `@JsonIgnore` 保护。
- **运行时与工作区**：
  - `runtime/AgentScopeRuntime.java`：接入 `StructuredToolResultOffloadMiddleware`、5 个确定性工作区工具、动态 BatchSandbox 卷解析与提示词 `/workspace/work/` 边界约束；`executeDebug` 对齐 `sit` 使用 `debug-<runId>`。
  - `runtime/SkillPackageMaterializer.java`：按四级目录 `{nas.readWirte}/{operNo}/{conversationId}/tasks/{sessionId}/` 物化 SKILL 与预建子目录，新增 `ensureHostDirectoryForVolume(...)` 精准预建宿主机 NAS 目录。
  - `runtime/SessionExecutionCoordinator.java`：子任务终态同步触发 `runArchiveService.archiveSync(...)`，完成后发布 `SubagentSlotReleasedEvent` 拉起排队任务并更新会话未读状态。
- **接口层与查询确定性**：
  - `controller/platform/ChatController.java` & `dto/platform/ChatDtos.java`：新增归档/取消归档/重命名、子任务看板/取消、归档产物列表/下载、统一工作区文件列表/Blob 预览下载共 9 个接口，兼容移动端详情接口。
  - `controller/mcp/RiskProfileSnapshotController.java`、`service/common/persistent/impl/RiskProfileSnapshotServiceImpl.java`、`RelaAtlasServiceImpl.java`、`BsgNewsCustProfileSnapshotMapper.xml`：新增批量客户号查询接口与确定性 `ORDER BY`。
  - `mapper/platform/PmgSkillVersionMapper.xml`：新增按 SKILL 名称查最新已发布版本 Markdown 的查询。
- **依赖与安全**：
  - `pom.xml`：新增 `openhtmltopdf-pdfbox:1.0.10`、`commonmark:0.22.0`、`commonmark-ext-gfm-tables:0.22.0` 与 `maven-resources-plugin` 字体免过滤配置。
  - `application.yml`、`application-dev.yml`、`application-sit.yml`、`application-lp.yml`、`application-uat.yml`：移除 `poolRef`、切换为 BatchSandbox `volumes` 配置（`pvc-agentrisksandbox-nas` + `sub-path: "workspaces/{taskSubPath}"` + `mount-path: /workspace`）。
- **废弃演示表清理**：已移除早期外网 demo 残留的 6 张废弃表（`bsg_bank_customer` 等）对应的 53 个无用文件。

### 2.2 独立 MCP 服务（`risk-news-mcp/`）
- **生产保留修改**：
  - `PlatformDataClient.java`：新增 `batchQueryCustInfoByCustNos`；`searchRiskProfileByIndustry` 补齐 `industryAgg`。
  - `PublicOpinionAnalyzerMcpServer.java`：新增工具 `batch_query_cust_info_by_cust_nos`（暴露在 `/mcp/public-opinion-analyzer`）。
- **仅外网回归用（回内网可屏蔽或不在 `pmg_mcp_server` 中注册）**：
  - `platform/external/ExternalCommonMcpServer.java`、`McpHttpConfiguration.java` 中的 `extCommonHttp` / `extOpinionAnalyzerHttp`、`application-mcp-local.yml`。

### 2.3 前端项目（`web/src/`，对比 `SUBSYS_RISK_AGWB`）
- **新增 17 个组合式模块（`web/src/composables/`）**：
  - `agentTask/`（8 个）：`useAgentMention.js`、`useConversationChat.js`、`useConversationDictAndTopics.js`、`useConversationPolling.js`、`useConversationTaskBoard.js`、`useImageAttachment.js`、`useMessageDisplay.js`、`useSplitPaneResize.js`
  - `history/`（2 个）：`useChatHistorySidebar.js`、`useHistoryFormatting.js`
  - `sessions/`（7 个）：`sessionTaskUtils.js`、`useAgentTaskCard.js`、`useHumanReviewForm.js`、`useTaskElapsedTimer.js`、`useTaskPushDialog.js`、`useTaskStagesAndCot.js`、`useWorkspaceFilePreview.js`
- **核心界面与接口更新**：
  - `apis/agent/index.js`、`plugin/request/index.js`：新增看板、取消任务、归档/重命名、产物列表与 `fetchBlob` 鉴权文件流预览/下载接口。
  - `views/agentTask/index.vue`、`components/sessions/AgentTaskCard.vue`、`TaskProgressPanel.vue`、`StageResultsPanel.vue`、`ChatHistorySidebar.vue`、`stores/base/agent.js`：多并发子任务卡片、右侧工作区大屏预览弹窗（支持 PDF/MD/TXT/图片）、历史会话归档/重命名与未读提醒。

---

## 三、数据库与 v1 种子 SQL 交付包（`scripts/sql/intranet-release/`）

所有面向内网的 SQL 已重新整合生成至 `scripts/sql/intranet-release/`，共 3 份：

| 序号 | 文件 | 适用场景 | 核心内容 |
| --- | --- | --- | --- |
| 1 | `01_intranet_schema_upgrade.sql` | **内网存量 30 表库升级（推荐）** | 幂等升级 `jng_chat_conversation`（+5 列、2 索引、`read_status` 默认归 0）、`jng_agent_session`（+7 列、4 索引）、新增 `jng_chat_message_task` 与 `jng_task_artifact`，并执行历史关联回填与未读归零 |
| 2 | `02_intranet_full_schema.sql` | **全新空库初始化** | 全量 32 张表建表 DDL（`pmg_` 9 张、`jng_` 19 张、`bsg_` 4 张） |
| 3 | `03_intranet_seed_supervisor_agents_v1.sql` | **内网双 Agent + 7 个 v1 SKILL + 内网 MCP 绑定** | 全部 SKILL 均为 **`version_no = 1`**，全部绑定**内网真实 MCP**，所有 `checksum`/`size_bytes` 已精确重算，15 条附件 `object_key=NULL` 跨环境内联 |

### `03_intranet_seed_supervisor_agents_v1.sql` 资产清单（全部见名知意 ID + 全部 v1）

> **见名知意主键规范**：后端已通过 `IdGenerator` 统一为 Agent（`agent-*`）、SKILL（`skill-*`）、SKILL 版本（`sver-*`）、SKILL 附件（`sast-*`）、SKILL MCP 依赖（`sreq-*`）、绑定关系（`bind-*`）、沙箱会话（`sbox-*`）等生成 `{prefix}-{yyyyMMdd}-{12位hex}` 业务 ID（≤ 36 字符）；本初始化 SQL 同样全部采用见名知意 ID（仅 `pmg_mcp_server` 沿用内网已有的两条真实 MCP UUID 以无缝绑定现有环境）。

1. **内网 MCP（复用内网已有真实 UUID，`ON DUPLICATE KEY UPDATE` 仅补齐工具白名单，不覆盖原环境 URL）**：
   - `risk-common-mcp`（`ed49bdc0-78ac-4daf-be26-e8db83ae15ce`）：`["bd_search", "lookup_customer_by_name"]`
   - `public-opinion-analyzer-mcp`（`1834b45d-b65e-4830-b16f-5737ed7e5d83`）：`["query_rela_data", "search_risk_profile_by_industry", "query_cust_info_by_cust_no", "batch_query_cust_info_by_cust_nos", "query_cust_updown_relations", "news_save_data"]`
2. **2 个内网子智能体（`model_name = deepseek-chat-v4`，`oper_no = 000080`，`role_no = comGroup`）**：
   - `risk-patrol-analyst`（`id = agent-risk-patrol-analyst`）：舆情风险排查专职子智能体（四阶段业务原版 Skill v1）
   - `python-sandbox-runner`（`id = agent-python-sandbox-runner`）：Python 沙箱脚本执行专职子智能体
3. **7 个 v1 SKILL（全部 `version_no = 1`，见名知意 `skill-*` / `sver-*-v1` ID）**：
   - `supervisor-system-prompt`（`skill-supervisor-system-prompt` / `sver-supervisor-prompt-v1`，`orchestrator`，主智能体系统提示词）
   - `python-sandbox-orchestrator`（`skill-python-sandbox-orch` / `sver-python-sandbox-orch-v1`，`orchestrator`，绑定 `python-sandbox-runner`）
   - `risk-patrol-orchestrator`（`skill-risk-patrol-orch` / `sver-risk-patrol-orch-v1`，`orchestrator`，绑定 `risk-patrol-analyst`）
   - `risk-news-truth-verification`（`skill-news-truth-verify` / `sver-news-truth-verify-v1`，`capability`，阶段一：`bd_search` 真实性核验）
   - `risk-event-analyze`（`skill-event-anayalize` / `sver-event-anayalize-v1`，`capability`，阶段二：**完整保留业务原版 `event-anayalize-skill` 正文与全部 5 个原件附件**，不删减业务字数，对接内网 `bd_search` 与脚本校验）
   - `risk-transmission-analysis`（`skill-transmission-analysis` / `sver-transmission-v1`，`capability`，阶段三：**完整保留业务原版 `transmission-analysis-skill` 正文与全部 10 个原件附件**，不删减业务字数，纯传导不调业务 MCP）
   - `risk-final-report-and-save`（`skill-risk-patrol-report-save` / `sver-risk-patrol-save-v1`，`capability`，阶段四：调用内网 `lookup_customer_by_name` + `search_risk_profile_by_industry` + `query_rela_data` + `query_cust_updown_relations` + `batch_query_cust_info_by_cust_nos` + `news_save_data` 完成排查与落库）
   - **阶段摘要约束**：仅对 `PublishStageResult.summary` 约定控制在约 50 字（40~60 字）的带 `**加粗**` Markdown（便于前端阶段卡片直接渲染加粗重点），不删减 SKILL 正文与 `content_markdown`。

---

## 四、内网 Nacos / `application-*.yml` 必改配置

```yaml
platform:
  # 1. 主子智能体配置
  supervisor:
    enabled: true
    temperature: 0.3
    max-iterations: 12
    history-window-messages: 20
    # 内网若无法访问外网公开搜索，请置为 false
    web-search-enabled: false
    system-prompt-skill-name: supervisor-system-prompt
    # 显式限定白名单，避免误派发历史旧版测试智能体
    allowed-subagents:
      - risk-patrol-analyst
      - python-sandbox-runner
    concurrency:
      per-conversation: 2
      per-operator: 4
      global-max: 8
      poll-interval-ms: 5000

  # 2. OpenSandbox BatchSandbox 挂载配置（务必移除/注释 extensions.poolRef）
  sandbox:
    enabled: true
    domain: "http://aigw.agent.hzbsit:8099/sbse/server"   # 按实际环境替换
    protocol: http
    image: "harbor.kubewave.hzbtest/hzbank-kaiyang-agent-docker/opsb-riskpool-pool:2026.11.12"
    api-key: "${PLATFORM_SANDBOX_API_KEY:}"               # 通过环境变量/Nacos 加密注入
    workspace-root: /workspace
    timeout-seconds: 1800
    use-server-proxy: true
    # 注意：poolRef 与 volumes 互斥，严禁同时配置
    volumes:
      - name: task-workspace
        claim-name: "pvc-agentrisksandbox-nas"
        sub-path: "workspaces/{taskSubPath}"
        mount-path: /workspace
        read-only: false

  # 3. PDF 中文字体（可选：留空默认使用 JAR 内置 fonts/ArialUnicode.ttf；如需替换可指定宿主机 .ttf 路径）
  pdf-font-path: ""
```

---

## 五、回内网 `[LOCAL-DEV]` 还原检查清单

合码进入内网分支或打包前，请逐项核对：
1. **`pom.xml`**：取消注释带 `[LOCAL-DEV]` 标记的行内私服依赖，打包使用 `mvn package -P!local`（或将 `local` profile 的 `<activeByDefault>` 改为 `false`），恢复行内 Feign/Forest/Auth 源码编译。
2. **行内鉴权与推送**：核查 `RiskNewsAgentApplication.java`、`AuthJetInterceptor.java`、`OperBaseInfo.java`、`MsgPushServiceImpl.java` 中的本地兼容分支，确保内网严格从行内登录态获取 `operNo`/`nodeNo`。
3. **移除本地配置文件**：不将 `application-local.yml`、`bootstrap-local.yml`、`risk-news-mcp/src/main/resources/application-mcp-local.yml`、`.env.local` 带入内网发布包。
4. **屏蔽外网回归入口**：内网不注册 `ExternalCommonMcpServer`（`/mcp/ext-*`），确保只使用 `risk-common-mcp` 与 `public-opinion-analyzer-mcp`。
5. **前端行内 SSO 还原**：核对 `web/src/main.js`、`router/index.js`、`stores/base/app.js`、`stores/base/user.js`、`plugin/request/index.js`，恢复行内门户单点登录与网关代理。

---

## 六、发布顺序与上线验收清单

### 发布顺序
1. **备份目标 TiDB 库**（`riskagent`）。
2. 执行 `scripts/sql/intranet-release/01_intranet_schema_upgrade.sql`（空库改执行 `02_intranet_full_schema.sql`），并跑脚本末尾核验 SQL。
3. 执行 `scripts/sql/intranet-release/03_intranet_seed_supervisor_agents_v1.sql`，确认 2 个 Agent、7 个 v1 SKILL、15 条附件及 MCP 白名单无误。
4. 部署新版 `risk-news-mcp`（包含 `batch_query_cust_info_by_cust_nos`），确认工具列表刷新成功。
5. 按第 4 节更新 Nacos 配置后部署新版后端与前端。

### 核心验收点
- [ ] **普通问答**：发送日常问答，主智能体直接流式回答，不创建子任务也不拉起沙箱。
- [ ] **舆情排查全链路与 2 份标准产物**：发送舆情事件，主智能体派发 `risk-patrol-analyst`，4 阶段正常推进并调用 `batch_query_cust_info_by_cust_nos` 与 `news_save_data`；任务完成后右侧工作区仅呈现 **`_排查报告.pdf`** 与 **`_分析过程.md`** 2 份标准产物（不混入多余 `.csv`/`.md`）。
- [ ] **PDF 中文渲染**：点击预览/下载 `_排查报告.pdf`，确认中文标题、摘要、客户表格与页码均正常显示无乱码（验证内置 `ArialUnicode.ttf` 生效）。
- [ ] **BatchSandbox 挂载隔离**：派发 `python-sandbox-runner` 执行 Python 脚本，确认容器内 `/workspace` 仅能看到当前任务目录，产物成功写入 `/workspace/output/` 并可在前端预览下载，容器关闭后宿主机产物不被误删。
- [ ] **多任务并发与会话管理**：单轮派发 3 个独立任务验证排队与自动推进；验证会话重命名、归档/取消归档及后台任务完成未读红点提醒。
