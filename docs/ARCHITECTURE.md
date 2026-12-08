# 风险智能体平台（AgentScope Java）系统架构说明

本文档基于当前分支（`refactor/intranet-supervisor`）的实际代码实现整理，系统阐述平台在**主子智能体（Super-Agent / Claw 模式）**、**任务级 NAS 隔离工作区与 OpenSandbox**、**结构化大结果落盘与确定性核查台账**、**独立 HTTP MCP 服务**及**32 张 TiDB 数据模型**下的完整架构。

---

## 1. 技术栈与工程结构

| 层级 | 技术选型 | 目录 |
| --- | --- | --- |
| 平台主服务 | Java 17、Spring Boot 3.5.6、AgentScope Java 2.0.3（含 Harness Runtime）、MyBatis-Plus（XML Mapper）、OpenHTMLToPDF + CommonMark、PDFBox | `src/main/java`、`src/main/resources` |
| 独立 MCP 服务 | Java 17、Spring Boot 3.5.6、MCP HTTP/Stdio Server（无数据库直连，统一经平台内部数据 API 访问） | `risk-news-mcp/` |
| 前端应用 | Vue 3、JavaScript、Vite、Pinia、Element Plus | `web/src/` |
| 持久化数据库 | TiDB（独立库 `riskagent` / `agentscope_platform`，32 张表，遵循 `pmg_` / `jng_` / `bsg_` 前缀） | `scripts/sql/tidb_schema.sql` |
| 隔离执行沙箱 | OpenSandbox BatchSandbox（声明式 `volumes` 挂载：内网 K8s `claim-name`+`sub-path` / 本地 Docker `host-path`） | `service/sandbox/opensandbox/` |
| 共享存储 | NAS 双根挂载（`nas.read` 归档只读根、`nas.readWirte` 工作区可写根） | `workspaces/`、`archives/` |

---

## 2. 总体系统架构

```mermaid
flowchart TB
    User["用户浏览器 (Vue 3 前端)"]
    subgraph Platform["平台主服务 (AgentScope Java)"]
        ChatAPI["ChatController / SessionController / FileAssetController"]
        SupChat["SupervisorChatService\n(主智能体 HarnessAgent ReAct)"]
        SupPrompt["SupervisorPromptService\n(pmg_skill 动态提示词 + 本地兜底)"]
        SupCtx["SupervisorContextAssembler\n(历史摘要 + 实时任务看板 + 产物清单)"]
        SupFS["SupervisorWorkspaceService\n(宿主机受控文件读写 & PDF 文本提取)"]
        Dispatcher["SubagentTaskDispatcher\n(三级并发限流 + 优先级队列)"]
        Coord["SessionExecutionCoordinator\n(子任务线程池 + 停止/恢复租约)"]
        Runtime["AgentScopeRuntime\n(子智能体 HarnessAgent + 工作流状态机)"]
        Offload["StructuredToolResultOffloadMiddleware\n(大结果自动落盘 + 分页/台账校验工具)"]
        Archive["RunArchiveService + PatrolReportPdfService\n(PDF 渲染 + 受控归档登记)"]
        InternalAPI["/whiteList/mcp/** 平台内部数据 API"]
    end

    subgraph MCP["独立 HTTP MCP 服务 (risk-news-mcp)"]
        McpOpinion["PublicOpinionAnalyzerMcpServer"]
        McpCommon["RiskCommonMcpServer"]
        McpExt["ExternalCommonMcpServer\n(本地/外网回归专用)"]
    end

    subgraph Infra["基础设施"]
        TiDB[("TiDB 32 张表\npmg_ / jng_ / bsg_")]
        NAS[("NAS 共享存储\narchives/ + workspaces/")]
        Sandbox["OpenSandbox 容器\n单任务最小子树 /workspace"]
        LLM["大模型网关 (OpenAI 兼容)"]
    end

    User -->|HTTP / SSE| ChatAPI
    ChatAPI --> SupChat
    SupChat --> SupPrompt
    SupChat --> SupCtx
    SupChat --> SupFS
    SupChat -->|dispatch_subagent| Dispatcher
    Dispatcher -->|queued -> running| Coord
    Coord --> Runtime
    Runtime --> Offload
    Runtime -->|按智能体白名单加载| MCP
    Runtime -->|脚本/代码执行| Sandbox
    Runtime --> Archive
    MCP -->|HTTP 调用| InternalAPI
    SupChat --> LLM
    Runtime --> LLM
    Platform --> TiDB
    SupFS --> NAS
    Archive --> NAS
    Sandbox -.->|仅挂载 tasks/<taskId>| NAS
```

