# 当前项目与内网项目差异及升级指南

本文档以 `/Users/lizj/Desktop/Code/code/` 中的内网基线仓库（后端 `SUBSYS_RISK_AGAS`、前端 `SUBSYS_RISK_AGWB`、数据库导出 `scripts/sql/intranet-risk-agent/`）为基准，逐项梳理当前仓库（分支 `refactor/intranet-supervisor`）的**架构演进、数据库变更、代码差异、本地解耦点**以及**回合内网的升级与验收清单**。

---

> **内网开发与发版速查**：完整的代码调整清单、内置 PDF 字体说明、以及最新整合的 **内网 SQL 交付包（含 2 个内网 Agent 与全部 v1 版本 SKILL）** 请优先查阅 [`docs/INTRANET_DEV_HANDOVER.md`](INTRANET_DEV_HANDOVER.md) 与 `scripts/sql/intranet-release/` 目录。

## 1. 核心演进对比总览

| 维度 | 内网基线项目（`SUBSYS_RISK_AGAS` / `AGWB`） | 当前重构项目（`refactor/intranet-supervisor`） |
| --- | --- | --- |
| 对话入口与路由 | 前置 LLM 硬意图分类器（`IntentRecognition` + `pmg_agent_routing_config`）决定走普通聊天或单个智能体 | **主子智能体（Super-Agent / Claw）统一入口**：主智能体自主决策直答或并发派发多个专职子智能体，彻底替代硬路由（保留配置开关可回退） |
| 并发任务能力 | 单条助手消息最多绑定 1 个 `task_session_id`，无持久化排队机制 | 单条消息可并发派发 1~N 个子任务（`jng_chat_message_task`），内置**单对话 / 单操作员 / 全局三级并发限流**与优先级排队（人工恢复 `priority=10` 优先） |
| 文件与沙箱隔离 | 沙箱挂载共享目录 `/home/app/nas-data`；无主智能体工作区与受控归档索引 | **四级归属目录 + 单任务最小子树挂载**（`/workspace` 仅可见 `tasks/<taskId>`），新增主智能体受控读写目录 `supervisor/` 与归档产物表 `jng_task_artifact` |
| 大工具结果治理 | MCP 返回大 JSON 直接进入 LLM 上下文，易产生长上下文漏行 | 新增 `StructuredToolResultOffloadMiddleware` 自动落盘至 `work/tool_results/`，配合 5 个渐进分页与确定性筛查台账校验工具 |
| 报告产物与预览 | 以文本/阶段结果展示为主 | 新增 `PatrolReportPdfService` 渲染中文 PDF 报告并受控归档；前端右侧工作台支持 PDF/Markdown/文本/图片内联预览与下载 |
| 历史会话管理 | 仅列表展示，新建会话 `read_status` 默认 `1`（未读） | 新增会话**归档/取消归档、重命名、最后查看时间**；校正 `read_status` 默认 `0`（已读），仅后台子任务完成/失败/待审时点亮未读红点并置顶 |
| 本地与外网联调 | 强依赖行内 Nacos、私服 Maven 包、鉴权网关、内网联网/客户搜索接口 | 通过 `[LOCAL-DEV]` 标记与 Maven `local` profile、`application-local.yml`、`ExternalCommonMcpServer` 实现无侵入本地解耦，回内网按清单还原即可 |

---

## 2. 数据库变更差异（内网 30 张表 → 当前 32 张表）

内网基线数据库包含 30 张表（`pmg_` 9 张、`jng_` 17 张、`bsg_` 4 张）。当前项目的全部结构与存量数据变更已整合至**单份可幂等执行的升级脚本**：

- **内网发布 SQL 交付包**：[`scripts/sql/intranet-release/`](../scripts/sql/intranet-release/)（包含 `01_intranet_schema_upgrade.sql`、`02_intranet_full_schema.sql`、`03_intranet_seed_supervisor_agents_v1.sql`）
- **内网一次性增量升级脚本**：[`scripts/sql/intranet_upgrade_supervisor.sql`](../scripts/sql/intranet_upgrade_supervisor.sql)（合并了历史拆分脚本 `V0013__supervisor_architecture.sql` 与 `V0014__conversation_history_archive.sql`，并补全了 `read_status` 列默认值校正）
- **空库全量初始化脚本**：[`scripts/sql/tidb_schema.sql`](../scripts/sql/tidb_schema.sql)（已基于内网 30 张真实表 + 本次 2 张新增表与扩展列重构为完整 32 张表，移除了早年外网演示阶段已废弃的 7 张 `bsg_*` 旧表）

