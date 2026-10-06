# AgentScope Platform Java

本仓库用于将现有 AgentScope Python 平台重构为 Java 17、Spring Boot 3.x 和
AgentScope Java 2.0.3。

文档与内网携带范围见 [文档索引](docs/README.md)，部署准备见 [内网迁入指南](docs/PROJECT_HANDOVER.md#deployment)。
下文已执行迁移、发布绑定及演示数量为开发环境记录，不代表内网状态。

## 当前阶段

当前代码包含“阶段 5：切换”门禁，默认配置为 fail-closed 的 `DRAIN`；目标环境状态以 readiness API 为准。
工商关系、业务资金关系和风险敞口三个业务 MCP 已由 Java 实现。工程继续复用现有 TiDB 数据库：

- 不创建数据库；
- 不包含 Flyway 或 Liquibase；
- 不启用 Hibernate/JPA DDL；
- `spring.sql.init.mode=never`；
- 启动不自动执行 DDL 或数据迁移，手工升级按目标库结构选择 SQL；
- 配置写入使用 Spring JDBC 显式 SQL 和 Spring 事务。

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

阶段 3 新增运行接口：

- `POST /api/v1/runs`：同步 DeepSeek 调试运行，提供受限的普通 Java Tool。
- `POST /api/v1/sessions`：创建固定 SKILL/MCP 快照的异步工作流会话。
- `POST /api/v1/sessions/{id}/retry`：从 Java 检查点恢复失败会话。
- `POST /api/v1/sessions/{id}/interactions/{iid}/respond`：恢复人工检查点。

运行时使用 AgentScope Java `HarnessAgent`、DeepSeek OpenAI 兼容模型、会话固定的只读
SKILL 仓库和 MCP 工具白名单。`UpdateStage` 与 `PublishStageResult` 由声明式 workflow 门禁
校验；工作流未到终态时不会交付最终文本。Session 状态带 `agentscope-java` 标记，明确拒绝
恢复不兼容的 Python AgentState。Java run 使用数据库状态原子认领、运行心跳和完成前校验，
防止过期 worker 覆盖后续重试结果。

人工审核使用由 Java 后端控制的版本化契约。当前
`customer_relation_confirmation` 固定为 `schema_version: 1`：模型工具 Schema 禁止任意
扩展字段，运行时在入库前统一归一化主体、关联企业、关系和证据字段，API 查询时兼容历史
payload，人工响应在推进工作流前再次归一化并校验；非法响应返回 422 且不会消费检查点。
`response_schema` 由服务端生成，前端只负责编辑契约允许的字段。该机制复用现有
`request_json` 和 `response_json`，不要求数据库 DDL。

阶段 5 新增 `GET /api/v1/cutover/readiness` 和 `DRAIN/SHADOW/CANARY/FULL/ROLLBACK`
门禁。默认 `DRAIN` 拒绝创建新 Java Session；只有备份、影子、路由、安全和 legacy 排空条件
满足后才允许灰度或全量。运行步骤和待验证条件见
[切换运行手册](docs/PHASE5_CUTOVER_RUNBOOK.md)。

阶段 3.5 补齐了原前端依赖的全部 Skill Builder 写接口：

- `POST /api/v1/skill-builder/sessions`
- `POST /api/v1/skill-builder/sessions/{id}/messages`
- `PUT /api/v1/skill-builder/sessions/{id}/draft`
- `POST /api/v1/skill-builder/sessions/{id}/assets`
- `DELETE /api/v1/skill-builder/sessions/{id}/assets/{assetId}`
- `POST /api/v1/skill-builder/sessions/{id}/publish`
- `POST /api/v1/mcp-servers/{id}/test`

Builder 使用独立、无业务 MCP 的 DeepSeek 模型调用，发布时复用现有 workflow 校验、不可变
SKILL v1、资源快照和 MCP 依赖规则。JSON 文本资源接口单文件最大 1 MB；multipart 支持二进制附件和 ZIP，限制见附件存储文档；
已发布 Builder 会话只读。MCP 测试按服务白名单返回工具，并在成功和失败路径都关闭客户端。

## 工程结构

这是一个单 Maven 模块、单 Spring Boot 服务。所有后端代码统一位于
`src/main/java/com/agentscope/platform`，通过 package 保持职责边界：

- `api`：HTTP API、DTO 和统一异常响应。
- `config`：Spring Boot 配置映射。
- `domain`：纯 Java 领域模型和端口。
- `persistence`：TiDB/MySQL 数据访问适配器。
- `workflow`：声明式工作流 frontmatter 解析和图校验。
- `runtime`：AgentScope Java、MCP、SKILL 快照、工作流工具和运行事件适配。
- `skillbuilder`：对话式 SKILL 创建器、模型响应校验和资源路径规则。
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

JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home \
mvn spring-boot:run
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
`java -jar target/agentscope-platform-java-0.1.0-SNAPSHOT.jar`。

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
