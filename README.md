# AgentScope Platform Java

本项目使用 Java 17、Spring Boot 3.5.6、AgentScope Java 2.0.3 和 MyBatis-Plus 3.5.12，提供普通多轮聊天、
SKILL 驱动的智能体工作流、人工审核及配置管理。

文档与内网携带范围见 [文档索引](docs/README.md)，部署准备见 [内网迁入指南](docs/PROJECT_HANDOVER.md#deployment)。
后端重构与五环境配置见 [后端分层与环境配置](docs/BACKEND_ARCHITECTURE.md)。
开发约定见 [AGENTS.md](AGENTS.md)，包含表名前缀、迁移及智能体架构规则。
目标环境的配置、数据及验收结果以交付记录为准。

## 当前能力

当前代码包含工作流切换门禁，默认配置为 fail-closed 的 `DRAIN`；目标环境状态以 readiness API 为准。
工商关系、业务资金关系和风险敞口三个业务 MCP 已由 Java 实现。后端部署为平台进程和一个常驻 MCP 进程，
通过 Streamable HTTP 交互，三个 MCP 使用独立 endpoint。MCP 通过平台内部 HTTP 数据 API 获取结果，
数据库查询和业务计算统一留在平台；常驻 MCP 不配置数据库。旧 stdio 入口同样使用 HTTP 数据适配。
工程继续复用现有 TiDB 数据库：

- 不创建数据库；
- 不包含 Flyway 或 Liquibase；
- 不启用 Hibernate/JPA DDL；
- `spring.sql.init.mode=never`；
- 启动不自动执行 DDL 或数据迁移，手工升级按目标库结构选择 SQL；
- 配置写入使用 MyBatis-Plus XML Mapper 和 Spring 事务。

已实现的兼容只读接口：

- `GET /api/v1/health`
- `GET /api/v1/skills`、`GET /api/v1/skills/{id}`
- `GET /api/v1/agents`、`GET /api/v1/agents/{id}`
- `GET /api/v1/mcp-servers`
- `GET /api/v1/runs`
- `GET /api/v1/sessions`、`GET /api/v1/sessions/{id}`
- `GET /api/v1/skill-builder/sessions`
- `GET /api/v1/skill-builder/sessions/{id}`
- `GET /api/v1/customer-relations?keyword=...`

列表和详情响应保持原 FastAPI 的 snake_case 字段及 `null` 字段，资源不存在时返回
`{"detail": "..."}`。

配置写接口：

- `POST /api/v1/skills`
- `POST /api/v1/skills/{id}/versions`
- `POST /api/v1/mcp-servers`、`PUT /api/v1/mcp-servers/{id}`
- `POST /api/v1/agents`、`PUT /api/v1/agents/{id}`
- `PUT /api/v1/agents/{id}/skills`

已发布 orchestrator SKILL 必须包含合法的 `workflow` YAML frontmatter。版本内容只允许
新增，使用 SKILL 行锁串行分配版本号；Agent 写入前会校验 SKILL 角色、MCP 依赖、服务状态
和工具白名单。MCP 配置只接受环境变量名引用，不接受明文密钥。

运行接口：

- `POST /api/v1/runs`：同步模型调试运行，提供受限的普通 Java Tool。
- `POST /api/v1/sessions`：创建固定 SKILL/MCP 快照的异步工作流会话。
- `POST /api/v1/sessions/{id}/retry`：从 Java 检查点恢复失败会话。
- `POST /api/v1/sessions/{id}/interactions/{iid}/respond`：恢复人工检查点。

运行时使用 AgentScope Java `HarnessAgent`、OpenAI 兼容模型网关、会话固定的只读
SKILL 仓库和 MCP 工具白名单。`UpdateStage` 与 `PublishStageResult` 由声明式 workflow 门禁
校验；工作流未到终态时不会交付最终文本。Session 状态带 `agentscope-java` 标记，明确拒绝
恢复不兼容的 Python AgentState。Java run 使用数据库状态原子认领、运行心跳和完成前校验，
防止过期 worker 覆盖后续重试结果。

### 工作流阶段上下文

默认启用 `platform.stage-context-enabled`。受控任务通过 `UpdateStage` 进入新阶段后，
推理请求保留系统提示、用户问题、人工审核、切换阶段的整组工具调用及当前阶段历史。
已完成阶段以最近一次成功发布的摘要和产物 ID 写入推进回执的 `previous_stage_results`。
门禁拒绝不会切换阶段。无法核实上游发布回执或定位切换边界时，运行时保留完整输入。
设为 `false` 可关闭筛选和产物回查工具。普通聊天和自由模式不启用阶段筛选。

- `PublishStageResult` 的 `data` 应携带关键事实和可用的 `file_ref`。上游阶段均分
  `platform.stage-context-data-chars` 的字符预算（默认 6000），每阶段另保留最多 512 个摘要字符。
  超限时标明截断，优先保留短文件引用和标量。该字符预算只约束上游数据。
- 需要原文时，`ReadStageResult` 仅按本会话已接受的 `stage_result_id` 读取 `summary`、
  `content_markdown` 或 `data`。从 `offset=0` 开始，按 `next_offset` 继续到空值。
  `data` 要拼接所有页再解析。分页读取不会重新调用业务工具。
- 完整 SDK 历史保留在平台检查点中。受控任务每次用独立内存存储，跨实例恢复以平台检查点为准。
  通过 `MODEL_CALL_END` 事件的 `input_tokens`、`output_tokens`、`cached_tokens`
  核对逐轮用量。统计依赖模型网关返回 usage，缺失或全零时无法判断实际窗口占用。

### 阶段内输入预算

`platform.stage-budget-enabled` 默认为 `true`，独立于跨阶段筛选开关，只用于受控工作流。
每轮先完成阶段交接和大结果卸载，再用 Java 估算 OpenAI 格式化后的消息、工具定义和请求格式。
估算按 UTF-8 每 3 字节约 1 token 加消息开销计算，无额外模型调用。实际分词与网关模板可能不同，
不能用估算代替网关用量，也不保证网关一定接受请求。

按有效模型名配置窗口。以下为配置模板，部署时要核实窗口并为输出和估算误差留出余量。
带点的模型名用方括号保留原名。未确认时省略对应模型条目。

```yaml
platform:
  stage-budget-enabled: true
  stage-model-budgets:
    "[qwen-chat-3.8]":
      window-tokens: ${QWEN_CONTEXT_WINDOW}
      reserve-tokens: ${QWEN_OUTPUT_RESERVE}
    "[deepseek-chat-v4]":
      window-tokens: ${DEEPSEEK_CONTEXT_WINDOW}
      reserve-tokens: ${DEEPSEEK_OUTPUT_RESERVE}
```

可用输入预算为窗口减去输出预留。请求指定更大的生成上限时，按更大值预留。
配置须满足 `0 < reserve-tokens < window-tokens`。缺少模型条目时只按 32000 个输入 token
的软目标触发整理，不据此拦截请求。软目标不代表内网模型窗口。

| 预估输入占可用预算比例 | 逐档增加的处理 |
|---|---|
| 60% | 对当前固定版本 SKILL 的 references 比对工具、参数及完整内容，保留最新相同副本 |
| 75% | 将确认写入成功且可回查的 `write_file` 长正文替换为历史调用引用，保留路径和回执 |
| 85% | 对退出码为零且输出未截断的 `execute` 长命令做相同处理，保留输出。缩短后来同参调用成功的旧工具报错 |
| 压缩后仍超过已配置的可用预算 | 记录超限原因并在调用网关前停止，错误中给出预计输入、可用预算及输出预留 |

最近 4 个 assistant 轮次、系统与用户指令、活动 SKILL 正文、上游摘要、人工审核、业务工具结果、
未完成或无法配对的调用均保留。长入参阈值为 1024 个字符。启用沙箱后，`ReadStageInput`
可按 `tool_call_id` 及 `offset` 分页回查当前阶段成功写入的正文及命令，按 `next_offset` 继续到空值。
回查从原始 SDK 历史取值，不访问当前文件或重放命令。未向模型提供回查工具时不精简长入参。

发生压缩、达到 85% 或超限时，`CONTEXT_COMPACTED` 记录触发原因、阈值、预算、
`estimated_tokens_before`、`estimated_tokens_after`、`estimated_tool_tokens`、
`estimated_tokens_saved` 及按类型统计的修改块数。事件不含正文或工具参数。
`outcome` 分别为 `compacted`、`protected`（没有可安全精简的内容）或 `blocked`。
对照 `MODEL_CALL_END.input_tokens` 检查实际消耗，并留意网关未返回 usage 的情况。

### 人工审核与切换

人工审核使用由 Java 后端控制的版本化契约。当前
`customer_relation_confirmation` 固定为 `schema_version: 1`：模型工具 Schema 禁止任意
扩展字段，运行时在入库前统一归一化主体、关联企业、关系和证据字段，API 查询时兼容历史
payload，人工响应在推进工作流前再次归一化并校验；非法响应返回 422 且不会消费检查点。
`response_schema` 由服务端生成，前端只负责编辑契约允许的字段。该机制复用现有
`request_json` 和 `response_json`，不要求数据库 DDL。

切换控制提供 `GET /api/v1/cutover/readiness` 和 `DRAIN/SHADOW/CANARY/FULL/ROLLBACK`
门禁。默认 `DRAIN` 拒绝创建新 Java Session；只有备份、影子、路由、安全和 legacy 排空条件
满足后才允许灰度或全量。运行步骤和待验证条件见
[切换运行手册](docs/PHASE5_CUTOVER_RUNBOOK.md)。

Skill Builder 与 MCP 测试接口：

- `POST /api/v1/skill-builder/sessions`
- `POST /api/v1/skill-builder/sessions/{id}/messages`
- `PUT /api/v1/skill-builder/sessions/{id}/draft`
- `POST /api/v1/skill-builder/sessions/{id}/assets`
- `DELETE /api/v1/skill-builder/sessions/{id}/assets/{assetId}`
- `POST /api/v1/skill-builder/sessions/{id}/publish`
- `POST /api/v1/mcp-servers/{id}/test`

Builder 使用独立、无业务 MCP 的模型调用，发布时复用现有 workflow 校验、不可变
SKILL v1、资源快照和 MCP 依赖规则。JSON 文本资源接口单文件最大 1 MB；multipart 支持二进制附件和 ZIP，限制见附件存储文档；
已发布 Builder 会话只读。MCP 测试按服务白名单返回工具，并在成功和失败路径都关闭客户端。

## 通用多轮聊天与 @ 智能体

默认入口 `/runs` 是聊天页面，直接发送消息即可进行普通 LLM 对话，不需要配置智能体、
SKILL 或 MCP。输入 `@` 后从候选列表选择智能体，或点击 `@ 智能体` 按钮，选择只在本轮生效。
下一轮没有显式选择时回到普通聊天。原任务页和历史保留在 `/tasks`，顶部“返回对话”按钮
携带原聊天 ID，回到离开前的会话。“查看分析任务历史”直接打开历史记录，选中任务后进入
“任务详情”，查看进度、人工审核和最终报告。普通聊天使用模型真实流式输出，收到第一段即显示。

显式 `@` 舆情智能体时，纯问候直接回复并提示提供新闻。其他消息先按本轮内容识别意图，
只有新舆情才交给所选智能体执行核验。无关问题、已有任务的进度追问或识别失败不会新建任务或调用搜索工具。
该检查独立于未指定智能体时的自动路由开关。舆情智能体根据 `RISK_ANALYSIS` 路由、
`agent.default-risk-agent-id` 或已启用的核验 SKILL 识别。自定义核验 SKILL 名称可通过
`agent.risk-verification-skill-names` 配置。

将当前环境已配置的舆情分析 Agent UUID 填入 `PLATFORM_SUPER_AGENT_SUBAGENT_IDS` 后，聊天的
`@` 菜单会提供「主智能体」。主智能体根据本轮意图直接回答，或派发到允许名单中的一个专业智能体。
舆情分析使用独立的任务会话，并在原对话中展示人工审核、执行进度和报告。多个 Agent UUID 使用英文逗号分隔。

聊天使用独立的 `jng_chat_conversation`、`jng_chat_message` 表；分析任务仍使用现有 `jng_agent_session`。
空库使用完整 [tidb_schema.sql](scripts/sql/tidb_schema.sql) 初始化，包含当前全部 25 张表。
已有数据的库先比对当前 DDL，再制定保留数据的差异升级方案；应用启动不自动执行迁移。

聊天接口（请求和响应使用 snake_case）：

- `POST /api/v1/conversations`：请求 `{ "model_name": "已配置模型" }`，也可传 `{}` 使用默认模型。
- `GET /api/v1/conversations`：最近 100 个聊天的摘要列表。
- `GET /api/v1/conversations/agent-options`：可用的主智能体入口；没有可派发的子智能体时返回空列表。
- `GET /api/v1/conversations/{id}`：全部聊天消息和关联任务详情。
- `POST /api/v1/conversations/{id}/messages`：兼容的完整回复接口。
- `POST /api/v1/conversations/{id}/messages/stream`：页面使用的 POST SSE 流式接口，事件为
  `accepted`（用户消息已保存）、`delta`（新增正文）、`complete`（最终会话），异常使用 `error`。

消息请求示例：

```json
{
  "request_id": "238a026a-c0d4-4db3-9134-cf46d4dff8fe",
  "content": "解释刚才的分析结果",
  "agent_id": null,
  "model_name": "已配置模型"
}
```

`agent_id` 可空；仅显式选择智能体时携带其 ID。选择主智能体时使用 `agent-options` 返回的 ID。
正文中的邮箱或未选择的 `@文字` 不会触发分析。
每轮 `request_id` 使用新的 UUID；网络重试复用原 UUID 和原消息内容，防止重复消息或重复分析。
失败轮次保存为 `failed`，最新失败消息可使用同一 UUID 重试；若后面已有新消息，应作为新消息发送。
生成失败返回带失败消息和已生成部分回复的会话；参数非法为 422，不同内容复用 UUID 或同会话并发发送为 409。

每轮模型请求包含通用 system prompt、较早历史摘要、近期成功消息和当前输入。
消息与摘要持久化，刷新后可以从 URL 的 `conversation` 参数或历史列表恢复。
近期历史采用 16000 字符的保守预算，较早消息分块压缩为最多 4000 字符的摘要；
当前输入最多 12000 字符。摘要由同一模型生成，额外产生模型请求。
这是当前聊天的记忆，新建聊天不会自动继承其他聊天的记忆。

分析任务在聊天中展示进度、人工审核、失败重试及阶段结果。完成后优先读取
`report_generation` 阶段报告，回填聊天消息，后续普通聊天即可引用。
若报告在较早摘要生成后才到达，旧摘要会失效并在下一轮重建。
智能体执行仍遵守原切换门禁、固定 SKILL/MCP 快照和审核契约。

聊天模型调用不持有数据库事务；行锁串行预留同会话的生成请求，使用独立、有界的聊天线程池。
单次模型请求无数据超时 90 秒、总等待最多 100 秒，含模型排队和历史压缩的一轮总超时 180 秒。
流式 HTTP 使用独立有界线程池和 210 秒超时。
用户消息在生成前保存；助手流式正文先保存首段，再每约 750 毫秒更新同一消息，完成时写入完整正文。
生成失败时保存部分正文及失败状态；浏览器断线后后端继续生成并保存，刷新可读取结果。
失败重试复用同一轮消息并替换该轮助手正文，不为每个 token 或每次重试建立独立审计记录。
历史摘要保存在 `jng_chat_conversation.summary_text`，摘要模型请求的完整输入输出不额外落表。
进程异常后遗留的生成请求在五分钟后再次读取会话时标记失败，允许重试。

聊天测试覆盖普通历史恢复、摘要压缩、幂等、并发、过期恢复、模型失败、@ 路由和报告回填。
真实 HTTP / TiDB 测试使用模拟模型和捕获的工作流调度，不执行付费推理或业务 MCP；
先确认目标为本地开发库，具有当前 DDL 定义的聊天表和可用的编排智能体；测试完成后删除本次创建的临时聊天和任务：

```bash
RUN_CHAT_TIDB_INTEGRATION_TESTS=true mvn -Dtest=ChatTidbIntegrationTest test
```

## 工程结构

这是一个单 Maven 模块、单 Spring Boot 服务。所有后端代码统一位于
`src/main/java/com/agentscope/platform`，通过 package 保持职责边界：

- `api`：HTTP API；`dto`：请求和响应；`common.exception`：统一异常。
- `service`：业务校验、事务、聊天和运行日志协调。
- `common.constant`：中文错误文案、状态和边界常量。
- `config`：Spring Boot 配置映射。
- `domain`：纯 Java 领域模型和端口。
- `persistence.repository/dao/entity/data/support`：聚合适配、XML Mapper 接口、表实体、查询投影和转换。
- `src/main/resources/mapper`：集中维护 SQL 和结果映射。
- `workflow`：声明式工作流 frontmatter 解析和图校验。
- `runtime`：AgentScope Java、MCP、SKILL 快照、工作流工具和运行事件适配。
- `skillbuilder`：对话式 SKILL 创建器、模型响应校验和资源路径规则。
- `chat`：通用模型调用、上下文组装和历史摘要。
- `mcp`：工商关系、业务资金关系与风险敞口 MCP 能力。

## 本地运行

Java 环境必须是 JDK 17、Maven 3.9+。应用读取当前目录中被 Git 忽略的
`.env.local`，也可以直接使用环境变量。首次配置可复制 `.env.example` 后填写本地值。

```bash
mvn clean verify
```

在当前 macOS Homebrew 环境中，Maven 可能自动选择系统中的 JDK 27。启动后端时应显式指定
JDK 17，避免触发 Maven Enforcer 的 Java 版本校验：

```bash
cd /Users/lizj/Desktop/Code/AgentScope_java

export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
mvn verify
# 两个终端分别启动（先准备 .env.local/.env.mcp.local，设置匹配的内部数据 API token）
bash scripts/start_platform.sh
bash scripts/start_mcp.sh
```

启动成功后，服务监听 `http://127.0.0.1:8000`，可通过下列地址检查后端和数据库连接：

```text
http://127.0.0.1:8000/api/v1/health
```

默认测试验证 API 契约、事务、版本不可变性、工作流门禁、Java 状态隔离和 SKILL 快照。
需要对现有 TiDB 执行会自动回滚的集成测试时运行：

```bash
RUN_TIDB_INTEGRATION_TESTS=true mvn -Dtest=ExistingTidbCommandIntegrationTest test
```

验证 Vue 人工审核与真实 Java HTTP API、TiDB 和三个 Java stdio MCP 的链路时运行：

```bash
RUN_TIDB_BROWSER_INTEGRATION_TESTS=true mvn -Dtest=HumanReviewTidbMcpIntegrationTest test
```

此测试使用 `.env.local` 中的 TiDB 连接、已安装的前端依赖和本机 Chrome。测试启动随机端口的
Java 服务与端口 5174 的 Vite 服务，从 MCP 查询现有关系数据，创建三个临时审核会话，覆盖
真实 422 后的状态保留、排除全部、JSON 编辑、受阻阶段重试及重复提交的 409 保护。测试读取
数据库中的最终响应，并检查事务提交后的恢复任务与检查点；模型执行在调度入口被捕获，不调用
DeepSeek。临时会话及其交互、消息和运行记录在测试结束时删除；启动恢复扫描在测试中禁用，
避免修改既有会话。强制终止测试进程会绕过清理，临时会话标题以 `human-review-tidb-mcp-` 开头。
浏览器用例位于 `web/e2e/live/`，由上述 Maven 测试配置测试会话后执行，不包含在普通前端 E2E 中。

需要额外验证真实 DeepSeek Builder 调用时，可运行下列回滚集成测试；测试不会保留 Builder
会话或 SKILL 数据：

```bash
RUN_DEEPSEEK_INTEGRATION_TESTS=true mvn -Dtest=RealSkillBuilderSmokeTest test
```

也可以执行 `mvn package` 后运行
`bash scripts/start_platform.sh` 和 `bash scripts/start_mcp.sh`（默认端口 8000 / 8001）。
MCP 配置模板为 [`deploy/mcp.env.example`](deploy/mcp.env.example)，
已有注册切换、凭据、回退与并发会话说明见 [`双服务部署`](docs/MCP_HTTP_DEPLOYMENT.md)。

健康检查地址：<http://127.0.0.1:8000/api/v1/health>。

配置示例见 `.env.example`。禁止提交真实密码或 API Key。

## 演示关系数据与内网拆分

旧 `scripts/sql/seed_multisector_demo_relations.sql` 依赖已退役混合表，不应在当前结构上重跑。
当前模拟演练使用杭州银行种子和跨行业种子，顺序见 [内网迁入指南](docs/PROJECT_HANDOVER.md#deployment)。

关系能力已经拆为两个 MCP、两张关系表：`customer-relations` 读取
`bsg_corporate_relation`，负责工商、股权和控制关系；`business-fund-relations` 读取
`bsg_business_fund_relation`，负责尽调上下游和资金往来。现有 `risk-exposures` MCP 继续独立
保留。建模原则和内网迁移说明见 [交付手册 MCP 章节](docs/PROJECT_HANDOVER.md#mcp)，依赖已有工商 MCP 注册和绑定的注册同步脚本
位于 `scripts/sql/split_relation_mcps.sql`。

## Vue 3 前端

前端工程统一位于 `web/`，使用 Vue 3 + JavaScript，业务代码、组件脚本、测试和构建配置均为 JavaScript，
无需编写 TypeScript 或执行类型编译。要求 Node.js 20.19+（20.x）和 pnpm 10.34.6。开发服务器会将
`/api` 代理到本地 Java 服务的 `http://127.0.0.1:8000`：

```bash
cd web
pnpm install --frozen-lockfile
pnpm dev
```

生产构建与测试：

```bash
pnpm build
pnpm test
pnpm test:e2e
```

前端目录、配置及内网维护步骤见 [web/README.md](web/README.md)。

浏览器入口为 <http://127.0.0.1:5173>。生产环境应将 `web/dist/` 作为静态站点部署，并将
`/api/` 同源反向代理到 Java 服务；Vue Router history 路由需回退到 `index.html`。

SKILL 附件现在上传至 RustFS，配置及数据库迁移见
[交付手册附件与存储章节](docs/PROJECT_HANDOVER.md#data)；尚未实现的 Python runner 接入方案见
[增量开发章节](docs/PROJECT_HANDOVER.md#extension) 第 10.7 节。

## 杭州银行舆情风险排查

只读 MCP 工具 `screen_bank_credit_customers` 根据机构、企业精确编码和业务日期，
查询银行客户身份与授信快照，覆盖已用信、未提款和表外业务。身份未知、范围未知与零余额分开返回。
阶段二扩展关系后筛选我行客户，人工确认后阶段三重新筛选，保留非我行传导节点。
主控流程 [v5](docs/skills/opinion-risk-investigation-v5.md) 已发布并绑定，
已有 Session 的固定 SKILL/MCP 快照不会自动更新。

完整表结构、全部表/字段注释和迁移执行记录见 [TiDB 当前表结构](docs/TIDB_SCHEMA.md)，
全量建表 SQL 为 [tidb_schema.sql](scripts/sql/tidb_schema.sql)。
业务口径见 [银行舆情风险排查](docs/BANK_PUBLIC_OPINION_SCREENING.md)。
只读核验新 MCP：`python3 scripts/verify_bank_credit_mcp.py`，不会创建任务或调用模型。
所有本轮演示客户和授信金额均为模拟，不能用于真实业务结论。

跨行业演练已写入 TiDB：24 行业、100 个新增模拟客户，加原 4 个客户共 104 个；
390 条新增授信快照，加原 4 条共 394 条。日期为 2026-09-30 与 2026-10-01。
真实企业名称只用于新闻主体检索，模拟客户身份和假设业务链不能作为真实银行风险证据。
行业与真实主体映射见 [跨行业演练指南](docs/HANGZHOU_MULTISECTOR_DEMO.md)，
全部新增客户资料见 [客户目录](docs/HANGZHOU_BANK_CUSTOMER_CATALOG.csv)。
只读核验：`python3 scripts/verify_hangzhou_multisector_mcp.py`，不创建任务或调用模型。

## OpenAI 兼容模型网关

默认使用 DeepSeek；内网可在 `.env` 或 `.env.local` 设置 `LLM_BASE_URL`、`LLM_API_KEY`、
`LLM_MODEL`、`LLM_MODELS`。`.env.local` 覆盖 `.env`，系统环境变量优先。
`LLM_BASE_URL` 填 API 前缀（例如 `http://model-gateway.internal:8000/v1`），客户端追加 `/chat/completions`。
`LLM_MODEL` 为单个默认模型；`LLM_MODELS` 是逗号分隔的可选列表。智能体任务页可直接选择分析模型，
选择仅用于当前新任务并固定在快照中，不修改 Agent 默认配置。人工续跑和重试沿用选定模型。
SKILL 创建器使用环境默认模型。现有 `DEEPSEEK_*` 配置继续兼容，协议统一为 OpenAI Chat Completions，无需 `LLM_FORMAT`。
详细配置、重启及内网验收步骤见 [内网部署指南](docs/PROJECT_HANDOVER.md#deployment)。