### 2.1 表结构差异明细

| 变更类型 | 表名 | 具体变更内容 |
| --- | --- | --- |
| **修改列 + 新增列 + 索引** | `jng_chat_conversation` | 1. 新增 5 列：`workspace_status` (`varchar(24) NOT NULL DEFAULT 'active'`)、`workspace_updated_at` (`datetime`)、`is_archived` (`tinyint(1) NOT NULL DEFAULT '0'`)、`archived_at` (`datetime`)、`last_viewed_at` (`datetime`)。<br>2. 校正 `read_status` 默认值：由内网原 `DEFAULT '1'` 改为 `DEFAULT '0'`，注释更新为 `阅读状态：0-已读，1-有未读任务结果提醒`。<br>3. 新增 2 个索引：`idx_jng_chat_conv_oper_no (oper_no)`、`idx_jng_chat_conv_oper_arch_upd (oper_no, is_archived, updated_at)`。 |
| **新增列 + 索引** | `jng_agent_session` | 1. 新增 7 列：`conversation_id` (`varchar(36)`)、`chat_message_id` (`varchar(36)`)、`dispatch_request_id` (`varchar(36)`)、`dispatch_seq` (`int(11)`)、`priority` (`int(11) NOT NULL DEFAULT '0'`)、`queued_at` (`datetime`)、`storage_mode` (`varchar(32) NOT NULL DEFAULT 'nas_task_workspace'`)。<br>2. 新增 4 个索引：唯一索引 `uq_jng_session_dispatch (conversation_id, dispatch_request_id, dispatch_seq)`，普通索引 `idx_jng_session_conv_status`、`idx_jng_session_oper_status`、`idx_jng_session_queue`。 |
| **新增表** | `jng_chat_message_task` | 单条助手消息关联 1~N 个并发子任务（主键 `id`，唯一键 `uq_jng_cmt_msg_task (chat_message_id, task_session_id)`）。 |
| **新增表** | `jng_task_artifact` | 受控归档产物元数据表（主键 `id`，记录 `oper_no`、`conversation_id`、`task_session_id`、`artifact_type`、`archive_rel_path`、`sha256`、`size_bytes`、`summary_text`）。 |
| **幂等数据回填** | `jng_agent_session`、`jng_chat_conversation` | 1. 将历史 `jng_chat_message.task_session_id` 关联回填至 `jng_agent_session.{conversation_id, chat_message_id}`。<br>2. 将存量历史会话的 `jng_chat_conversation.read_status` 归零为 `0`，避免上线瞬间全部亮未读提醒。 |

### 2.2 可选配置数据差异（`pmg_skill`）

- 主智能体系统提示词默认从 `pmg_skill` 中读取 `name = 'supervisor-system-prompt'` 的最新已发布版本；若内网暂未在 SKILL 工作台录入该记录，后端会自动回退至代码内置模板 `src/main/resources/prompts/supervisor-system-prompt.md`，**不会阻塞上线**。建议上线后将该模板内容录入 SKILL 工作台以支持页面热修改。

---

## 3. 后端代码差异（对比 `SUBSYS_RISK_AGAS`）

### 3.1 新增核心模块（44 个文件）