---

## 3. 主子智能体架构（Super-Agent / Claw 模式）

平台采用**单入口主智能体 + 异步专职子智能体**的双层协作范式（由 `platform.supervisor.enabled=true` 控制，关闭时仍可兼容回退至历史硬意图路由）。

### 3.1 主智能体（`SupervisorChatService`）

主智能体是用户唯一面对的交互助手，运行于宿主机 `HarnessAgent` ReAct 循环，无需拉起容器即可零冷启动流式响应：

- **直接问答 / 轻量检索**：日常咨询、概念解释、时间查询、联网快查直接流式作答。
- **专职子任务自主派发**：识别到舆情风险排查、沙箱 Python 脚本执行等长流程需求时，自主调用 `dispatch_subagent`（支持单轮并发派发多笔独立任务）。
- **Claw 任务监测与控制**：每轮推理通过 `SupervisorContextAssembler` 自动注入当前对话的实时任务看板（`queued` / `running` / `waiting_human` / `succeeded` / `failed` / `stopped`）与归档产物摘要，并支持按需调用查询/取消工具。
- **跨任务产物读取与汇总撰写**：通过受控文件工具只读查阅子任务 PDF/TXT/JSON 产出（内置 Apache PDFBox 自动提取 PDF 文本），并在对话专属 `supervisor/` 目录下撰写或修订综合对比文档。
- **动态系统提示词（`SupervisorPromptService`）**：每轮优先从数据库 `pmg_skill` / `pmg_skill_version` 读取 `supervisor-system-prompt`（可由 `platform.supervisor.system-prompt-skill-name` 配置）的最新已发布版本，支持在 SKILL 工作台热更新；数据库无配置时安全回退至 `classpath:prompts/supervisor-system-prompt.md`。

#### 主智能体内置工具集（`runtime/supervisor/`）

| 工具类 | 工具名 | 职责与权限边界 |
| --- | --- | --- |
| `DispatchSubagentTool` | `dispatch_subagent` | 按白名单与 SKILL/MCP 依赖校验后派发子任务，支持 `reference_artifact_ids` 受控传递前置报告 |
| `ListConversationTasksTool` | `list_conversation_tasks` | 列出当前对话下全部子任务状态、当前阶段及排队位次 |
| `InspectTaskProgressTool` | `inspect_task_progress` | 查看指定子任务的阶段结果摘要、最近事件与错误信息 |
| `CancelTaskTool` | `cancel_task` | 取消排队中（`queued`）或停止运行中/待审（`running`/`waiting_human`）的指定子任务 |
| `WorkspaceListFilesTool` | `workspace_list_files` | 列出 `supervisor/` 可写文件、受控归档产物与子任务 `output/` 只读文件 |
| `WorkspaceReadFileTool` | `workspace_read_file` | 按路径或 `artifact:<id>` 分页读取文本或 PDF 提取文本（强制归属权与防穿越校验） |
| `WorkspaceWriteFileTool` | `workspace_write_file` | 仅限在 `supervisor/` 下新建或覆盖文档（单文件上限 5MB），并自动镜像登记至产物表供下载 |
| `WorkspaceEditFileTool` | `workspace_edit_file` | 仅限在 `supervisor/` 下按精确片段替换编辑文档 |
| `SupervisorWebSearchTool` | `supervisor_web_search` | 轻量级联网信息检索（由 `platform.supervisor.web-search-enabled` 控制） |
| `GetCurrentTimeTool` | `get_current_time` | 获取当前系统时间 |

### 3.2 三级并发限流与优先级排队（`SubagentTaskDispatcher`）

所有通过主智能体派发的子任务先在事务中落库为 `queued` 状态并写入 `jng_chat_message_task`（支持单条助手消息挂载 1~N 个并发子任务，同时向后兼容历史 `jng_chat_message.task_session_id`），随后进入三级配额调度：