| 分类 | 新增包/文件 | 核心功能 |
| --- | --- | --- |
| 主智能体编排与调度 | `SupervisorProperties`、`SupervisorChatService`、`SupervisorContextAssembler`、`SupervisorPromptService`、`SupervisorWorkspaceService`、`SubagentTaskDispatcher`、`SubagentSlotReleasedEvent`、`SupervisorTaskRepository`、`prompts/supervisor-system-prompt.md` | Super-Agent 对话引擎、动态提示词、看板上下文组装、受控工作区文件读写与 PDF 提取、三级并发限流与优先级排队 |
| 主智能体工具集 | `runtime/supervisor/`（10 个类：`DispatchSubagentTool`、`ListConversationTasksTool`、`InspectTaskProgressTool`、`CancelTaskTool`、`WorkspaceListFilesTool`、`WorkspaceReadFileTool`、`WorkspaceWriteFileTool`、`WorkspaceEditFileTool`、`SupervisorWebSearchTool`、`SupervisorExecutionContext`、`SupervisorToolSupport`） | Claw 任务控制与受控工作区文件工具 |
| 大结果卸载与确定性台账 | `runtime/taskworkspace/`（8 个类：`StructuredToolResultOffloadMiddleware`、`TaskWorkspaceDataService`、`TaskListWorkFilesTool`、`TaskReadJsonPageTool`、`TaskFilterJsonTool`、`TaskRecordScreeningDecisionsTool`、`TaskVerifyScreeningLedgerTool`、`TaskWorkspaceToolSupport`） | 推理前大工具结果自动落盘、JSON 分页过滤与客户排查台账全量核验 |
| 持久化实体与 Mapper | `JngChatMessageTaskEntity`、`JngTaskArtifactEntity`、`JngChatMessageTaskMapper`、`JngTaskArtifactMapper` | 支撑新增两张 `jng_` 表的 MyBatis-Plus 读写 |
| 报告 PDF 与批量客户查询 | `PatrolReportPdfService`、`ByteArrayMultipartFile`、`RiskProfileBatchCustNoQueryRequest`、`RiskProfileBatchCustInfoResult` | Markdown + 客户表渲染中文 PDF；按客户号批量查询画像接口 |
| 本地/外网回归专用（回内网按需关闭） | `ExternalRegressionMcpController`、`ExternalWebSearchService`、`application-local.yml`、`bootstrap-local.yml` | 免 Key 公开联网检索与基于本地宽表的按名查号回归入口 |
| 单元测试 | `src/test/java/`（4 个测试类：`TaskWorkspaceOffloadTest`、`RiskProfileAndRelaAtlasDeterminismTest`、`SupervisorPromptServiceTest`、`OpenSandboxIsolationTest`） | 覆盖大结果落盘与台账核验、查询确定性排序、提示词去 frontmatter 与沙箱隔离挂载 |

### 3.2 关键已有模块修改

- **接口层（`ChatController`、`ChatDtos`、`RiskProfileSnapshotController`、`SessionQueryController`、`FileAssetController`）**：
  - `ChatController` 新增 9 个接口：会话归档/取消归档/重命名（3）、子任务看板/取消（2）、归档产物列表/下载（2）、工作区文件列表/预览下载（2）。
  - `RiskProfileSnapshotController` 新增 `POST /whiteList/mcp/riskProfile/batchQueryCustInfoByCustNos`，`searchByIndustry` 返回补充 `industryAgg` 字段。
- **运行时与沙箱（`AgentScopeRuntime`、`SessionExecutionCoordinator`、`SkillPackageMaterializer`、`RunArchiveService`、`OpenSandboxClient`/`Sandbox`/`State`、`SandboxProperties`、`PlatformProperties`、`OpenAIModelFactory`）**：
  - 任务级隔离工作区初始化与按任务复制只读 SKILL 副本；挂载 `StructuredToolResultOffloadMiddleware` 与确定性工作区工具。
  - OpenSandbox 对齐内网 BatchSandbox 声明式 `volumes` 挂载（支持内网 PVC `claim-name`+`sub-path` 与本地 Docker `host-path`，动态占位符替换、自动剔除互斥 `poolRef`）、服务端超时 TTL 及 CPU/内存配额；结束或待审时主动销毁自建容器。
  - `RunArchiveService` 集成 `PatrolReportPdfService` 自动生成 PDF 并登记 `jng_task_artifact`。
  - `BsgNewsCustProfileSnapshotMapper.xml` 与 `RelaAtlasServiceImpl` 补齐确定性排序；`PmgSkillVersionMapper.xml` 新增 `findLatestPublishedMarkdownBySkillName`。
- **数据清理（`DataCleanupServiceImpl`）**：适配新工作区目录与可配置保留天数 `platform.data-cleanup-retention-days`（默认 15 天）。
- **依赖与安全脱敏（`pom.xml`、`application.yml`、`bootstrap.yml`）**：
  - `pom.xml` 新增 `openhtmltopdf-pdfbox:1.0.10`、`commonmark:0.22.0`、`commonmark-ext-gfm-tables:0.22.0` 三个开源依赖。
  - `application.yml` 与 `bootstrap.yml` 中所有明文数据库密码、LLM Key、Sandbox Key、Nacos/ECM/Jasypt 密钥统一改为环境变量占位符注入（符合 `AGENTS.md` 安全红线）。

### 3.3 删除的废弃演示模块（53 个文件）

- 内网 `SUBSYS_RISK_AGAS` 中原本残留了早期外网 demo 的 6 张已废弃表（`bsg_bank_customer`、`bsg_bank_credit_snapshot_batch`、`bsg_bank_credit_facility_snapshot`、`bsg_corporate_relation`、`bsg_business_fund_relation`、`bsg_customer_exposure`）及其对应的 Entity/Mapper/XML 和内置 Stdio MCP 代码（`mcp/platform/`）。当前项目已全部清理，业务数据统一以真实 `bsg_news_*` 4 张表与独立 `risk-news-mcp` 服务为准。

---

## 4. 独立 MCP 服务差异（`risk-news-mcp/`）

| 文件 | 变更说明 |
| --- | --- |
| `PlatformDataClient.java` | 新增 `batchQueryCustInfoByCustNos`；`searchRiskProfileByIndustry` 返回新增 `industryAgg`；新增本地/外网回归调用 `extWebSearch`、`extSearchCustomerByName` |
| `PublicOpinionAnalyzerMcpServer.java` | 新增工具 `batch_query_cust_info_by_cust_nos`（按客户号列表批量查画像，避免逐条点查） |
| `McpHttpConfiguration.java` | 注册 `ExternalCommonMcpServer` 路由端点（外网/本地回归用） |
| `platform/external/ExternalCommonMcpServer.java` | **（新增，仅本地/外网回归用）**提供 `ext_web_search` 与 `ext_lookup_customer_by_name` |
| `application-mcp-local.yml` | **（新增，仅本地用）**本地联调配置 |

---

## 5. 前端代码差异（对比 `SUBSYS_RISK_AGWB`，共修改 14 个文件）

前端无新增或删除文件，全部演进集中在 14 个既有文件：

| 分类 | 文件 | 改动摘要 |
| --- | --- | --- |
| API 与请求层 | `apis/agent/index.js`、`plugin/request/index.js` | 新增 10 个接口方法（看板、取消子任务、归档产物列表/下载、工作区文件列表/Blob 预览/下载、会话归档/取消归档/重命名）；`request` 新增 `fetchBlob` 支持鉴权文件流预览，并适配本地开发直连代理 |
| 历史会话侧边栏 | `components/layout/components/HzLeftMenu/ChatHistorySidebar.vue` | 新增正常/已归档会话切换、重命名弹窗、归档/恢复菜单、后台任务完成未读红点与置顶排序 |
| 对话主界面与多任务卡片 | `views/agentTask/index.vue`、`components/sessions/AgentTaskCard.vue`、`stores/base/agent.js`、`utils/display.js`、`utils/task-results.js` | 支持主智能体单条回复挂载多张并发子任务卡片；展示 `queued` 排队位次、`running`/`waiting_human`/`succeeded`/`failed`/`stopped` 状态及单任务取消；点击卡片联动右侧工作台 |
| 右侧任务工作台与产物预览 | `components/sessions/TaskProgressPanel.vue`、`components/sessions/StageResultsPanel.vue` | 新增多并发任务切换标签页、统一工作区文件树（子任务归档/产出 + 主智能体文档）及内联预览器（PDF/Markdown/文本/图片）与下载 |
| 本地开发解耦（回内网需还原） | `main.js`、`router/index.js`、`stores/base/app.js`、`stores/base/user.js` | 本地模式下跳过行内 SSO/门户路由守卫，注入默认本地开发操作员信息 |

---

## 6. 回合内网还原清单（`[LOCAL-DEV]` 专项检查）

当前项目在本地研发时引入了少量 `[LOCAL-DEV]` 适配，**合回内网环境部署前必须逐项核对以下 6 项**：

1. **Maven 编译配置（`pom.xml`）**：
   - 取消注释带有 `<!-- [LOCAL-DEV] ... -->` 标记的行内私服依赖。
   - 构建时显式关闭 `local` profile（`mvn package -P!local`），或将 `local` profile 的 `<activeByDefault>true</activeByDefault>` 改为 `false`，恢复行内脚手架源码（`client/feign/**`、`AuthJetInterceptor` 等）的全量编译。
2. **后端行内鉴权与启动入口**：
   - 检查 `RiskNewsAgentApplication.java`、`AuthJetInterceptor.java`、`OperBaseInfo.java`、`MsgPushServiceImpl.java` 中的本地兼容分支，确保内网环境严格从行内登录态获取可信 `operNo`/`nodeNo` 并恢复消息推送。
3. **环境配置与敏感凭据（`application.yml` / `bootstrap.yml`）**：
   - 本仓库已消除全部硬编码密钥；在内网 Nacos / 启动环境变量中注入：`DB_USERNAME`、`DB_PASSWORD`、`NACOS_USERNAME`、`NACOS_PASSWORD`、`LLM_API_KEY`、`PLATFORM_SANDBOX_API_KEY`、`ECM_ACCESS_KEY`、`ECM_SECRET_KEY`、`JASYPT_ENCRYPTOR_PASSWORD` 等。
   - **OpenSandbox 生产配置**：采用 BatchSandbox 声明式 `platform.sandbox.volumes` 挂载（如 `claim-name: "pvc-agentrisksandbox-nas"`、`sub-path: "workspaces/{taskSubPath}"`、`mount-path: /workspace`），**务必移除或注释 `extensions.poolRef`**（池化模式与 `volumes` 互斥），并核对内网 `domain`/`image` 与容器对任务子目录的读写权限。
   - **中文字体配置**：项目已内置 `src/main/resources/fonts/ArialUnicode.ttf` 并通过 `ClassPathResource` 优先加载（随 JAR 打包，内网 Linux 容器无需额外安装字体即可正常渲染中文 PDF）；若需替换为其他字体，可通过 `platform.pdf-font-path` 指定 `.ttf` 路径覆盖。