```mermaid
sequenceDiagram
    participant Sup as SupervisorChatService
    participant Disp as SubagentTaskDispatcher
    participant DB as TiDB (jng_agent_session)
    participant Coord as SessionExecutionCoordinator
    participant Sub as AgentScopeRuntime

    Sup->>Disp: dispatchSubagent(conversationId, requestId, seq, ...)
    Disp->>DB: 1. 幂等查重 (conversation_id, dispatch_request_id, dispatch_seq)
    Disp->>DB: 2. 校验 Agent/SKILL/Workflow，落库 status=queued + 绑定 jng_chat_message_task
    Disp->>Disp: 3. 拷贝 referenceArtifactIds 至新任务 input/
    Disp->>DB: 4. 校验三级配额 (perConversation=2 / perOperator=4 / globalMax=8)
    alt 配额充足
        Disp->>DB: 原子更新 queued -> running
        Disp->>Coord: 提交后台执行线程
        Coord->>Sub: 启动子智能体工作流
    else 达到上限
        Disp-->>Sup: 保持 queued 并返回精确排队位次 queuePosition
    end
    Sub-->>Disp: 任务终态或 waiting_human 触发 SubagentSlotReleasedEvent
    Disp->>DB: 按 priority DESC, queued_at ASC 拉起下一条排队任务 (人工恢复 priority=10 优先)
```

关键特性：
- **单轮多任务幂等**：通过唯一键 `uq_jng_session_dispatch (conversation_id, dispatch_request_id, dispatch_seq)` 防止重复派发。
- **三级并发配额**（`platform.supervisor.concurrency.*`）：默认单对话 `per-conversation=2`、单操作员 `per-operator=4`、全局 `global-max=8`。
- **人工审核恢复高优插队**：普通任务 `priority=0`，人工审核提交恢复 `priority=10`，等待人工确认（`waiting_human`）期间立即释放计算槽位，恢复时优先调度。
- **事件驱动 + 定时兜底**：监听 `SubagentSlotReleasedEvent` 实时拉起下一任务，同时每 `5000ms`（`poll-interval-ms`）定时扫描兜底。
- **后台完成提醒**：子任务进入 `succeeded` / `failed` / `waiting_human` 时，自动点亮所属会话 `jng_chat_conversation.read_status=1` 并刷新 `updated_at` 置顶；用户打开会话查看详情时自动清零已读并更新 `last_viewed_at`。

---

## 4. 任务级 NAS 隔离工作区与 OpenSandbox

### 4.1 四级归属目录规范

所有文件存储严格绑定 `operNo` → `conversationId` → `taskId`（即 `jng_agent_session.id`）→ `artifactId`，目录相邻不构成读取权限，平台所有读写接口均执行操作员归属权与规范化路径防穿越校验：

```text
<nas.read> (只读归档根，例如 /home/app/nas-data/archives)
├── skills/<package-checksum>/                                 # 已发布、不可变的 SKILL 包缓存
└── artifacts/<operNo>/<conversationId>/<taskId>/<artifactId>/ # 正式受控归档产物（PDF / 报告 / 主智能体文档）

<nas.readWirte> (工作区可写根，例如 /home/app/nas-data/workspaces)
└── <operNo>/<conversationId>/
    ├── supervisor/                                            # 主智能体专属可写目录
    └── tasks/<taskId>/                                        # 单个子任务最小隔离子树（容器唯一挂载点）
        ├── skills/<skillName>/                                # 平台按固定版本准备的只读副本
        ├── input/                                             # 任务说明与受控拷贝的前置引用产物
        ├── work/                                              # 脚本工作目录与 tool_results/ 落盘文件
        └── output/                                            # 子任务待归档产出文件
```

### 4.2 OpenSandbox 隔离执行（`service/sandbox/opensandbox/`）