4. **外网回归专用入口屏蔽**：
   - 内网生产环境勿注册/禁用 `ExternalCommonMcpServer`（`ext_web_search`/`ext_lookup_customer_by_name`），子智能体继续绑定内网真实 MCP（`RiskCommonMcpServer` + `PublicOpinionAnalyzerMcpServer`），并在 `pmg_agent_mcp_binding` / `pmg_mcp_server` 的工具白名单中按需放开新增的 `batch_query_cust_info_by_cust_nos`。
   - 核查主智能体 `platform.supervisor.web-search-enabled`：若内网无法访问公网检索源，请将该项设为 `false` 或对接行内 `bd_search`。
5. **前端本地解耦还原（`web/src`）**：
   - 核对 `main.js`、`router/index.js`、`stores/base/app.js`、`stores/base/user.js`、`plugin/request/index.js`，恢复行内单点登录、Token 刷新、菜单权限与网关代理路径。
6. **移除仅本地使用的配置文件**：
   - 不将 `application-local.yml`、`bootstrap-local.yml`、`risk-news-mcp/src/main/resources/application-mcp-local.yml`、`.env.local` 带入内网生产配置。

---

## 7. 内网分步升级与验收步骤

### 7.1 升级执行顺序

1. **数据库备份**：对目标 TiDB 库（`riskagent`）完成全量备份并留存核验记录。
2. **执行增量 SQL**：在目标库执行 [`scripts/sql/intranet_upgrade_supervisor.sql`](../scripts/sql/intranet_upgrade_supervisor.sql)，并执行脚本末尾的核验 SQL，确认：
   - `jng_chat_conversation` 新增 5 列、2 个索引，且 `read_status` 默认值为 `0`、存量数据均已归零；
   - `jng_agent_session` 新增 7 列、4 个索引，历史会话已完成 `conversation_id` 回填；
   - `jng_chat_message_task` 与 `jng_task_artifact` 建表成功。
3. **部署独立 MCP 服务（`risk-news-mcp`）**：发布含 `batch_query_cust_info_by_cust_nos` 的新版 MCP 服务，并在 MCP 管理端刷新工具列表与白名单。
4. **部署平台主服务与前端**：
   - 按第 6 节核对 Nacos 配置（`platform.supervisor.*`、`platform.sandbox.*`、`platform.tool-offload-*`、`platform.pdf-font-path`）后发布后端服务；
   - 发布前端构建产物（`pnpm build`）；
   - （可选）在 SKILL 工作台录入并发布 `supervisor-system-prompt`，便于后续免发版调整主控策略。

### 7.2 核心验收用例

| 场景 | 验收通过标准 |
| --- | --- |
| 普通问答 | 发送寒暄或概念提问，主智能体直接流式回答，不创建 `jng_agent_session` 也不拉起 OpenSandbox |
| 单轮并发派发与排队 | 单轮要求分析多个独立舆情事件，同条助手消息下挂载多张任务卡片；超过 `per-conversation=2` 时第 3 个任务进入 `queued` 并显示排队位次，前序任务结束或待审时自动推进 |
| 沙箱最小子树隔离 | 运行脚本类子任务，确认容器 `/workspace` 仅能访问本任务目录，无法访问兄弟任务、`supervisor/` 或 `archives/` |
| 报告归档与预览 | 舆情排查完成后自动生成中文 PDF 报告并写入 `jng_task_artifact`，右侧工作台可内联预览与下载，主智能体可通过 `workspace_read_file` 读取并撰写汇总文档 |
| 历史会话归档与未读提醒 | 支持重命名、归档/取消归档；切出当前会话后后台子任务完成时对应会话亮未读红点并浮顶，点开详情后红点自动消除 |
| 紧急回切预案 | 若需临时回切历史路由模式，将 `platform.supervisor.enabled` 置为 `false` 即可作用于后续新消息，已创建任务与历史记录不受影响 |