- **声明式多卷挂载（`platform.sandbox.volumes`，对齐内网 BatchSandbox 规范）**：
  - 内网 K8s BatchSandbox 模式：通过 `claim-name`（如 `pvc-agentrisksandbox-nas`）+ `sub-path: "workspaces/{taskSubPath}"` 将共享 NAS PVC 的当前任务子树挂载到容器 `/workspace`，容器仅可见当前任务目录，无法访问 NAS 根、`archives/`、`supervisor/` 或兄弟任务目录。
  - 本地 Docker 开发模式：复用同一 `volumes` 列表结构，配置 `host-path: "{taskRootDir}"` 将宿主机任务目录绑定挂载至容器 `/workspace`。
  - 动态占位符与互斥保护：支持 `{taskSubPath}`、`{taskRootDir}`、`{operNo}`、`{conversationId}`、`{sessionId}` 动态替换并自动预建非只读卷宿主机目录；存在有效 `volumes` 挂载时自动剔除互斥的 `extensions.poolRef` 参数（防止 BatchSandbox 服务端拒绝创建）。
- **生命周期与防泄漏**：
  - 沙箱创建时配置服务端兜底 TTL（`platform.sandbox.timeout-seconds`，默认 `1800` 秒）与可选 CPU/内存配额。
  - 由本适配层创建的容器在任务结束或进入 `waiting_human` 时主动 `kill()` 销毁并释放算力；若任务需从检查点恢复，由平台重建沙箱并复用同一 `tasks/<taskId>` 工作区与固定 SKILL 版本。
- **存量兼容**：通过 `jng_agent_session.storage_mode` 区分新任务（`nas_task_workspace`）与在途历史任务（`legacy_run_dir`）。

---

## 5. 子智能体运行时：大结果自动落盘与确定性核查台账

在长流程舆情客户排查场景中，行业检索或上下游查询单次可能返回数百条记录，直接注入 LLM 上下文容易触发“中间迷失（Lost in the Middle）”导致漏查或截断。当前运行时在 `runtime/taskworkspace/` 中引入了基于 AgentScope 原生 `HarnessRuntimeMiddleware` 的工程化治理机制：

1. **自动落盘卸载（`StructuredToolResultOffloadMiddleware`）**：
   - 在每次推理（`onReasoning`）前扫描消息历史中的工具结果；当原始字符数超过 `platform.tool-offload-max-chars`（默认 `6000`）或 JSON 数组条数超过 `platform.tool-offload-max-array-items`（默认 `15`）时，自动将格式化完整 JSON 写入 `tasks/<taskId>/work/tool_results/`。
   - 模型上下文中仅保留包含 `file_ref`、数组总条数、字段 Schema 与前 `N` 条样例（默认 `5` 条）的精简摘要。
2. **渐进式分页与确定性台账工具**：
   - `task_list_work_files`（`TaskListWorkFilesTool`）：列举 `work/` 下的落盘文件与台账。
   - `task_read_json_page`（`TaskReadJsonPageTool`）：对落盘 JSON 数组按页切片稳定读取。
   - `task_filter_json`（`TaskFilterJsonTool`）：按字段关键词或条件在宿主机确定性过滤大 JSON。
   - `task_record_screening_decisions`（`TaskRecordScreeningDecisionsTool`）：逐批登记每个候选客户的排查判定（纳入/排除及理由）到持久化台账。
   - `task_verify_screening_ledger`（`TaskVerifyScreeningLedgerTool`）：在最终入库和报告生成前做全量覆盖率核验，确保无一遗漏。
3. **确定性查询增强**：
   - `BsgNewsCustProfileSnapshotMapper` 与 `RelaAtlasServiceImpl` 等查询统一增加确定性排序（`ORDER BY cust_no` 等），`RiskProfileSnapshotController` 新增批量查询接口 `batchQueryCustInfoByCustNos`，避免逐条点查与顺序抖动。
   - `OpenAIModelFactory` 支持透传可选 `platform.llm-seed` 参数，提升兼容网关下的推理可复现性。

---

## 6. 报告渲染、受控归档与 SKILL/MCP 架构

### 6.1 PDF 报告渲染与受控归档

- **`PatrolReportPdfService`**：基于 CommonMark（GFM 表格扩展）+ OpenHTMLToPDF，将“千字 Markdown 分析报告 + 排查客户明细表”渲染为带页码和中文字体的正式 PDF（支持 `platform.pdf-font-path` 指定字体并自动探测 macOS/Linux 常见 CJK 字体）。
- **`RunArchiveService`**：将子任务 `output/` 及生成的 PDF 报告安全归档至 `<nas.read>/artifacts/<operNo>/<conversationId>/<taskId>/<artifactId>/`，计算 SHA-256 与摘要并登记到 `jng_task_artifact`，同时镜像写入 `jng_file_asset` 保证历史下载兼容。

### 6.2 SKILL 与 MCP 权限模型

- **不可变版本与主控编排**：每个子智能体绑定 1 个 `orchestrator` SKILL 与 0~N 个 `capability` SKILL；业务阶段来源于 `orchestrator` SKILL 的 `workflow` 声明，而非硬编码 Java DAG。
- **严格权限隔离**：SKILL 仅描述工具用法，不授予调用权；运行时仅加载当前智能体绑定的 MCP 服务及服务级/智能体级工具白名单交集。`platform.runtime-auto-allow-tools`（默认 `["news_save_data"]`）替代硬编码工具放行。
- **独立 HTTP MCP 服务（`risk-news-mcp`）**：无直连数据库，通过 `PlatformDataClient` 调用平台 `/whiteList/mcp/**` 内部接口，当前暴露三大工具组：
  - `PublicOpinionAnalyzerMcpServer`：`query_rela_data`、`search_risk_profile_by_industry`、`query_cust_info_by_cust_no`、`batch_query_cust_info_by_cust_nos`（新增）、`query_cust_updown_relations`、`news_save_data`。
  - `RiskCommonMcpServer`：`bd_search`、`lookup_customer_by_name`、`rag_search` 等行内通用工具。
  - `ExternalCommonMcpServer`（本地/外网回归专用）：`ext_web_search`、`ext_lookup_customer_by_name`。

---

## 7. 数据库模型总览（32 张 TiDB 表）

全量 DDL 见 [`scripts/sql/tidb_schema.sql`](../scripts/sql/tidb_schema.sql)，按前缀分为三组：

### 7.1 参数与配置管理（`pmg_`，9 张）

| 表名 | 用途 |
| --- | --- |
| `pmg_skill` | SKILL 基本信息、类型（`orchestrator`/`capability`）、操作员/角色可见范围与最新版本指针 |
| `pmg_skill_version` | 不可变 SKILL 版本正文（Markdown）、SHA-256 校验值与发布状态（含动态主控提示词 `supervisor-system-prompt`） |
| `pmg_skill_asset` | 已发布 SKILL 版本附带脚本/参考文件与对象存储引用 |
| `pmg_mcp_server` | MCP 服务连接配置、环境变量引用（不存明文密钥）与服务级工具白名单 |
| `pmg_agent` | 智能体配置、模型参数、系统提示词与操作员/角色归属 |
| `pmg_agent_skill_binding` | 智能体与固定 SKILL 版本绑定及角色 |
| `pmg_agent_mcp_binding` | 智能体与 MCP 服务绑定及智能体级工具白名单 |
| `pmg_skill_mcp_requirement` | SKILL 声明的 MCP 服务及必需工具依赖 |
| `pmg_agent_routing_config` | 历史硬意图路由配置表（`platform.supervisor.enabled=false` 时回退保留） |

### 7.2 运行流水、对话与产物归档（`jng_`，19 张）

| 表名 | 用途 |
| --- | --- |
| `jng_chat_conversation` | 多轮对话会话、摘要、未读任务结果提醒（`read_status`）、归档状态（`is_archived`/`archived_at`/`last_viewed_at`）与工作区生命周期（`workspace_status`） |
| `jng_chat_message` | 聊天消息、客户端幂等键及历史单任务引用 |
| `jng_chat_message_task` | **（新增）**单条助手消息与 1~N 个并发子任务的多对多关联 |
| `jng_task_artifact` | **（新增）**子任务与主智能体受控归档产物索引（归属权、相对路径、SHA-256 与摘要） |
| `jng_agent_session` | 子任务会话、固定绑定/工作流快照、可恢复检查点、多任务幂等派发键、排队优先级（`priority`/`queued_at`）与存储模式（`storage_mode`） |
| `jng_agent_message` | 子任务内部消息顺序记录 |
| `jng_agent_run` | 子任务单次执行段记录（初始/恢复/重试） |
| `jng_agent_run_event` | 执行事件流、工具调用明细与阶段结果关联（`stage_result_id`） |
| `jng_agent_stage_result` | 工作流阶段结论、Markdown 正文与结构化证据 |
| `jng_human_interaction` | 人工审核检查点请求、响应与状态 |
| `jng_file_asset` | 智能体生成文件存储记录（兼容历史下载接口） |
| `jng_skill_builder_session` / `message` / `asset` | SKILL 构建工作台草稿、对话与资源（3 张） |
| `jng_aigc_image_parse_log` / `jng_aigc_log` | AIGC 图像解析留痕及历史表（2 张） |
| `jng_intent_recognition_log` | 历史意图识别日志表（回退模式保留） |
| `jng_mcp_invoke_record` | MCP 工具调用审计与耗时留痕 |
| `jng_message_send_record` | 行内消息推送记录 |

### 7.3 业务事实与舆情排查结果（`bsg_`，4 张）

| 表名 | 用途 |
| --- | --- |
| `bsg_news_cust_profile_snapshot` | 客户舆情排查宽表（客户号、名称、行业集合 `industry_agg`、机构/团队/条线、用信余额、担保方式等） |
| `bsg_news_cust_updown_relation` | 客户上下游供应商/客户关联关系与供销占比 |
| `bsg_news_patrol_report` | 舆情排查分析报告主表（Markdown 正文、摘要、预警日期、批次 UID） |
| `bsg_news_patrol_customers` | 舆情排查命中客户明细表（含传导类型、敞口字段快照与报告关联） |

---

## 8. 核心 HTTP API 与前端交互架构

### 8.1 对话、任务与工作区核心接口（`ChatController`，前缀 `/api/v1/conversations`）

| 方法与路径 | 说明 |
| --- | --- |
| `GET /{id}` / `GET /mobile/{id}` | 获取会话详情、消息列表（含 `dispatched_tasks`）、自动清除未读提醒并刷新 `last_viewed_at` |
| `POST /{id}/messages` / `POST /{id}/messages/stream` | 同步或 SSE 流式发送消息（统一进入主智能体 ReAct 链路） |
| `POST /{id}/stop` | 统一停止当前主智能体流式回复或关联子任务 |
| `POST /{id}/rename` | 重命名历史会话标题 |
| `POST /{id}/archive` / `POST /{id}/unarchive` | 归档 / 取消归档历史会话 |
| `GET /{id}/tasks` | 获取当前对话下全部子任务的 Claw 实时看板（状态、阶段、排队位次、产物） |
| `POST /{id}/tasks/{sessionId}/cancel` | 取消排队中或停止运行中的指定子任务 |
| `GET /{id}/artifacts` | 列出当前对话下受控归档产物清单 |
| `GET /{id}/artifacts/{artifactId}/download` | 校验归属权后下载指定归档产物 |
| `GET /{id}/workspace/files` | 列出当前对话工作区全部文件（`supervisor/` + 归档产物 + 任务 `output/`） |
| `GET /{id}/workspace/file` | 按 `target` 在线内联预览（`inline=true`）或下载（`inline=false`）受控工作区文件 |

### 8.2 前端交互架构（`web/src`）

- **左侧会话栏（`ChatHistorySidebar.vue`）**：按操作员展示正常会话与已归档会话分组；支持会话重命名、归档/取消归档；展示后台子任务完成后的未读红点提醒并按最新完成时间自动浮顶。
- **对话主视图（`views/agentTask/index.vue` & `AgentTaskCard.vue`）**：单条主智能体回复下支持展示多张并发子任务状态卡片（含排队位次、运行中进度、待人工确认提示、完成产物快捷跳转及单任务取消按钮）。
- **右侧任务工作台（`TaskProgressPanel.vue` & `StageResultsPanel.vue`）**：支持在同对话多个并发子任务之间切换，实时查看阶段时间线、事件流、人工审核表单，并集成**统一工作区文件浏览器**，支持 PDF、Markdown、文本与图片的在线内联预览与一键下载。
