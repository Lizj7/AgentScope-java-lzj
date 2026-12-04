# AgentScope Java 项目交付与维护手册

本文面向内网接手本项目的开发、测试、部署和运维人员。目标是使接手人员能够定位代码、复用已有能力、部署运行、排查任务，并完成增量开发。

本文描述当前代码的功能、接口、数据结构和维护方式。交付时记录实际交付提交号、JAR 和静态包校验值、数据库结构及配置清单；目标环境验收结果填写在第 14 章交付记录中。

阅读顺序建议：开发人员先读第 1–6 章，再按需求查第 7–10 章；部署人员读第 11–13 章；项目负责人核对第 14 章交接清单。

聊天维护入口：[调用链、状态与摘要](#chat)、[请求与 SSE 契约](#chat-api)、第 8.6 节表结构、第 9.4 节页面恢复、第 10.8 节扩展步骤，以及第 11–14 章部署/验收/排障。

## 目录

1. [项目定位、范式与能力边界](#overview)
2. [代码地图与职责边界](#architecture)
3. [通用能力与复用入口](#reuse)
4. [Agent 运行与交互调用链](#runtime)
5. [SKILL 与工作流开发](#workflow)
6. [MCP 能力、连接及扩展](#mcp)
7. [HTTP 接口与请求契约](#api)
8. [数据库、版本、快照与附件](#data)
9. [前端开发及组件复用](#frontend)
10. [增量开发操作指南](#extension)
11. [内网迁入、构建与部署](#deployment)
12. [验证与交付验收](#verification)
13. [日常维护与故障定位](#operations)
14. [交接清单与待完善事项](#handover)

<a id="overview"></a>
## 1. 项目定位、范式与能力边界

### 1.1 当前项目是什么

本项目提供通用多轮聊天和以 SKILL 为中心的 Agent 工作流。默认入口是聊天；用户显式选择 @ 智能体后，当前消息创建一个完整分析任务，任务报告随后回填聊天，下一轮默认继续普通对话。后端负责配置管理、模型执行、业务工具调用、阶段结果保存、人工确认和故障恢复；前端提供聊天、任务历史及 SKILL、MCP、Agent 配置界面。当前示例业务为银行舆情风险排查，包含企业主体定位、工商关系、业务/资金关系、授信范围筛查和风险报告。

当前开发范式可以概括为：**分层平台服务 + 独立 MCP HTTP 适配服务 + 命令/查询分离 + SKILL 声明流程 + Java 工具和 MCP 提供能力 + 数据库检查点驱动恢复**。

| 维度 | 当前实现 | 对接手开发的影响 |
| --- | --- | --- |
| 工程形态 | 单 Maven 模块、单 Spring Boot HTTP 服务 | 新业务先沿现有 package 扩展；无需先拆微服务或多模块 |
| 业务入口 | HTTP Controller → Service → Repository → Mapper/XML / runtime | Controller 保持轻量；业务校验与事务放在应用服务 |
| 命令/查询 | `*CommandRepository`、`*QueryRepository`，部分查询直接映射 API View | 类似 CQRS 的职责拆分，共用同一数据库；没有独立读库或消息总线 |
| 通用聊天 | `ChatService → ChatContextAssembler → ChatModel`，历史和摘要存 TiDB | 无需配置 Agent/SKILL/MCP；普通聊天不使用 Harness 或工作流工具 |
| Agent 编排 | `HarnessAgent` 运行一个主控 SKILL，并按需加载能力 SKILL | 能力 SKILL 是提示词/资源包，并不自动创建子 Agent |
| 阶段控制 | workflow YAML + `WorkflowGuard` + `UpdateStage` | 改提示词不能绕过 Java 阶段门禁 |
| 执行模式 | 普通聊天同步/POST SSE；工作流 Session 异步；Run 同步调试 | 聊天完成、任务创建、任务完成是不同事件，必须分别读取状态 |
| 人工交互 | 外部工具事件 → 检查点 → HTTP respond → 工具结果续跑 | 复用现有人工交互恢复链，避免另做一套暂停逻辑 |
| 数据访问 | MyBatis-Plus XML Mapper、Spring 事务 | 没有 JPA、自动 DDL 或自动迁移框架 |
| 前端 | Vue 3 Composition API、JavaScript、Pinia、Vue Router | 复用 API 客户端、SSE 解析和任务轮询；项目无 TypeScript 编译流程 |

该工程不是严格的六边形架构：`persistence` 会引用 runtime 模型和 API View，`workflow/WorkflowGuard` 会读取 SDK `AgentState`，`workflow` 校验器有 Spring 注解。`domain` 目前仅有少量领域类型和端口。开发规范表达的是职责约束，不能据此假定仓库已经实现全面的领域隔离或自动架构检查。

### 1.2 技术基线

| 组件 | 版本/要求 | 来源 |
| --- | --- | --- |
| Java | JDK 17；构建校验范围 `[17,18)` | [`pom.xml`](../pom.xml) |
| Maven | 3.9+ | Maven Enforcer |
| Spring Boot | 3.5.6 | Maven BOM |
| AgentScope Java | 2.0.3 | `agentscope-harness`、`agentscope-extensions-model-openai` |
| 数据库 | TiDB/MySQL 协议，MySQL Connector/J | JDBC 配置；全量 DDL 含 TiDB 扩展注释，其他 MySQL 环境需兼容性验收 |
| 对象存储 | RustFS/S3 兼容；MinIO Java SDK 8.5.17 | `SkillObjectStorage` |
| ZIP | commons-compress 1.28.0 | `SkillArchiveCodec` |
| Node.js / pnpm | Node 20.19+ 且 `<21`；pnpm 10.34.6 | [`web/package.json`](../web/package.json) |
| 前端依赖 | Vue 3.5.43、Pinia 3.0.4、Router 4.6.4、Vite 8.3.2 | `web/package.json` / lockfile |
| 测试 | JUnit / Spring Boot Test / H2；Vitest / Playwright | `src/test` / `web` |

### 1.3 已实现与待实现

已实现：普通多轮聊天及持久化历史/摘要、POST SSE/部分回复保存、request_id 幂等与失败重试、聊天显式 @ 智能体/任务卡片/报告回填，SKILL 不可变版本、附件与 ZIP 导入导出、软删除、Agent/MCP 管理、模型列表和单任务选模、异步工作流、人工审核、失败重试、运行事件与阶段结果、Java 检查点隔离、启动时过期任务扫描、切换 readiness 门禁、独立常驻进程中的三个 Java Streamable HTTP MCP（保留 stdio 兼容入口）。

以下不应作为已有平台能力交付：

- `run_skill_script` / Python runner：只有设计文档；读取 `.py` 附件会显示源码，不执行脚本。
- 多 Agent 协同：正常和调试 Harness 均关闭 subagents / dynamic subagents。
- 任意文件、Shell、动态 SKILL、默认工作区技能、Harness 自带记忆和会话持久化：当前明确关闭；普通聊天有独立的数据库历史与摘要，不跨会话。
- 任意人工表单类型：当前新建交互只接受 `customer_relation_confirmation`，契约版本为 1。
- 工作流事件的浏览器 SSE、WebSocket：当前未实现；普通聊天已支持 POST SSE，工作流进度/人审仍通过 HTTP 轮询读取。
- 新闻联网检索：当前没有对应工具；内网任务应提供新闻正文、日期、来源等输入。
- 用户身份、SSO、RBAC、管理端认证授权：当前仓库未实现；生产接入需作为目标环境工作项。
- 自动数据库升级、分布式任务队列、定时持续恢复扫描、任务取消 API：当前没有这些机制。

<a id="architecture"></a>
## 2. 代码地图与职责边界

### 2.1 目录地图

下表后端包均相对于 `src/main/java/com/agentscope/platform/`。

| 位置 | 主要职责 | 首先阅读的文件 |
| --- | --- | --- |
| 根目录 | HTTP / stdio MCP 两种启动模式分流 | [`PlatformApplication`](../src/main/java/com/agentscope/platform/PlatformApplication.java) |
| `api/`、`dto/`、`common/exception/` | 路由、参数校验、请求/响应契约、统一异常 | `SessionQueryController`、`RuntimeRequests`、`SessionViews`、`ApiExceptionHandler` |
| `service/` | 配置校验、业务事务、运行命令、聊天、Builder、切换门禁 | `PlatformCommandService`、`RuntimeCommandService`、`ChatService`、`SkillBuilderCommandService` |
| `chat/` | 通用对话模型端口、历史/摘要组装、无工具模型适配 | `ChatModel`、`ChatContextAssembler`、`GeneralChatModel` |
| `config/` | 配置绑定、模型工厂、有限线程池、MVC 异步响应 | `PlatformProperties`、`OpenAIModelFactory`、`RuntimeExecutorConfiguration`、`ChatWebConfiguration` |
| `domain/` | 少量纯 Java 领域类型和端口 | `CutoverMode`、`port/DatabaseHealthPort` |
| `persistence/`、`resources/mapper/` | 分离 Repository、Mapper、实体、投影与 XML SQL；JSON 转换、行锁与快照 | `RuntimeConfigurationRepository`、`SessionCommandRepository`、`RuntimeJournalService`、`ChatRepository` |
| `runtime/` | SDK 边界、执行协调、平台工具、人工契约、检查点 | `AgentScopeRuntime`、`SessionExecutionCoordinator`、`HumanInteractionContractService` |
| `workflow/` | YAML 解析、工作流图校验、阶段推进规则 | `WorkflowManifestValidator`、`WorkflowGuard`、`WorkflowState` |
| `skillbuilder/` | 模型生成草稿、Markdown 归一化、资源路径、ZIP | `SkillBuilderGenerator`、`AgentScopeSkillBuilderGenerator`、`SkillArchiveCodec` |
| `storage/` | 内容寻址附件上传、读取与校验 | `SkillObjectStorage` |
| `mcp/` | MCP 协议工具与业务服务/查询 | `McpServerLauncher`、`McpBusinessConfiguration`、三个业务子包 |
| `src/main/resources/` | 环境配置、数据源、命名、存储与运行默认值 | [`application.yml`](../src/main/resources/application.yml) |
| `src/test/` | 契约、规则、持久化、运行时与可选集成测试 | 第 12 章测试地图 |
| `web/` | JavaScript 前端、单元/组件/浏览器测试 | 第 9 章 |
| `scripts/sql/` | 全量 DDL、手工增量迁移、模拟种子 | 第 8、11 章 |
| `config/checkstyle/` | Java 风格规则，包含测试代码检查 | [`checkstyle.xml`](../config/checkstyle/checkstyle.xml) |
| `docs/` | 部署、数据结构、业务口径和流程模板 | [`文档索引`](README.md) |

### 2.2 核心对象的区别

| 对象 | 含义 | 维护注意事项 |
| --- | --- | --- |
| SKILL | 能力或主控的稳定身份 | `name` 为稳定标识；不要用名称承载版本 |
| SKILL Version | 某次正文和资源的不可变版本 | 发布新版本，不 UPDATE 旧正文 |
| Agent | 模型参数、system prompt、SKILL/MCP 绑定配置 | 配置变更主要作用于以后新建任务 |
| MCP Server | 工具服务连接和服务级工具白名单 | 是可执行连接配置；stdio 可启动本地进程 |
| Conversation / Chat Message | 普通对话容器及 user/assistant 消息 | 独立 `chat_*` 表；可通过 task_session_id 关联工作流；没有 SDK checkpoint |
| Session | 用户的一次完整工作流任务 | 保存固定配置快照与当前检查点 |
| Run | Session 的一次执行或恢复；也可独立调试 | 一次 Session 可对应多个 Run |
| Stage Result | 某阶段的一次结果发布 | 是追加记录；同阶段可能因重试有多条 |
| Human Interaction | 一次待人工处理的 SDK 外部工具调用 | 保存 tool call ID、reply ID、request/response |
| Builder Session | 对话式生成 SKILL 的草稿会话 | 与运行 Agent 的 Session 完全不同 |

### 2.3 修改代码时的职责划分

HTTP 层只解析输入、做 Bean Validation 并调用 Service。`service` 负责组合规则、明确事务边界、处理资源状态与冲突。Repository 组合类型化查询结果，Mapper/XML 负责 SQL 和数据库映射。`runtime` 负责 SDK 对象、模型、MCP、状态和平台工具的适配。业务 MCP 按协议工具 → HTTP 数据适配器 → 平台内部数据 API → 业务 Service/Repository 分层，数据库访问集中在平台。

Controller 名称中的 `Query` 是历史命名，例如 `AgentQueryController` 也包含 POST/PUT；不要因名称漏读写接口。新功能应按职责放置，避免复制 Controller 中的 SQL、模型调用或恢复逻辑。

<a id="development"></a>
### 2.4 Java 开发规范

沿用《阿里巴巴 Java 开发手册》的通用约束；本仓库的具体构建规则以 `config/checkstyle/checkstyle.xml` 为准，检查范围包括测试代码。新增代码遵守：

1. 类名 UpperCamelCase，方法/参数/变量 lowerCamelCase，常量大写下划线，包名全小写；不混用拼音和英文，数据库布尔字段不以 is 作为前缀。
2. 新 API 定义明确的请求/响应 DTO，不把数据库存储结构直接暴露为可写请求；现有 Query Repository 直接映射 View 的情况见第 1.1 节。
3. 金额和业务比例用 BigDecimal，集合返回空集合；nullable API 字段遵守现有契约，不因规范化删除 null 字段。
4. 使用参数化日志，不输出密钥；禁止 System.out/printStackTrace，业务工具的普通输出不能污染 stdio MCP 协议。异常分类处理，不吞业务失败。
5. 线程池显式配置 core/max/queue/name/拒绝策略，不使用 Executors 工厂创建无界线程池。
6. 时间按 UTC 落库；API 使用 snake_case、错误正文保持 `{"detail":...}`；公共接口变更提供兼容性测试。
7. 新领域类型保持纯 Java，不依赖 Spring、AgentScope 或数据库框架；SDK 事件/消息/状态在 runtime 边界转换。
8. 保持单 Maven 模块和现有职责包；提交前执行 `mvn clean verify`，Checkstyle 和测试失败均阻止构建。

DDL 和种子导入按目标环境确认执行范围；历史开发库执行记录不等于内网执行依据。数据库约束、版本和迁移规则见第 8、11 章；旧 Alembic 的 `pmg_schema_version` 不作为 Java 迁移标记。

<a id="reuse"></a>
## 3. 通用能力与复用入口

### 3.1 是否有 Agent 交互通用工具类

**有现成的通用能力，但不是一个包办所有功能的 `AgentUtils`。** 它们包括可注入服务、SDK `ToolBase` 实现、工厂、状态编解码器和仓储。新增功能应按下表复用；类名相似不代表使用方式相同。

| 需求 | 复用组件 / 入口 | 已提供什么 | 使用边界 |
| --- | --- | --- | --- |
| 创建 OpenAI 兼容模型 | [`OpenAIModelFactory.create(properties, modelName, temperature, stream)`](../src/main/java/com/agentscope/platform/config/OpenAIModelFactory.java) | 网关、密钥、formatter、模型、温度、stream 统一配置 | 不另写供应商 HTTP 客户端；任务、聊天和 Builder 共用它 |
| 普通对话生命周期 | [`ChatService.create / get / send / prepare / complete`](../src/main/java/com/agentscope/platform/service/ChatService.java) + [`ChatRepository`](../src/main/java/com/agentscope/platform/persistence/repository/ChatRepository.java) | 选模、幂等、行锁、部分回复、失败恢复、关联任务回填 | 不复制消息表和恢复逻辑；get 会进行状态修复和报告回填 |
| 多轮上下文与摘要 | [`ChatContextAssembler.assemble`](../src/main/java/com/agentscope/platform/chat/ChatContextAssembler.java) | 成功历史筛选、分块摘要、上下文组装 | 当前会话范围；字符预算不等于 token 预算 |
| 通用模型调用/流式扩展 | [`ChatModel`](../src/main/java/com/agentscope/platform/chat/ChatModel.java) + [`GeneralChatModel`](../src/main/java/com/agentscope/platform/chat/GeneralChatModel.java) | generate/stream 统一端口，复用模型工厂 | 不提供工具；默认 stream 仅把完整 generate 结果作为一个片段发出，实时流需实现覆盖 |
| 单任务选择模型 | [`ModelCatalogService.catalog / forTask`](../src/main/java/com/agentscope/platform/service/ModelCatalogService.java) | 配置模型清单、选择校验、复制到任务快照 | 不修改 Agent 默认模型 |
| 启动完整业务任务 | [`RuntimeCommandService.createSession`](../src/main/java/com/agentscope/platform/service/RuntimeCommandService.java) | 切换门禁、选模、workflow、快照、事务后调度 | 对外通过 Session API；不要在新 Controller 直接实例化 Harness |
| 失败重试/人工恢复 | 同类 `retrySession / respond` | 行锁、Java 检查点校验、创建恢复 Run、提交后调度 | 不自行更新 Session 状态后重跑模型 |
| 执行模型与工具 | [`AgentScopeRuntime.execute`](../src/main/java/com/agentscope/platform/runtime/AgentScopeRuntime.java) | 固定配置、RuntimeContext、受限 Toolkit、事件转换、结束门禁 | 应由执行协调器调用 |
| 执行认领与线程池 | [`SessionExecutionCoordinator.submit`](../src/main/java/com/agentscope/platform/runtime/SessionExecutionCoordinator.java) | 数据库认领、本机 Session 防重入、心跳、收尾 | 内存锁不能替代数据库认领 |
| 状态序列化 | [`RuntimeStateCodec.emptyEnvelope / encode / decode`](../src/main/java/com/agentscope/platform/runtime/RuntimeStateCodec.java) | runtime/version 标记、SDK 状态、Session/user 身份验证 | 不直接把 SDK JSON 当平台检查点 |
| 事件/阶段/完成落库 | [`RuntimeJournalService`](../src/main/java/com/agentscope/platform/service/RuntimeJournalService.java) | `persistEvents`、`persistStageUpdate`、`persistStageResult`、`finish`、`fail` | 保留行锁、执行有效性校验和事务传播 |
| 固定配置读取 | [`RuntimeConfigurationRepository`](../src/main/java/com/agentscope/platform/persistence/repository/RuntimeConfigurationRepository.java) | 当前 Agent、bindingSnapshot、findPinnedAgent、findPinnedSkills | 续跑读固定快照；不得悄悄换成最新绑定 |
| 只读加载 SKILL | [`SessionPinnedSkillRepository`](../src/main/java/com/agentscope/platform/runtime/SessionPinnedSkillRepository.java) + [`LoadPinnedSkillTool`](../src/main/java/com/agentscope/platform/runtime/LoadPinnedSkillTool.java) | 只读的 Session 固定资源，拒绝越界路径 | SDK 无上下文的读/写仓库方法不提供通用存储能力 |
| 生成本地资源包 | [`SkillPackageMaterializer`](../src/main/java/com/agentscope/platform/runtime/SkillPackageMaterializer.java) | 包 checksum、缓存校验、运行目录、原子落盘 | 不自写 ZIP 解压到任意路径；不把缓存当权威源 |
| workflow 校验/推进 | [`WorkflowManifestValidator`](../src/main/java/com/agentscope/platform/workflow/WorkflowManifestValidator.java) + [`WorkflowGuard`](../src/main/java/com/agentscope/platform/workflow/WorkflowGuard.java) | frontmatter、图、工具/人工/阶段输出退出条件 | 新工作流复用声明；新规则才改 Java |
| 人工交互契约 | [`HumanInteractionContractService`](../src/main/java/com/agentscope/platform/runtime/HumanInteractionContractService.java) | 工具输入 Schema、入库/读取/响应归一化 | 当前只支持客户关系审核；新类型需要代码扩展 |
| 区分空查询与故障 | [`ReviewIssueClassifier`](../src/main/java/com/agentscope/platform/runtime/ReviewIssueClassifier.java) | 将 no-match 类结果识别为数据缺口 | 与前端 `reviewIssues` 一起维护 |
| MCP 连接与测试 | [`McpClientFactory.connect / testConnection`](../src/main/java/com/agentscope/platform/runtime/McpClientFactory.java) | stdio / Streamable HTTP、引用变量、工具筛选、关闭 | 保留 AutoCloseable 生命周期，连接失败也要清理 |
| MCP 参数解析 | [`McpArguments`](../src/main/java/com/agentscope/platform/mcp/McpArguments.java) | 字符串、整数、字符串数组类型验证 | 业务范围校验仍由 Service 实现 |
| MCP Schema 与成功结果 | [`McpToolSchemas`](../src/main/java/com/agentscope/platform/mcp/McpToolSchemas.java) + [`McpToolResultFactory.success`](../src/main/java/com/agentscope/platform/mcp/McpToolResultFactory.java) | 只读工具定义，结构化结果 + JSON 文本 | 工具定义默认为只读，不能直接用于写操作而不改注解/契约 |
| 数据库 JSON | [`JsonColumnMapper`](../src/main/java/com/agentscope/platform/persistence/support/JsonColumnMapper.java) | JSON 字符串转 JSON、数组/对象类型校验、序列化 | JSON 扩展内容用 JsonNode 保留，不能通用地映射为窄 DTO |
| SKILL Markdown | [`SkillMarkdownSupport`](../src/main/java/com/agentscope/platform/skillbuilder/SkillMarkdownSupport.java) | frontmatter 规范化、SHA-256、旧文本资源路径规则 | 规范化保留 workflow 等其他元数据 |
| 附件路径与限额 | [`SkillResourceSupport`](../src/main/java/com/agentscope/platform/skillbuilder/SkillResourceSupport.java) | 安全路径、类型识别、UTF-8、文本/二进制预览 | 新二进制接口复用这一套；旧 JSON 文本规则单独保留 |
| ZIP 导入/导出 | [`SkillArchiveCodec`](../src/main/java/com/agentscope/platform/skillbuilder/SkillArchiveCodec.java) | 两种包布局、条目校验、解包/组包 | 导入处理结构，不直接信任 ZIP 路径 |
| 附件存储 | [`SkillObjectStorage.storeBytes / readBytes`](../src/main/java/com/agentscope/platform/storage/SkillObjectStorage.java) | 内容寻址、bucket、旧 content 兼容、SHA-256 校验 | 不自行生成另一套对象 key 或存明文密钥 |
| 包下载 | [`SkillPackageTransferService`](../src/main/java/com/agentscope/platform/service/SkillPackageTransferService.java) | 草稿/版本包与附件下载 | HTTP 响应交给 `SkillPackageController` |
| 配置/发布/绑定校验 | [`PlatformCommandService`](../src/main/java/com/agentscope/platform/service/PlatformCommandService.java) | workflow、角色、依赖、工具清单、环境引用和冲突 | 新入口也应走相同校验 |
| SKILL 软删除 | [`SkillDeletionService`](../src/main/java/com/agentscope/platform/service/SkillDeletionService.java) | 绑定检查、删除状态、历史保留 | 不直接 DELETE 版本/对象 |

### 3.2 平台内置的 Agent 工具

正常 Session 在 `AgentScopeRuntime.toolkit()` 中显式注册以下四项。它们是**模型可调用的工具**，不是 HTTP 路由。

| 模型工具名 | Java 类 | 关键输入 | 行为 |
| --- | --- | --- | --- |
| `UpdateStage` | `UpdateStageTool` | 必填 `stage_code`、`stage_name`；可选 `status`、`summary` | 根据 `stage_code` 调用 guard；接受后持久化阶段和检查点；当前门禁不以 `stage_name/status/summary` 驱动 |
| `PublishStageResult` | `PublishStageResultTool` | 必填 `stage_code`、`stage_name`、`summary`、`content_markdown`；可选 `status`、`data` | 只能发布当前阶段；记录阶段输出完成标记，并追加阶段结果和检查点 |
| `RequestHumanInput` | `RequestHumanInputTool` | `interaction_type`、`title`、`instruction`、`data`，建议显式传 `schema_version: 1` | `externalTool=true`，由平台暂停并收集人工输入，不在工具 callAsync 中直接等待 |
| `load_skill_through_path` | `LoadPinnedSkillTool` | **camelCase** `skillId`、`path` | 按 SDK skill ID 或稳定 SKILL 名加载固定资源；路径为 `SKILL.md` 或包内相对路径 |

注意：HTTP DTO 使用 snake_case，但自定义 Tool 输入以各工具显式 Schema 为准。例如 `load_skill_through_path` 的参数是 `skillId`，不能写成 `skill_id`。

同步调试 `executeDebug()` 只注册 `GetRuntimeInfo`（[`RuntimeInfoTool`](../src/main/java/com/agentscope/platform/runtime/RuntimeInfoTool.java)）及绑定的 MCP，不注册上面四个工作流工具，也不加载正常 Session 的主控流程。它用于模型/工具连通调试。

### 3.3 复用优先级

先判断需求能否通过新 SKILL/版本和现有 MCP 满足；能满足时，不改运行时。需要新增业务数据能力时，扩展现有 MCP 的 Service/Repository 或注册新的外部 MCP。只有涉及平台控制能力，例如新人工交互类型、执行状态或工具生命周期，才扩展 runtime/service。

统一网关、聊天上下文/摘要、幂等、检查点、恢复、日志、ZIP、路径校验、前端请求、SSE 解析与轮询均已有入口；新功能不应重新实现这些基础机制。需要工具/审核的任务走 RuntimeCommandService，普通问答走 ChatService；不要把工作流工具直接塞入无工具的聊天模型端口。

<a id="runtime"></a>
## 4. Agent 运行与交互调用链

### 4.1 新建任务

```mermaid
sequenceDiagram
    participant UI as Vue任务页
    participant API as SessionQueryController
    participant CMD as RuntimeCommandService
    participant DB as TiDB
    participant CO as SessionExecutionCoordinator
    participant RT as AgentScopeRuntime
    participant LLM as 模型网关与MCP
    UI->>API: POST /api/v1/sessions
    API->>CMD: createSession(request)
    CMD->>CMD: cutover门禁、选模、解析workflow
    CMD->>DB: 保存Session、queued Run、输入、固定快照
    CMD-->>API: AgentSessionView
    Note over CMD,CO: 数据库事务提交后调度
    CMD->>CO: submit(checkpoint)
    CO->>DB: 原子认领queued Run并启动心跳
    CO->>RT: execute(checkpoint)
    RT->>DB: 读取固定版本与资源
    RT->>LLM: 流式模型执行及白名单工具调用
    RT->>DB: 事件、阶段结果、检查点
    RT-->>CO: RuntimeResult
    CO->>DB: 校验当前执行并finish/fail
    UI->>API: GET /api/v1/sessions/{id}轮询
    API-->>UI: 状态、结果、事件或待审核交互
```

具体入口：

1. `SessionQueryController.createSession` 做 DTO 校验。
2. `RuntimeCommandService.createSession` 首先检查 cutover 门禁，再读取当前 Agent；`ModelCatalogService.forTask` 固定本次模型。
3. 取得 orchestrator 正文，解析 workflow；保存空 `WorkflowState`（初始 `current_stage` 可以为 null，由模型调用 `UpdateStage` 进入 initial）。
4. `SessionCommandRepository.insertSession` 保存 Session、首次 Run、用户消息、Agent/SKILL/MCP 快照、Java envelope。
5. 事务提交后的 `afterCommit` 调用执行协调器，避免 worker 读到未提交记录。
6. worker 用固定配置构建 RuntimeContext、Toolkit 和受限 Harness；模型事件经适配后持久化。
7. 达到终态后写成功结果；外部工具暂停后写 `waiting_human`；失败时写错误和可恢复状态。

POST 成功返回 **201**，意味着任务已创建；响应可能处于运行中，不能把 201 当作模型成功。创建后用返回的 `id` 查询最终状态。

### 4.2 Session / Run / Interaction 状态

| 对象 | 常见状态与流转 | 用户/维护动作 |
| --- | --- | --- |
| Session | `running → succeeded / failed / waiting_human` | 成功查看结果；失败检查错误后 retry；等待人工则 respond |
| Session 恢复 | `failed → running`；`waiting_human → running` | 每次恢复创建新的 Run |
| Run | `queued → running → succeeded / failed / waiting_human` | 首次、重试、人工续跑记录分开保存 |
| Interaction | `pending → completed` | 仅待处理交互可响应；重复处理返回 409；响应时间字段为 responded_at |
| 人工续跑失败 | 新 Run 失败；Session 恢复 `waiting_human`，原交互重新 `pending` | 修复依赖或调整审核后再次提交；不要直接消费掉检查点 |

运行状态与 SKILL 的 `draft/published/deleted`、MCP 的 `active` 等配置状态不是同一套枚举。

### 4.3 人工确认链

1. 模型调用 `RequestHumanInput`，SDK 产生 `RequireExternalExecutionEvent`。
2. `AgentScopeRuntime.stream` 提取外部 tool call；`HumanInteractionContractService.normalizeForPersistence` 归一化请求并生成 `response_schema`。
3. `RuntimeJournalService.finish` 保存 SDK 状态、workflow 状态、当前阶段，以及 `jng_human_interaction`；Session 进入 `waiting_human`。
4. 前端从 Session 的 `pending_interaction.request_json` 渲染审核界面，提交 `{"response": {...}}`。
5. `RuntimeCommandService.respond` 在事务中锁 Session 和 Interaction，检查所属关系、`pending`、`waiting_human` 及 Java 检查点。
6. 服务端归一化并校验响应。非法响应返回 422，事务不会消费交互；重复提交返回 409。
7. 普通确认记录 workflow 完成人工类型；`action=retry` 不记为确认，并生成 `control.type=retry_stage` 提示当前阶段重试工具。
8. `consumeInteraction` 保存响应与新 Run。提交后调度；runtime 将响应转换为原 tool call ID 对应的 `ToolResultBlock`，继续固定会话。
9. 新执行异常/失败时，journal 恢复响应前的人工检查点，重新开放原交互。

当前工具事件处理中选取第一个外部 tool call，不应假定平台已支持同一轮多个并行人工表单。需要这类功能时必须扩展事件、检查点与交互模型并测试。

### 4.4 失败重试与检查点

`POST /sessions/{id}/retry` 仅接受 `failed`；必须有 `state_json`、`workflow_spec_json`、`workflow_state_json`，且 runtime/version 正确。已在 terminal 阶段的 workflow 不能通过该接口继续。

恢复使用 Session 的固定配置，不重新选择模型或绑定。新输入是“继续当前阶段”的控制提示，并不等于从原始输入无状态地重新开始。已成功的外部读取、阶段发布可能在后续执行中重复，新增写操作工具必须自行设计幂等性和业务事务，不能依赖 Session retry 自动实现恰好一次业务写入。

### 4.5 防重入、租约与事件

- `claimExecution` 在数据库将符合条件的 `queued` Run 认领为 `running`；同机另有 `activeSessions` 防重入。
- 心跳间隔为 `max(1, min(30, leaseSeconds / 3))` 秒；默认租约 900 秒、心跳 30 秒。
- 阶段、事件、心跳和 finish/fail 检查当前执行；过期 worker 不能覆盖后续执行状态。保留 `StaleRuntimeExecutionException` 相关保护。
- 运行线程池默认 4 workers、32 队列、AbortPolicy；队列满会写失败并抛异常。由于业务事务已经提交，HTTP 报错时记录可能已创建，先查列表再决定是否重新创建。
- `RuntimeRecoveryService` 只在 `ApplicationReadyEvent` 启动扫描过期 Java `running` Session/Run 并标失败；不是周期巡检，也不自动重新调度。
- SDK 流事件按最多 100 条或 300 ms 批量落库；相邻正文 delta 可合并。保留模型调用、文本、工具调用/结果、外部交互及 final 事件，排除私有推理内容。
- `WORKFLOW_GUARD_CONTINUATION` 是额外纠偏记录；未进入终态时最多追加 2 次提示继续，仍未达终态则 `failed`。
- `FINAL_MESSAGE` 事件是模型产生的候选输出；任务能否交付以 Session 状态和 `output_text` 为准。不能只看到该事件就认定 workflow 成功。

<a id="chat"></a>
### 4.6 普通聊天、SSE 与 @ 智能体调用链

主要入口：[`ChatController`](../src/main/java/com/agentscope/platform/api/ChatController.java) → `ChatService` → `ChatRepository`。每轮先执行 `prepare`，再执行 `complete`；同步接口由 `send` 串起二者，流式接口在返回响应前 prepare，再通过 MVC 异步响应执行 complete。

```mermaid
sequenceDiagram
    participant UI as ChatView
    participant API as ChatController
    participant SVC as ChatService
    participant DB as TiDB
    participant MODEL as ChatContextAssembler与ChatModel
    participant TASK as RuntimeCommandService
    UI->>API: POST /conversations 创建对话
    API->>SVC: create(model_name)
    SVC->>DB: 保存Conversation
    UI->>API: POST /conversations/{id}/messages/stream
    API->>SVC: prepare(id,request)
    SVC->>DB: 回填报告、锁对话、检查幂等、预占本轮
    alt 本轮agent_id为空
        API-->>UI: accepted（消息已保存）
        API->>SVC: complete(turn,onDelta)
        SVC->>MODEL: 组装历史/必要时摘要，再生成回复
        MODEL-->>SVC: 文本增量
        SVC->>DB: 首段及后续部分正文短事务落库
        API-->>UI: delta（追加正文）
        SVC->>DB: 完成/失败，释放本轮占用
        API-->>UI: complete（最终ConversationView）
    else 本轮agent_id非空
        SVC->>TASK: createSession（沿用门禁/快照/调度）
        SVC->>DB: 保存task_session_id，释放聊天占用
        API-->>UI: accepted及complete（包含任务卡片）
        UI->>API: GET /conversations/{id}轮询任务
        SVC->>DB: 更新任务占位/最终报告，必要时失效旧摘要
        API-->>UI: ConversationView及嵌套task
    end
```

**普通对话的事务边界**：prepare 先 get 核对历史任务结果，再在短事务内锁定 Conversation、校验 request_id、保存 pending 用户消息和 active_request_id/active_since。模型推理及历史摘要在 `chatRuntimeExecutor` 上执行，期间不持有整个推理周期的数据库事务；部分正文和最终结果各自短事务落库。并发请求仍须经过行锁，不能仅用前端“生成中”按钮防重入。

**@ 分支的边界**：服务端只检查请求中非空 agent_id，不解析正文里的 @ 字符。前端从候选列表选中智能体后传 ID；邮箱、未选择的 @ 文本不会启动任务。createSession 在聊天预占事务内创建工作流任务，提交后沿原协调器调度；随后保存 assistant 占位及 task_session_id。此时聊天消息可为 succeeded、Conversation 可为 idle，而嵌套 task 仍为 running/waiting_human/failed。下一轮可以普通问答，不能把“消息发送成功”当成“分析成功”。工作流调用门禁失败时预占事务回滚。

**任务回填**：get 读取关联的 AgentSessionView，将运行中、待人审、失败转换为占位说明。成功任务优先采用最后一条非空 `stage_code=report_generation` 的 content_markdown，缺少该阶段则使用 output_text（为 null 时用默认完成提示）。这是当前按阶段名约定的实现；新主控使用其他报告编码时要保证 output_text 可交付，或扩展报告选择规则。任务卡片的人审/重试调用原 Session 接口，不能对工作流失败使用聊天消息重试。

### 4.7 聊天状态、幂等与恢复

| 场景 | 代码行为 | 调用方应做什么 |
| --- | --- | --- |
| 首次普通流式消息 | user 为 pending；首段生成后插入 pending assistant；成功后两者 succeeded，释放 active 字段 | 接收 accepted/delta/complete；以最终消息 status 判断结果；同步接口在最终完成时保存 assistant |
| 同 UUID、同正文/agent/实际模型，原消息 pending 或 succeeded | 返回当前对话，不重复调用模型或创建任务 | 可用于网络不确定后的安全重发；不会续传缺失的历史 delta |
| 同 UUID 但正文、agent 或实际模型改变 | 409 | 为新消息生成新 UUID |
| 同对话已有普通回复生成，发送另一 UUID | 409 | 等待或读取详情；不能并行改同一对话上下文 |
| 本轮模型异常、空文本、队列拒绝或总等待超时 | 将本轮标 failed，释放占用；保存已收到的部分正文 | 刷新确认；最后失败轮可按原 UUID、正文、agent、模型重试 |
| 原失败消息之后已有其他 request_id 的消息 | 原 UUID 重试 409 | 作为新消息发送，保持历史次序 |
| 浏览器断开、切页、刷新或 abort | 停止写 SSE；服务端继续生成和保存 | GET 读取已保存状态；没有取消生成 API |
| 进程退出留下 active_request_id | 详情读取/下一次 prepare 在 active_since 超过 5 分钟后标 failed | 不存在聊天启动恢复扫描或后台自动重跑；只读列表不会触发过期处理 |

重试普通失败轮会清空旧 assistant 的部分正文并重新生成，不是从断点续写。失败/待生成消息不会作为下一轮普通聊天的历史；工作流占位消息可为 succeeded，因此模型可能看到“任务进行中/失败”的参考说明，应明确其状态。

每次生成保留预占时的 active_request_id 和 active_since；ChatService 保存片段/收尾前检查二者仍一致。旧生成过期后不能覆盖新轮结果。这个五分钟占用与工作流的 900 秒租约/心跳是两套机制，聊天没有周期续租。GET 详情会锁行、修复过期占用及回填报告，是有写入副作用的读取，不适合在普通只读副本执行。

### 4.8 上下文、模型与并发容量

`ChatContextAssembler` 只读当前 Conversation 的历史：保留 summary_through 之后的 succeeded、非空消息，按 sequence_no 顺序组装 system、摘要参考、user/assistant 历史和本轮输入。摘要与报告被提示为参考资料；普通模型不携带工具列表，也不会自动创建 Agent。会话记忆由数据库维护，与 Harness 的 memory 开关无关。

| 限制/行为 | 当前实现 | 维护含义 |
| --- | --- | --- |
| 单条用户输入 | 最多 12000 字符 | DTO 和前端 maxlength；这是字符上限 |
| 普通历史预算 | 最近正文长度 + 每条 64 字符开销 + 摘要 ≤ 16000 | 不包括 system、本轮输入和输出；不是模型 token/context-window 的精确限制 |
| 历史压缩 | 超预算时从最旧消息开始，每 8000 字符分块调用同一选定模型 | 每块均带已有摘要；可能多次推理，费用/延迟计入本轮 |
| 摘要长度 | 提示最多 1500 字，代码截到最多 4000 字符 | 事实摘要可能丢细节；完整消息仍在数据库 |
| @ 任务输入 | 当前任务 + 已有摘要 + 最近成功历史约 16000 字符 | 过长片段截取并提示；摘要及提示额外增加长度；不复制 SDK 工具状态 |
| 普通模型 | GeneralChatModel，温度 0.5，generate 非流式/stream 流式，无工具 | Agent 配置温度不控制普通对话；摘要也走该适配器 |
| 单次模型请求 | Reactor 90 秒无响应事件超时；blockLast 最多 100 秒 | 无响应事件超时不是整轮超时；摘要请求也受这些限制 |
| 整轮生成 | 提交 FutureTask 后最多等待 180 秒，含队列等待、摘要及最终生成 | 超时取消 FutureTask 并落失败；外部服务实际中止能力取决于 SDK |
| 流式部分正文持久化 | 首个片段立即保存，之后片段到来时距上次至少 750 ms 再保存；结束保存完整文本 | 不是每 token 写入，也不是后台每 750 ms 强制刷新；异常保存已收内容；同步 generate 不走片段保存 |
| HTTP SSE | MVC 和前端总等待均为 210 秒 | 网关须允许流式输出和更长连接，见第 11.5 节 |

完成本轮时才保存新摘要及 summary_through。关联任务在被摘要后才产生完整报告时，回填清空覆盖该消息的摘要，后续重新压缩；模型生成期间任务内容变动，收尾也丢弃本轮旧摘要。当前不会因此重新生成已经发出的答复，要求使用最新报告时应在任务成功后追问。

`agentRuntimeExecutor`、`chatRuntimeExecutor` 和 `chatHttpExecutor` 是三个独立有限线程池，均使用 PLATFORM_RUNTIME_WORKERS（默认 4）和 PLATFORM_RUNTIME_QUEUE_CAPACITY（默认 32）、AbortPolicy；不能理解为三者共用 4 个 worker/32 个排队槽。前两者在 RuntimeExecutorConfiguration，第三个在 ChatWebConfiguration。MVC 异步 executor/210 秒配置是全局异步支持配置，今后其他 StreamingResponseBody 也受影响。同步聊天的 HTTP 等待占用请求线程，SSE 等待占用 chat-http 线程；模型在 chat-runtime 线程执行。容量规划应同时核对线程、HTTP 连接、数据库连接、模型网关并发和摘要次数，没有新增专用聊天环境变量。

<a id="workflow"></a>
## 5. SKILL 与工作流开发

### 5.1 两种 SKILL 角色

`orchestrator` 是主控：定义阶段、调用能力顺序、人工节点和交付格式。一个 Agent 必须绑定恰好一个主控版本。

`capability` 是能力：定义可复用分析方法、输入输出、证据规则和资源。Agent 可以绑定多个能力，但同一个 SKILL 只能绑定一个版本。

主控正文被加入 system prompt；能力清单被列出供模型调用 `load_skill_through_path` 加载。能力 SKILL 不是 Java 工具，也不是独立 worker。SKILL 的 MCP 依赖通过发布/绑定请求和数据库配置保存，Markdown 中仅“提到工具”不会自动完成 MCP 注册和授权。

### 5.2 最小主控模板

以下是**扩展模板**，不是当前银行流程。可作为新增非业务写入流程的起点：

```markdown
---
name: delivery-demo-orchestrator
description: "分析输入并输出结果的最小主控示例"
skill_type: orchestrator
workflow:
  version: 1
  initial: analysis
  stages:
    analysis:
      next: [done]
      exit_requires:
        tools: []
        human_interactions: []
        stage_output: true
    done:
      terminal: true
---

先调用 UpdateStage 进入 analysis。
完成输入分析后调用 PublishStageResult，stage_code 为 analysis，包含完整正文。
阶段发布成功后调用 UpdateStage 进入 done，最后输出交付文本。
```

如需业务工具，将实际工具名写入该阶段 `exit_requires.tools`，同时给 Agent 配好 MCP。客户关系审核可声明 `human_interactions: [customer_relation_confirmation]`，并按第 7.4 节调用平台工具。

### 5.3 解析和执行约束

`UpdateStage` 是注册给模型调用的 Java ToolBase（UpdateStageTool），不是 HTTP 接口，也不是 YAML 自动运行的指令。主控正文告诉模型何时调用；工具收到 stage_code 后让 WorkflowGuard 判断是否允许，允许才通过 journal 保存新阶段和检查点。正文只是行为指引，Java 门禁才决定能否推进。

“解析”发生在发布主控及新建任务时：把 YAML 转成阶段图并校验结构。“执行”发生在任务运行时：例如当前 analysis 要求工具 query 成功、人工审核完成、阶段正文已发布；模型先调用这些能力，再调用 UpdateStage(done)。缺一项 guard 就拒绝跳转；模型应补齐要求后再调用。没有 exit_requires.tools 时平台不强制调用查询，但仍按 stage_output 等已声明条件判断。进入 terminal 后才允许正常完成任务。普通聊天没有主控 YAML，因此不使用这套门禁。

`WorkflowManifestValidator` 的 workflow 字段仅支持 `version`、`initial`、`stages`；每个阶段仅支持 `next`、`terminal`、`exit_requires`；退出条件仅支持 `tools`、`human_interactions`、`stage_output`。未知字段、重复 YAML key、非法类型会被拒绝。

阶段编码须匹配 `[a-z][a-z0-9_]{0,127}`。initial 必须存在；至少一个 terminal；terminal 不能有 next；非 terminal 必须有 next；所有 next 指向已定义阶段；所有阶段必须从 initial 可达。版本须为大于等于 1 的整数。

当前校验并未保证每条路径最终一定能到 terminal，允许的循环仍可能耗尽 `max_iterations`。复杂流程应增加专用规则测试，并核对从每个可达阶段到终态的业务路径。

`WorkflowGuard` 执行规则：

- 尚未开始时只允许进入 initial；同一阶段重复 `UpdateStage` 可接受。
- 跨阶段只能走 current.next；离开当前阶段前核对成功工具结果、完成人工类型、阶段结果。
- 进入阶段时记录 SDK context 下标；之前阶段的成功工具不能满足新阶段工具要求。
- `mcp__服务__工具` 的成功结果也按尾部原始工具名识别，可在 manifest 中写 `get_related_companies` 等名字。
- 同名工具跨 MCP 可能在门禁上无法区分来源，新增工具应避免含义冲突；需按服务精确区分时要扩展 guard。
- 工具“成功”指 SDK `ToolResultState.SUCCESS`；业务返回 no-match 仍是成功查询，不自动证明数据齐全或无风险。
- 当前 `canFinish()` 只判断已进入 terminal，不再检查 terminal 自身的 exit_requires。必须交付的输出和审核宜放在进入终态前的非 terminal 阶段。
- 已完成的人工作业类型和 stage output 标记存于整个 workflow state；循环重进同阶段时这些标记不会自动清空。若每轮必须重新审核/发布，需设计新的状态规则，不可只复用相同编码期待重新强制。

### 5.4 版本与发布方法

1. 不带附件的简单 SKILL 可用 `POST /skills` 创建；之后用 `POST /skills/{id}/versions` 追加版本。
2. 带资源的 SKILL 优先使用 Builder 或 ZIP 接口，沿用校验、对象引用和资源快照。
3. 已发布主控必须通过 workflow 校验；草稿不代表可执行或已绑定。
4. Agent 绑定使用**版本 UUID**，不是 `version_no`，也不是 SKILL UUID。
5. 更新版本后显式修改目标 Agent 绑定；已有 Session 不自动升级。
6. 验证新 Session 通过后保留原版本与配置，用于回退新任务的绑定。

现有银行主控参考 [`v6`](skills/opinion-risk-investigation-v6.md)、[`v5`](skills/opinion-risk-investigation-v5.md)。现存文档对原开发库记录的“已发布/绑定”不代表交付目标状态，文件也不会自动导入。五项能力 `event-understanding`、`customer-entity-resolution`、`risk-propagation`、`risk-rating`、`report-generation` 的完整包并未全部存在 docs 中，交付必须从平台导出或随配置/资源迁移补齐。

### 5.5 Builder 的独立链路

`SkillBuilderCommandService → SkillBuilderGenerator → AgentScopeSkillBuilderGenerator → OpenAIModelFactory`，直接调用模型生成 JSON 草稿，不使用业务 Harness/MCP。生成器带入最近最多 20 条对话，使用环境默认模型、温度 0.2、非流式设置，校验建议名称、描述、类型、readiness 和 Markdown。

模型生成不是发布；发布仍需工作流、MCP、资源校验。ZIP 导入可直接产生草稿而不调用模型；已发布 Builder Session 只读。Builder Service 当前在事务内调用模型，新增操作时需评估长事务/行锁和超时，避免并发修改同一草稿。

同名 SKILL 在前端发布时会走新版本入口，不覆盖历史正文；指定新版本包的 name 与类型必须匹配原 SKILL。界面自动选择发布入口，不代表普通 `POST /skills` 允许同名创建（该接口仍返回 409）。

<a id="mcp"></a>
## 6. MCP 能力、连接及扩展

### 6.1 当前三个内置服务与十项业务工具

三个服务均为只读 Java MCP，默认由一个常驻 MCP 进程通过三个独立 Streamable HTTP endpoint 提供。
平台和 MCP 分别使用平台 JAR 与 `-mcp.jar`；旧平台 JAR 的 stdio mode 保留用于历史任务快照。
HTTP `/customer-relations` 是前端列表接口，不等同于 MCP 的工具协议入口。
构建、启动、已有注册切换和回退见 [`双服务部署`](MCP_HTTP_DEPLOYMENT.md)。

| 服务 | 工具 | 必填参数 | 可选参数/约束 |
| --- | --- | --- | --- |
| `customer-relations` | `search_customers` | `keyword` | `limit` 默认 20，业务范围 1–50 |
| 同上 | `get_related_companies` | `customer` | `max_depth` 默认 2，范围 1–3；`relation_types` |
| 同上 | `get_relation_path` | `source_customer`、`target_customer` | `max_depth` 默认 3，范围 1–4 |
| `business-fund-relations` | `search_business_entities` | `keyword` | `limit` 默认 20，范围 1–50 |
| 同上 | `get_business_partners` | `customer` | `role=upstream/downstream/either`，默认 either；`relation_types` |
| 同上 | `get_fund_flows` | `customer` | `direction=inflow/outflow/either`，默认 either；`relation_types` |
| 同上 | `get_business_relation_path` | `source_customer`、`target_customer` | `max_depth` 默认 3，范围 1–4 |
| `risk-exposures` | `get_customer_exposures` | `customer` | `role=owner/counterparty/either`，默认 either；`exposure_types` |
| 同上 | `aggregate_risk_exposure` | `customers` 字符串数组 | 按日期/币种分组；混合快照不能给一个跨期总额 |
| 同上 | `screen_bank_credit_customers` | `bank_code`、`customer_codes`、`as_of_date` | 企业精确编码最多 500，单编码不超过 64 字符；日期 `YYYY-MM-DD` |

关系搜索的 limit 和遍历深度当前由 Service 截断到有效范围，而非对每个超范围值都抛参数错误；`McpArguments` 负责拒绝小数整数、错误类型等输入。新增工具应明确采用拒绝还是截断，不能仅在描述中写范围便认为 Schema 已强制校验。

工商查询读 `bsg_corporate_relation`；业务/资金查询读 `bsg_business_fund_relation`；普通敞口读 `bsg_customer_exposure`；授信筛查读银行客户、批次和 facility 三张表。不能用工商股权路径代替上下游/资金业务关系，也不能用是否存在到银行的股权路径判定我行客户。

平台业务 Service 包含范围、关系遍历、方向和结果口径，SQL 在 XML Mapper 中维护，Repository 组合类型化查询结果；MCP Server 只负责 Schema、参数解析和 HTTP 数据适配。
平台 `/internal/v1/data/*` 提供十项只读查询及 health，始终要求独立服务凭据。
MCP 上下文不加载 DataSource/Repository/业务 Service，常驻运行包排除 MyBatis-Plus/MyBatis/JDBC/连接池/MySQL driver。
工具名称、输入输出和模拟提示保持一致；上游失败返回 `isError=true`，不伪装为业务空结果。授信身份、批次和金额细节见 [`授信筛查口径`](BANK_PUBLIC_OPINION_SCREENING.md)。

两个关系域通过稳定主体编码连接。名称搜索只寻找候选，不能据此自动确认银行客户；上游/下游随查询主体变化，结果应保留商品/服务方向、资金方向、来源日期和证据。同业关系不能证明交易、股权或传导，模拟关系在人工确认后仍是模拟。前端 `GET /api/v1/customer-relations` 的展示来源是两张现用关系表，旧混合表 `bsg_customer_relation` 已退役。

历史注册约定使用 `customer_relations`、`business_fund_relations`、`risk_exposures` 作为 name；同步 SQL 明确创建 `business_fund_relations`，其他已有记录以目标查询结果为准。启动 mode 使用连字符。注册 name 会影响 SDK 完整工具名；第 6.2 节的连字符名称是新注册示例，迁移已有配置时应保留原 name/ID，避免重复注册或改变工具命名空间。

### 6.2 HTTP 注册与历史 stdio 示例

新部署先配置匹配的 `PLATFORM_DATA_API_TOKEN` / `MCP_PLATFORM_DATA_TOKEN`，
再启动 `bash scripts/start_platform.sh`（默认 8000）和 `bash scripts/start_mcp.sh`（默认 8001）。
三个 MCP URL 为 `/mcp/customer-relations`、`/mcp/business-fund-relations`、`/mcp/risk-exposures`。
已有注册使用 `python3 scripts/configure_http_mcps.py` 预览，`--apply` 应用并测试；保持原 UUID、name、
工具白名单及 Agent/SKILL 绑定，不覆盖历史快照。MCP 使用独立 `.env.mcp.local` 平台地址和服务凭据配置，不配置数据库。
远端服务配置 Bearer 凭据时用 `--authorization-env INTRANET_MCP_AUTHORIZATION` 保存 header 变量引用。
详情及回退见 [双服务部署](MCP_HTTP_DEPLOYMENT.md)。

下面是保留的 stdio 兼容命令格式；已登记的历史 TIDB 变量引用由内置工厂忽略，
新 stdio 注册无需数据库变量引用，内置工厂自动注入 HTTP 地址和服务凭据：

以下请求可通过 `POST /api/v1/mcp-servers` 注册工商服务；值是模板，按内网部署路径与密钥变量名调整。

```json
{
  "name": "customer-relations",
  "display_name": "工商关系",
  "description": "工商股权和控制关系只读查询",
  "transport": "stdio",
  "command": "{java}",
  "args_json": ["-jar", "{application_jar}", "--platform.mcp-server=customer-relations"],
  "cwd": "{application_root}",
  "env_refs_json": {},
  "header_env_refs_json": {},
  "tool_allowlist_json": ["search_customers", "get_related_companies", "get_relation_path"],
  "execution_timeout": 30,
  "status": "active"
}
```

其他两个服务替换 name、display_name、启动 mode 和工具清单。返回 MCP UUID 后，发布 SKILL 声明依赖并将服务绑定 Agent，最后调用 `POST /mcp-servers/{id}/test` 验证工具。

`env_refs_json` 左侧是子进程目标变量名，右侧是 Spring Environment 中读取的变量名，**不是密钥值**。HTTP `header_env_refs_json` 同样为 header 名 → 变量名，例如 `{"Authorization":"INTRANET_MCP_AUTHORIZATION"}`；变量值应包含服务所要求的完整 header 值。

### 6.3 连接边界和容易误解的细节

- 客户端支持 `stdio` 和 `http`；`http` 使用 Streamable HTTP，不能假定旧 SSE MCP URL 自动兼容。
- 内置三个业务 Server 的 HTTP 入口只在独立 `McpApplication` 中加载；平台 API 端口不提供 MCP 协议。
- 每次执行创建独立 Client，共享常驻 MCP 进程；人工等待后关闭 Client，恢复时新建协议会话。
- HTTP 使用 SDK 有状态会话，当前部署单实例；扩成多副本前必须设计会话路由或共享协议状态。
- `{java}` 使用当前 JVM 的 `java.home/bin/java`；`{application_jar}` 基于配置 root 解析；`{application_root}` 替换为绝对路径。
- `{python}` 会显式拒绝；`{project_root}` 没有替换实现。旧注册记录必须核对，不能原样导入。
- **`cwd` 虽可保存和进入快照，当前 `McpClientFactory.build` 没有把它设置给 stdio 子进程。** 从部署配置所在工作目录启动 Java；内置 mode 的工厂会注入平台数据 API 配置。只改 root 不能保证直接启动时找到 `.env.mcp.local`。
- 工具实际暴露由服务白名单和 Agent 绑定清单构成，当前配置读取按其交集/回退规则计算。白名单为空时工厂不会调用 `enableTools`，连接测试也会返回全部工具；不要把空列表理解为禁止所有工具。
- 新 Session 会固定命令、地址、参数、工具清单、超时和变量**引用名**；真实变量值仍在每次连接时解析。密钥可以轮换，模型 base URL 也来自当前进程配置，并非完整业务执行环境都被冻结。
- 修改/停用当前 MCP 注册不等于撤销历史 Session 的完整 MCP 快照。旧快照可能继续调用原连接；撤销需结合凭据、服务访问控制和 Session 管理方案。
- `ConnectedMcps` 应放在 try-with-resources；连接中途失败也按逆序关闭已建客户端。不要把客户端泄漏到无生命周期的静态 Map。
- stdio stdout 专用于 MCP JSON-RPC。`McpServerLauncher` 将普通输出重定向 stderr 并关闭 banner；新增日志不得破坏协议输出。
- 注册/测试 stdio 本质上允许启动程序；环境变量引用校验不等于可执行文件白名单或子进程密钥隔离，这两项仍需生产接入实现。

### 6.4 新增工具的最小改动范围

同一数据域的新工具：在平台 Service 新增业务方法、Repository 新增参数化查询，增加内部数据接口和查询接口契约，
在 `PlatformDataClient` 增加 HTTP 适配、MCP Server 的 `tools()` 添加 specification，复用 `McpToolSchemas`、`McpArguments`、`McpToolResultFactory`。再更新服务白名单、SKILL 依赖、Agent 绑定，并创建新 Session 验证。

独立新服务：HTTP 在 `com.agentscope.mcp.McpHttpConfiguration` 注册独立 endpoint；兼容 stdio 时另建 `mcp/<业务域>/`，在 `McpBusinessConfiguration` 导入 bean，在 `McpServerLauncher` 增加 mode 校验与启动分支；用同一 JAR 注册。仅新增 `@Component` 类并不会自动成为 stdio 服务。

已有内网远程 MCP：直接注册 HTTP 连接与 header 引用，再绑定 SKILL/Agent；不必新增一套 HTTP MCP 客户端。验证工具 Schema、授权和超时兼容性。

统一主体主表和尽调证据表属于后续建模建议，当前没有 `bsg_entity` 或 `bsg_due_diligence_evidence` 实现。增加这些表前需独立设计主体消歧、证据引用、唯一键与迁移，不能把它们视为现用表。

<a id="api"></a>
## 7. HTTP 接口与请求契约

### 7.1 通用规则

- API 前缀 `/api/v1`；普通请求/响应 `application/json`，聊天 stream 请求仍为 JSON，响应为 `text/event-stream`。
- 全局 Jackson `SNAKE_CASE`；API 返回保留 nullable 字段；列表通常为直接数组，无统一 `{data,code}` envelope。
- Controller 请求定义在 `dto/`，响应以 View record 为准。禁止前端和新增客户端自行把字段改为 camelCase。
- 资源 ID 通常是 UUID；路由参数中的 `versionId` 是版本 UUID，不是整数版本号。
- 更新 Agent/MCP 采用 PUT 全量配置，不是 PATCH；省略数组字段会按 DTO 默认空列表解释，可能移除绑定。编辑页面应先读完整数据再提交。
- 当前列表 API 没有通用分页协议；不能传 `page/size` 就期待分页。Session、Conversation 列表分别只返回最近 100 个。
- 时间字段为没有时区后缀的 `LocalDateTime`，仓库约定按 UTC；前端 `formatTime` 对无时区串补 `Z`。部署必须核对 DB/JVM 时间策略，不应把服务器当地时区默认为正确。

| 状态码 | 已定义情况 | 响应说明 |
| --- | --- | --- |
| 200 | 查询/更新/响应/发布/连接测试成功 | View、数组或文件；不代表所有业务异步操作已结束 |
| 201 | 创建资源、Session/Run、版本、导入/上传 | 对应返回类型，见下表 |
| 204 | 删除 SKILL/版本/草稿附件 | 无正文 |
| 404 | 资源不存在或不属于路由指定对象 | `{"detail":"..."}` |
| 409 | 名称冲突、状态冲突、重复响应、绑定占用、cutover 阻断 | `detail` 可为字符串或对象 |
| 422 | Bean Validation、请求正文、workflow、绑定、人工响应、MCP 测试失败 | `detail` 可为字符串、对象或错误数组 |
| 413 | multipart / 文件 / 包内容超限 | detail 说明限额 |
| 503 | 数据访问异常；部分存储不可用 | 具体消息依异常处理路径 |

统一错误对象为 `{"detail": ...}`。`ApiExceptionHandler` 没有把所有 RuntimeException 统一映射为业务错误；新增异常须明确选择 `ApiRequestException` 或增加专用映射，不能假定任意异常都有一致 422/503 正文。

### 7.2 完整路由清单

以下路径均相对于 `/api/v1`。源码依据 `api/*Controller.java`，包含根 README 未逐项列出的导入、下载、删除与模型接口。

| 方法 | 路径 | 输入 | 成功返回 |
| --- | --- | --- | --- |
| GET | `/health` | 无 | 200 HealthResponse；检查数据库并返回模型配置标记 |
| GET | `/models` | 无 | 200 `{default_model, models}`，不远程发现模型 |
| GET | `/cutover/readiness` | 无 | 200 CutoverReadinessView，模式/证据/计数/阻断项 |
| POST | `/conversations` | CreateConversationRequest，允许 `{}` | 201 ConversationView，创建空对话 |
| GET | `/conversations` | 无 | 200 最近更新的 100 个 ConversationView，messages 为空列表 |
| GET | `/conversations/agent-options` | 无 | 200 聊天专用主智能体选项，包含 `id/name/description` |
| GET | `/conversations/{id}` | 无 | 200 ConversationView，全部消息及关联 task；会修复过期/回填结果 |
| POST | `/conversations/{id}/messages` | ChatMessageRequest | 200 ConversationView；普通聊天等待完成，@ 分支创建异步任务 |
| POST | `/conversations/{id}/messages/stream` | 同上，Accept: text/event-stream | 200 SSE：accepted、delta、complete、error |
| GET | `/skills` | 无 | 200 SkillView[] |
| GET | `/skills/{skillId}` | 无 | 200 SkillView |
| POST | `/skills` | SkillCreateRequest | 201 SkillView |
| POST | `/skills/{skillId}/versions` | SkillVersionCreateRequest | 201 SkillVersionView |
| DELETE | `/skills/{skillId}` | 无 | 204；绑定占用 409 |
| DELETE | `/skills/{skillId}/versions/{versionId}` | 无 | 204；绑定占用 409 |
| GET | `/agents` | 无 | 200 AgentView[] |
| GET | `/agents/{agentId}` | 无 | 200 AgentView |
| POST | `/agents` | AgentCreateRequest | 201 AgentView |
| PUT | `/agents/{agentId}` | AgentUpdateRequest | 200 AgentView |
| PUT | `/agents/{agentId}/skills` | AgentBindingUpdateRequest，含 MCP 绑定 | 200 AgentView |
| GET | `/mcp-servers` | 无 | 200 McpServerView[] |
| POST | `/mcp-servers` | McpServerInput | 201 McpServerView |
| PUT | `/mcp-servers/{serverId}` | McpServerInput | 200 McpServerView |
| POST | `/mcp-servers/{serverId}/test` | 无 | 200 `{status,server,tools:[{name,description}]}` |
| GET | `/runs` | 无 | 200 RunView[] |
| POST | `/runs` | RunCreateRequest，同步调试 | 201 RunView，检查其中 status/error_message |
| GET | `/sessions` | 无 | 200 最近 100 个 AgentSessionView，events 为空列表 |
| GET | `/sessions/{sessionId}` | 无 | 200 AgentSessionView，包含最新 Run 的 events |
| POST | `/sessions` | SessionCreateRequest | 201 AgentSessionView，异步 |
| POST | `/sessions/{sessionId}/retry` | 无 | 200 AgentSessionView，异步恢复 |
| POST | `/sessions/{sessionId}/interactions/{interactionId}/respond` | HumanInteractionResponse | 200 AgentSessionView，异步续跑 |
| GET | `/customer-relations` | 可选 query `keyword`，最多 100 字符 | 200 CustomerRelationView[] |
| GET | `/skill-builder/sessions` | 无 | 200 SkillBuilderSessionView[] |
| GET | `/skill-builder/sessions/{sessionId}` | 无 | 200 SkillBuilderSessionView |
| POST | `/skill-builder/sessions` | `{initial_message}` | 201 SkillBuilderSessionView；同步调用生成器 |
| POST | `/skill-builder/sessions/{sessionId}/messages` | `{content}` | 200 SkillBuilderSessionView；同步生成 |
| PUT | `/skill-builder/sessions/{sessionId}/draft` | SkillBuilderDraftRequest | 200 SkillBuilderSessionView |
| POST | `/skill-builder/sessions/{sessionId}/assets` | JSON SkillBuilderAssetRequest | 201 SkillBuilderAssetView |
| POST | 同上 | multipart `file,resource_type,relative_path` | 201 SkillBuilderAssetView |
| DELETE | `/skill-builder/sessions/{sessionId}/assets/{assetId}` | 无 | 204 |
| POST | `/skill-builder/sessions/{sessionId}/publish` | SkillBuilderPublishRequest | 200 SkillView，发布新 SKILL |
| POST | `/skill-builder/sessions/{sessionId}/publish-version/{skillId}` | SkillBuilderPublishRequest | 200 SkillView，发布已有 SKILL 的新版本 |
| POST | `/skill-builder/sessions/import` | multipart `file`（ZIP） | 201 SkillBuilderSessionView，导入草稿 |
| POST | `/skills/{skillId}/versions/import` | multipart `file`（ZIP） | 201 SkillView，导入并发布新版本 |
| GET | `/skill-builder/sessions/{sessionId}/package.zip` | 无 | 200 草稿/Builder 包 |
| GET | `/skill-builder/sessions/{sessionId}/assets/{assetId}/download` | 无 | 200 原始附件 |
| GET | `/skills/{skillId}/versions/{versionId}/package.zip` | 无 | 200 指定版本包 |
| GET | `/skills/{skillId}/versions/{versionId}/assets/{assetId}/download` | 无 | 200 指定版本附件 |

当前没有 `/mcp-servers/{id}` GET、Agent/MCP DELETE、Run 单项 GET、Session DELETE/CANCEL、Conversation 修改/删除/取消、单独的事件或聊天消息分页 API。调用方应以本表和 Controller 为准。前端页面 `/runs` 是聊天页面，HTTP `/api/v1/runs` 仍是调试 Run，两者不能按名称类推。

平台内部数据 API 单独位于 `/internal/v1/data/*`，不使用 `/api/v1` 前缀。十项 POST 查询映射和
GET health 详见 [双服务部署的数据接口表](MCP_HTTP_DEPLOYMENT.md)。请求沿用工具 snake_case 字段，
响应为业务 JSON；token 未配置503，未授权401，带 Origin403，参数错误422，数据库故障503。
MCP HTTP 数据客户端保留 BigDecimal 金额，禁用重定向和自动重试，不返回原始上游错误正文。

### 7.3 配置请求字段

**SKILL 创建**：`name` 必填 2–128 字符，`[a-z0-9][a-z0-9_-]*`；`display_name` 必填最多 160；`description` 必填最多 2000；`skill_type` 默认 capability；`markdown` 必填；`publish` 布尔；`mcp_server_ids` 默认空数组。

**新版本**：`markdown` 必填；`change_note` 默认空串，最多 500；`publish`；`mcp_server_ids` 不传/为 null 表示保留原依赖，传空数组表示清空依赖。资源如何继承按发布路径处理，带附件优先用 ZIP/Builder。

**Agent 创建/更新**：

| 字段 | 约束与默认 |
| --- | --- |
| `name` | 必填，最多 128；名称冲突 409 |
| `description` | 最多 500，默认空串 |
| `system_prompt` | 必填 |
| `model_name` | 最多 128；空值用环境默认；单任务选模规则另见下节 |
| `temperature` | 可空，0–2；这是模型参数，不是业务金额 |
| `max_iterations` | 1–100，默认 10 |
| `orchestrator_skill_version_id` | 业务校验必须恰好一个主控角色版本；实际运行应使用 published 版本 |
| `capability_skill_version_ids` | 能力版本 UUID 数组，默认空；同 SKILL 不可多版本 |
| `mcp_server_ids` | 服务 UUID 数组，默认空；服务必须 active、工具覆盖依赖 |

创建请求兼容旧 `skill_version_ids` 作为能力列表回退；新增调用使用 `capability_skill_version_ids`。绑定更新接口只有 `orchestrator_skill_version_id`、`capability_skill_version_ids`、`mcp_server_ids`，整体替换，不是追加。

当前 `AgentCommandRepository.findSkillVersions` 在绑定时排除 deleted，但未限制为 published；因此草稿版本可能通过绑定写入，随后在 `RuntimeConfigurationRepository.loadSkills` 的运行配置读取中被拒绝。交付配置应只绑定已发布版本；若后续补齐发布状态的写入校验，需同时增加契约/规则测试。不要把当前“保存 Agent 成功”视为所有版本已可执行。

**MCP 请求**详见第 6.2 节。`transport` 默认 stdio，只允许 stdio/http；stdio 必须 command，http 必须 url；timeout 1–300 秒，默认 30；status 默认 active；工具清单须非空白且不重复。args/url 中检测到明文秘密参数会拒绝，env/header 引用的值须匹配环境变量名格式。

**Builder**：创建和对话文本最多 20000 字符；草稿字段为 `suggested_name`、`suggested_display_name`、`suggested_description`、`suggested_skill_type`、`draft_markdown`；发布字段为 `name`、`display_name`、`description`、`skill_type`、`markdown`、`mcp_server_ids`。Builder/ZIP 标识规则比普通创建更严格，只接受小写字母、数字、连字符，不接受下划线；建议所有新 SKILL 统一使用连字符命名。

JSON 文本附件字段为 `resource_type`（script/reference/asset）、`relative_path`、`content`、`media_type`；内容默认空串、media_type 默认 text/plain。multipart 单附件传 file、resource_type、relative_path；ZIP 导入只传 file。使用 FormData 时不手写 Content-Type，避免丢失 boundary。

### 7.4 任务与人工交互示例

新建业务任务（在切换门禁满足后使用）：

```json
{
  "agent_id": "目标Agent的UUID",
  "input_text": "请根据提供的新闻正文、主体、银行编码、快照日期和来源开展排查……",
  "model_name": "内网网关提供且列入LLM_MODELS的模型"
}
```

`input_text` 必填，最多 100000 字符。`model_name` 可不传：优先用在可选清单中的 Agent 模型，否则用环境默认。显式选择不在清单中的模型返回 422。模型名、prompt、温度、迭代数会进入新 Session 配置快照。调试 Run 只收 `agent_id`、`input_text`，不提供同样的单任务选模字段。

模型调用 `RequestHumanInput` 的合法基础示例：

```json
{
  "schema_version": 1,
  "interaction_type": "customer_relation_confirmation",
  "title": "确认事件主体与关联范围",
  "instruction": "请核对主体编码，补充或排除关联企业后确认。",
  "data": {
    "subject_candidates": [
      {"customer_code":"ENTITY_A","customer_name":"示例企业","candidate_type":"subject","description":"任务输入主体，编码待核对"}
    ],
    "related_companies": [],
    "relation_candidates": [],
    "relation_paths": [],
    "questions": ["主体编码是否准确？"],
    "tool_errors": [],
    "data_gaps": [],
    "stage_blocked": false,
    "is_simulated": true,
    "evidence_notice": "仅用于交付验证的模拟示例"
  }
}
```

普通 HTTP 人工响应示例：

```json
{
  "response": {
    "schema_version": 1,
    "action": "confirmed",
    "comment": "已核对主体，无新增关联企业",
    "confirmed_data": {
      "confirmed_subject": {"customer_code":"ENTITY_A","customer_name":"示例企业","candidate_type":"subject","description":"人工核对"},
      "related_companies": [],
      "excluded_companies": [],
      "confirmed_relations": [],
      "include_creditor_banks": false,
      "include_industry_peers": false,
      "accept_simulated_data": true,
      "notes": "模拟验收"
    }
  }
}
```

重试当前受阻阶段：`{"response":{"schema_version":1,"action":"retry","comment":"依赖已恢复，请重试当前阶段工具"}}`。

action 支持 `confirmed/amended/excluded/retry`；comment 最多 2000 字符；非 retry 必须有对象 `confirmed_data`。服务端会归一化主体、关系和 `confirmed_customers`，不能把模型生成的任意 JSON 当审核契约。请求 Schema 禁止任意扩展字段；`response_schema` 由服务端生成，模型不应提交这个字段。

当前响应服务会归一化为版本 1，不应依赖提交任意 `schema_version` 能启用新契约。新增版本需同时升级服务端逻辑、前端和契约测试。完整样例见 [`customer-relation-v1.json`](../web/src/test/fixtures/customer-relation-v1.json)。

### 7.5 响应对象如何读取

| 响应 | 关键字段 |
| --- | --- |
| SkillView | `id/name/display_name/skill_type/status/latest_version_id/versions/mcp_requirements`；版本含 `version_no/markdown/checksum/status/assets` |
| AgentView | `id/system_prompt/model_provider/model_name/temperature/max_iterations/status/bindings/mcp_bindings`；bindings 含 role、版本 UUID、版本号 |
| McpServerView | 注册连接字段、变量引用、工具白名单、timeout、status；不返回解析后的真实密钥 |
| ConversationView | `id/title/model_name/status/created_at/updated_at/messages`；status 根据 active_request_id 计算为 idle/running，无独立 succeeded/failed 会话状态 |
| ChatMessageView | `id/sequence_no/role/content/request_id/agent_id/task_session_id/model_name/status/error_message/created_at/task`；task 是可空 AgentSessionView |
| AgentSessionView | `id/agent_id/status/current_stage/input_text/output_text/model_name/last_run_error/pending_interaction/messages/stage_results/events` 和时间 |
| StageResult | `run_id/sequence_no/stage_code/stage_name/status/summary/content_markdown/data_json` |
| RunEvent | `run_id/sequence_no/event_type/payload_json/created_at`；sequence 只在各 Run 内单调递增 |
| HumanInteraction | `id/session_id/run_id/status/request_json/response_json/responded_at` |
| RunView | `run_type/status/model_name/output_text/error_message`；同步调试失败也可能正常返回 201 的 failed Run |

Session 列表不含事件内容；详情事件只来自最新一次 Run，不是完整历史所有执行事件。阶段结果和消息按 Session 聚合；读取历史 Run 事件需通过新增查询能力或受控只读 SQL，不能假定当前详情已覆盖完整执行史。

<a id="chat-api"></a>
### 7.6 聊天请求及 SSE 契约

请求定义：[`ChatDtos`](../src/main/java/com/agentscope/platform/dto/ChatDtos.java)。创建对话传 `{}` 使用环境默认模型，或 `{"model_name":"内网候选模型"}`；model_name 最多 128 字符。消息字段如下：

| 字段 | 必填/约束 | 语义 |
| --- | --- | --- |
| request_id | 必填，标准 36 字符 UUID；Service 额外校验规范 UUID 文本 | 客户端生成，同一轮网络重发使用原值；作用域为当前 Conversation |
| content | 必填非空白，最多 12000 字符 | 用户正文；相同 request_id 必须保留原正文 |
| agent_id | 可空，最多 36 字符 | 普通 Agent ID 直接创建任务；主智能体选项 ID 先路由；为空/未传则普通聊天 |
| model_name | 可空，最多 128 字符 | 正常新轮未传沿用对话最近模型，重发未传用原轮模型；空串使用环境默认；必须在模型目录内 |

@ 分支显式传所选模型到 createSession，所以它优先于 Agent 默认模型。会话最近模型在本轮 begin 更新；每条消息保留实际选模。修改全局候选清单可能使原轮重试的模型不再可选，此时应作为新消息使用有效模型。agent_id 在 DTO 仅有长度约束，资源有效性由 RuntimeCommandService 校验。

`PLATFORM_SUPER_AGENT_SUBAGENT_IDS` 配置可派发 Agent 的 UUID 列表。将启用的舆情分析 Agent UUID
加入名单即可接入，后续新增专业智能体也使用同一名单。入口使用保留 UUID
`00000000-0000-0000-0000-000000000000`，消息的 `agent_id` 记录用户选择的入口，`task_session_id`
关联子任务，子任务的 `agent_id` 记录实际执行者。主智能体在事务外使用选定模型路由，候选需要启用且绑定主控
SKILL。每轮可直接走普通回答，或通过 `RuntimeCommandService` 创建一个子任务。创建、聊天关联在同一事务内提交，
事务提交后才调度。报告回填、人工审核、绑定快照和失败恢复使用现有任务逻辑。

同步 POST `/conversations/{id}/messages` 的普通示例（替换对话路径 ID）：

```json
{
  "request_id": "7fe0f5d8-b92a-4cd4-a2f5-018002ba6f31",
  "content": "请记住本次讨论的目标是内网交付维护。",
  "agent_id": null
}
```

发起智能体任务时只为本轮设置 agent_id（示例 ID 须替换为已配置的 Agent）：

```json
{
  "request_id": "810b7e9b-311e-4a12-8b47-0ce6b9ef64a4",
  "content": "请按提供的新闻、银行编码及快照日期分析风险……",
  "agent_id": "9133c69c-a7ea-4b48-9e95-3667e94f3d08"
}
```

流式 POST 使用相同正文，响应 Header 为 `Content-Type: text/event-stream`、`Cache-Control: no-cache`、`X-Accel-Buffering: no`。SSE 每个事件以空行分隔，data 是 JSON；delta 示例：

```text
event: delta
data: {"request_id":"7fe0f5d8-b92a-4cd4-a2f5-018002ba6f31","text":"已记住"}

```

| event | data | 客户端处理 |
| --- | --- | --- |
| accepted | 当前持久化 ConversationView | 确认已接收，替换本地状态；普通新轮可能仅有 pending user；重复请求/@ 分支可能已完成消息 |
| delta | `{request_id,text}` | 只给对应 request_id 的 assistant 追加 text；不把片段当完整回复替换 |
| complete | 最终 ConversationView | 用权威详情替换增量；检查消息 status/error_message 及 task.status |
| error | `{message}` | 流式执行未被服务层处理的异常提示；刷新 GET 核对持久化状态 |

prepare 在响应建立前执行，因此请求验证/不存在/冲突/门禁仍可返回普通 422/404/409 错误。响应建立后不能靠 HTTP 200 判断模型成功：常见模型异常由 ChatService 转为 failed 消息，并通过 complete 返回。@ 分支通常只有 accepted/complete，没有普通模型的 delta；complete 表示聊天发送链完成，不表示任务完成。

流没有 event ID、心跳事件、Last-Event-ID 或断点续传。浏览器须用 fetch POST 和 ReadableStream；原生 EventSource 不能发送该 JSON POST。复用 requestEvents/readEventStream，它们处理分片 UTF-8、多事件、CRLF、多行 data 和 JSON 解析错误；连接结束没有 complete 会报断开并由页面 GET 恢复，不能静默把截断正文当成功。

<a id="data"></a>
## 8. 数据库、版本、快照与附件

### 8.1 当前 25 张表的用途

全字段、索引、约束和注释见 [`TIDB_SCHEMA.md`](TIDB_SCHEMA.md) 与 [`tidb_schema.sql`](../scripts/sql/tidb_schema.sql)。本节给出开发定位地图。

| 分组 | 表 | 作用 |
| --- | --- | --- |
| 配置 8 张 | `pmg_skill` | 稳定 SKILL 身份、类型、latest 指针 |
| | `pmg_skill_version` | 不可变正文、版本号、校验值、发布/删除状态 |
| | `pmg_skill_asset` | 固定版本资源、object_key、checksum |
| | `pmg_mcp_server` | 服务连接配置和工具清单 |
| | `pmg_agent` | Agent 基础配置 |
| | `pmg_agent_skill_binding` | 主控/能力版本绑定 |
| | `pmg_agent_mcp_binding` | Agent MCP 绑定与工具清单 |
| | `pmg_skill_mcp_requirement` | **SKILL 身份级**服务依赖和 required_tools，不是版本独立依赖表 |
| Builder 3 张 | `jng_skill_builder_session` | 草稿与建议字段、发布关联 |
| | `jng_skill_builder_message` | Builder 对话序列 |
| | `jng_skill_builder_asset` | 草稿资源与对象引用 |
| 运行 6 张 | `jng_agent_session` | workflow、binding、SDK 状态和当前结果 |
| | `jng_agent_message` | 用户/助手/工具消息 |
| | `jng_agent_run` | 每次执行、模型、状态与错误 |
| | `jng_agent_run_event` | 工具和模型事件 |
| | `jng_agent_stage_result` | 阶段输出与结构化证据 |
| | `jng_human_interaction` | 人工请求、响应及 SDK 外部调用标识 |
| 聊天 2 张 | `jng_chat_conversation` | 对话标题、最近模型、摘要覆盖范围和本轮生成占用 |
| | `jng_chat_message` | user/assistant 消息、幂等 request_id、部分正文、关联分析任务 |
| 业务 6 张 | `bsg_corporate_relation` | 股权、控制、实控人、集团关系 |
| | `bsg_business_fund_relation` | 尽调上下游与资金流关系 |
| | `bsg_customer_exposure` | 普通模拟敞口记录 |
| | `bsg_bank_customer` | 银行客户身份及有效期 |
| | `bsg_bank_credit_snapshot_batch` | 机构/日期数据批次、完成与覆盖标记 |
| | `bsg_bank_credit_facility_snapshot` | facility 的额度、已用、未提款、表外余额及来源 |

### 8.2 修改数据库必须保留的约束

- 复用目标数据库，禁止把初始化应用写成自动 CREATE DATABASE / schema update；`spring.sql.init.mode=never`。
- 主键为现有 UUID，保留 `bsg_/pmg_/jng_` 前缀、外键、索引和父对象内 sequence 唯一约束；通用聊天属于 `jng_` 流水表，使用 `jng_chat_conversation`、`jng_chat_message`。开发规范见根目录 [AGENTS.md](../AGENTS.md)。
- 版本号在锁定 SKILL 行后按 MAX + 1 分配；软删除编号也不复用。
- Session/Run 的写入不能绕过 `SessionCommandRepository`、journal 的行锁及当前执行校验。
- 人工 `tool_call_id` 有唯一约束，恢复必须使用原 SDK 调用身份。
- 金额和业务比例使用 `BigDecimal`。模型 temperature 使用 Double 是已有模型参数例外，不据此扩展金额用 Double。
- 数据库 JSON 扩展字段、来源、模拟标记和免责声明应保留；严格人工契约按契约服务显式归一化，不等于所有 JSON 都可以任意裁剪。
- DATETIME 按 UTC 约定；JDBC `serverTimezone=UTC` 不能替代目标库 `CURRENT_TIMESTAMP` 的时区配置核对。
- `pmg_skill_mcp_requirement` 是身份级；发布版本修改依赖可能影响以后绑定校验。已有 Session 的 MCP 快照另行固定；如需版本级依赖须设计迁移。

### 8.3 什么被固定，什么仍依赖运行环境

Session 的 `binding_snapshot_json` 是数组，含 `type=agent/skill/mcp` 三类条目；`workflow_spec_json` 固定解析后的工作流；`workflow_state_json` 保存推进状态。

`state_json` 基础 envelope 如下：

```json
{
  "runtime": "agentscope-java",
  "version": 1,
  "agent_state": null,
  "cutover": {"mode":"CANARY","cohort":"java-canary"}
}
```

实际执行后 `agent_state` 为 SDK 状态。解码校验 runtime、version、Session ID 和 `user_id=platform`。Python/未知 checkpoint 不可交给 Java 恢复，Java checkpoint 不可交给旧 Python worker。

固定项：Agent prompt、模型名、温度、max iterations；SKILL 版本 ID/角色；MCP 连接结构、工具、变量引用和超时；workflow spec。外部业务数据、网关地址/密钥、对象存储内容可用性、引用变量值、实际 JAR 实现仍依赖当前环境。

旧 Java 快照缺少完整 Agent/MCP 条目时存在向当前配置回退的兼容路径；不能假定所有历史 Session 都具备今天创建的新快照强度。迁入时按记录结构核对。

### 8.4 附件、ZIP 与本地缓存

附件原始字节存储为 `attachments/sha256/<checksum>`；数据库保存引用。历史无 object_key 记录仍从 content 读取，新上传记录主要保存空 content 与 key。读取校验 SHA-256，发布复制对象引用，不重复上传同一内容。

| 限制 | 当前值 |
| --- | --- |
| 旧 JSON 文本附件 | 最多 1 MiB UTF-8 字节；DTO 另有字符长度限制 |
| 单二进制附件 | 最多 20 MiB |
| ZIP 上传 | 最多 120 MiB |
| ZIP 解压内容总量 | 最多 100 MiB |
| ZIP 条目 | 最多 1000 |
| SKILL.md / Builder Markdown | ZIP/Builder 路径最多 200000 字符 |
| multipart 总请求 | 128 MB 配置上限；单文件 120 MB |

ZIP 可为根 `SKILL.md` 或单一顶层目录内 `SKILL.md`；拒绝路径穿越、绝对路径、反斜杠、重复/冲突路径、符号链接和损坏压缩数据。ZIP 可保留 `templates/` 等额外目录；单附件接口按 resource_type 限制到 scripts/references/assets。更新 ZIP 的资源集合整体替换，不和旧包自动合并。

导入包的 SKILL.md 必须为 UTF-8，含 name/description frontmatter；含 workflow 时默认识别为 orchestrator，也可显式声明 skill_type。macOS 的 `__MACOSX/`、`.DS_Store` 元数据忽略。上传新版本时包的 name/类型必须与原 SKILL 一致；直接 ZIP 导入保留原 MCP 依赖，草稿发布按界面选择保存依赖。

二进制资源在模型侧只展示路径、媒体类型和大小，不强行解码 PDF/图片；原始字节可下载。下载 ZIP 由保存内容重新打包，保证资源字节而不保证 ZIP 压缩字节、文件时间或压缩方式与上传相同。前端下载草稿包前会先保存当前编辑内容。

本地路径：

```text
<PLATFORM_SKILL_CACHE_ROOT>/<packageChecksum>/
  SKILL.md
  .package-checksum
  ...附件

<PLATFORM_RUNTIME_RUN_ROOT>/<sessionId>/<runId>/skills/
  .snapshot.json
  <skillName>/...
```

缓存包 checksum 是正文和全部资源路径/字节的组合值，不等于数据库单正文 checksum。运行目录保留本次固定资源；已有目录会重新校验内容。缓存文件被人工修改会导致验证失败，不能用“修改缓存”更新业务。

删除草稿附件只删数据库引用。软删除 SKILL/版本保留正文和对象，已创建 Session 仍可读取固定版本；被 Agent 绑定的版本删除返回 409。删除最新版本后 latest 指向剩余最新 published，或变为 draft/null。删除整个 SKILL 不释放同名创建权。

对象上传与数据库事务并非一个分布式原子事务，失败/回滚可能留无引用对象；当前没有自动 GC。清理需遍历所有版本、草稿和历史引用，并保留恢复窗口。

### 8.5 当前银行业务不变量

`screen_bank_credit_customers` 按机构、日期、精确企业编码筛查。已用信、未提款和表外分别返回，不能从 granted_limit 减 drawn_balance 推算未提款，不能跨币种相加。缺批次、未完成批次、数据不完整、身份歧义、零余额是不同情况。

`is_bank_customer=null` 表示身份未知；只有完整客户批次下无匹配才可判为 false。`in_credit_scope=false` 必须结合 scope_status/data_gaps，不能简单解释为“无风险”。没有查询到路径属于数据缺口；操作性故障才进入 tool_errors。非我行企业仍可能是传导节点，不能在报告中一律删掉。

当前数据和服务说明包含模拟性质；迁入真实数据源时需要统一核对 Server instructions、SKILL、前端提示、元数据与逐笔模拟标记，不能只删一处免责声明便认定真实化完成。

### 8.6 聊天表与约束

聊天使用 `jng_chat_conversation`、`jng_chat_message`，完整定义包含在 [tidb_schema.sql](../scripts/sql/tidb_schema.sql)。空库按全量 DDL 初始化；已有数据的库先比对实际字段、索引和外键，按结构差异制定保留数据的升级方案，不能用全量建表脚本覆盖。

| 表/字段组 | 存储和约束 | 维护注意 |
| --- | --- | --- |
| jng_chat_conversation 身份 | id UUID 主键；title varchar(300)，由 Repository 创建为“新对话”；model_name varchar(128) | 标题首次 begin 取用户正文前 120 字符并合并换行；当前没有改标题接口 |
| summary_text / summary_through | MEDIUMTEXT 可空、int 默认 0 | 摘要覆盖到消息 sequence_no；完整消息不删除，不对客户端直接返回摘要 |
| active_request_id / active_since | UUID 可空、DATETIME 可空 | 占用起始时间；成功/失败清空；读取触发五分钟过期判断，无周期 heartbeat |
| jng_chat_message 顺序和幂等 | id UUID 主键；unique(conversation_id,sequence_no)；unique(conversation_id,request_id,role) | user/assistant 各最多一条，同 UUID 可以存在于不同对话；事务行锁保证序号分配 |
| role / content / status / error_message | role varchar(20)；content MEDIUMTEXT；status varchar(20)；error_message 最多 500 | 当前仅 user/assistant 和 pending/succeeded/failed；由应用维护，失败正文可能非空 |
| agent_id / task_session_id / model_name | 可空 Agent ID、可空工作流 ID、实际模型 | agent_id 没有数据库外键；task_session_id 外键引用 jng_agent_session，ON DELETE RESTRICT |
| conversation_id | 外键 jng_chat_conversation，ON DELETE CASCADE | 删除会话行会删全部聊天消息；当前没有公开删除 API，DB 维护须核对引用/备份 |

任务关联是消息级关系，删除被聊天引用的 jng_agent_session 会被外键阻止。新增清理工具应先核对引用与保留政策；集成测试只删除自己创建的聊天后再清理对应任务，不能按全局日期批量删工作流。

当前列表最近 100 个按 updated_at/id 倒序，详情加载全部消息，并逐条加载关联任务；尚无消息分页或统一用户归属字段。长对话的 DB 存储、详情传输与任务查询量不会因为模型侧摘要而减少。聊天模型请求/摘要/每个 delta 没有独立 RunEvent 审计，摘要也无版本历史；需要审计时应复用日志/事件能力设计版本化记录，不把 summary_text 当完整推理审计。

<a id="frontend"></a>
## 9. 前端开发及组件复用

### 9.1 入口和当前路由

[`web/src/router/index.js`](../web/src/router/index.js) 使用 history 路由：`/` 跳 `/runs`；`/overview` 为总览；`/skills`、`/skills/library` 为 SKILL 工作台；`/mcps` 为 MCP 管理；`/agents` 为 Agent 编排；`/runs` 展示 **ChatView**（智能体任务工作台，默认普通聊天）；`/tasks` 展示 **SessionsView**（完整任务与历史）；`/relations` 展示客户关系查询。未知路由回到首页。任务 HTTP `/sessions` 保持兼容。

共享界面采用浅蓝色主题、可收起的导航和顶部页面标签。聊天历史移入左侧并支持标题搜索；聊天中的任务提供执行阶段、排查名单、分析报告及右侧任务进程。排查卡片仅展示兼容的阶段结构化数据，缺失字段不推算，模拟提示保留；没有结构化名单时可继续查看阶段产物和报告。视图切换保留未提交审核内容，紧凑审核提供高级编辑入口。数据形态和样式维护位置见 [`web/README.md`](../web/README.md#风险分析工作台样式)。

仓库存在 `DashboardView.vue`、`RelationsView.vue`，不代表它们当前均为可访问菜单。新增页面需核对 router 与 [`AppShell.vue`](../web/src/layouts/AppShell.vue)，避免只建组件未挂入口。

### 9.2 可复用前端组件和函数

| 位置 | 用途 | 增量开发约定 |
| --- | --- | --- |
| [`api/client.js`](../web/src/api/client.js) | request、requestEvents、readEventStream、ApiError、detail 文案、超时、下载 | 全部新模块调用它，不复制 fetch/SSE 帧解析/错误处理 |
| `api/modules/` | conversations、agents、skills、sessions、models、mcp、Builder、关系、health | 新接口按业务模块添加方法 |
| [`views/ChatView.vue`](../web/src/views/ChatView.vue) | 聊天选择、@、模型选择、增量正文、恢复和任务轮询 | 页面维护自己的 Conversation 状态，不能复用 Session store 当聊天容器 |
| [`components/sessions/AgentTaskCard.vue`](../web/src/components/sessions/AgentTaskCard.vue) | 聊天中的任务状态、进度、人审、失败重试 | 复用 HumanReviewPanel/RunProgressPanel/StageResultsPanel 和原 Session API |
| [`composables/useSessionPolling.js`](../web/src/composables/useSessionPolling.js) | 取消旧请求、generation 防串任务、running 轮询 | 不用裸 setInterval；切换任务不覆盖当前选择 |
| [`stores/session.js`](../web/src/stores/session.js) | Session 列表、selectedId、replace、upsert | 共用状态操作，不维护另一份全局副本 |
| [`utils/review.js`](../web/src/utils/review.js) | 审核数据解析、候选标识、排除、受阻识别、buildReviewResponse | 复用契约转换；新字段同时改后端与 fixture |
| [`utils/display.js`](../web/src/utils/display.js) | 最新 published、时间、阶段/关系标签、workflow 错误、latestStageResults | 新阶段按需加标签，不复制格式化 |
| `components/sessions/HumanReviewPanel.vue` | 关系审核、修改/排除、JSON 与重试入口 | 新审核类型需要单独类型分派及组件 |
| `components/sessions/RunProgressPanel.vue` | 事件与工具调用展示 | 模型候选文本与最终成功状态分开判断 |
| `components/sessions/StageResultsPanel.vue` | 阶段报告与结构化结果 | 复用 latestStageResults，保留历史追加记录 |
| `components/sessions/HumanMessage.vue` | 人工消息展示 | 沿用现有消息语义 |
| `components/skills/SkillBuilderPanel.vue`、`SkillQuickPanel.vue` | 草稿/资源/发布、版本与删除 | 保留只读已发布状态和引用冲突提示 |
| `components/common/MarkdownContent.vue` | Markdown 渲染 | 使用现有受控渲染组件，不直接拼 v-html |
| `components/common/StatusBadge.vue`、`ErrorNotice.vue` | 状态与错误 | 统一状态/错误体验 |

`request` 默认超时 30 秒；Builder 和文件操作多为 120 秒，MCP 测试 60 秒。FormData 自动不设置 JSON Content-Type，保留浏览器 boundary。204 返回 undefined。浏览器请求超时/abort 仅取消等待，不自动取消服务器任务，新增页面不得把它等同为业务取消。

任务页的 useSessionPolling 在 running 时每 500 ms 轮询，错误后 2 秒重试；正常进入 waiting_human/succeeded/failed 后停止。聊天页使用自己的递归 setTimeout：Conversation running 或任意嵌套 task 为 running/waiting_human 时每 1500 ms 查聊天详情，错误后 3 秒；其 waiting_human 仍轮询，以发现其他页面的审核处理。聊天正文实时增量来自 SSE，任务状态仍是轮询，没有工作流实时订阅。

### 9.3 新页面的标准步骤

1. 在 `api/modules/` 增加 API 方法，保留 snake_case。
2. 在 `views/` 新增页面，拆分可复用 components/composables；使用 `<script setup>`、`defineProps`、`defineEmits`。
3. 在 router 和 AppShell 注册入口；更新相关样式。
4. 参数错误显示 ApiError 的业务信息；列表空、运行中、待人工、失败、下载中分别处理。
5. 单元/组件测试覆盖关键行为；浏览器测试验证入口及 API 模拟契约。
6. `pnpm test`、`pnpm build`；影响用户流程时运行 `pnpm test:e2e`。

`VITE_API_BASE_URL` 默认 `/api/v1`，在构建时编入前端；`VITE_API_PROXY_TARGET` 仅用于开发代理。所有 VITE 变量都是浏览器可见值，不能存密码和服务端 token。

### 9.4 聊天页面的交互和恢复约定

`ChatView` 并行加载对话列表、模型清单、Agent 列表和聊天专用的主智能体选项；没有 Agent 仍可普通聊天。新建对话按钮先清空当前页面，首次发送时才创建数据库记录。已打开的对话 ID 写入 `/runs?conversation=<UUID>`，显式带此 query 的刷新会加载历史；左侧可再次选择最近对话。

输入 @ 的候选触发要求其前面为起始/空白；必须选择候选或点击“@ 智能体”选中，才能传 agent_id。选择后移除输入中的候选片段，用独立标签表示本轮 Agent。收到 accepted 清空正文和本轮 Agent；模型选择保留。Enter 不直接发送，Ctrl/Cmd+Enter 且非输入法组词时发送。

页面保存 pendingSend：未确定接收结果的网络失败，内容/Agent/模型相同的重发沿用 UUID；accepted 之前失败会保留输入，accepted 之后已清空的正文通过已保存历史恢复。最后一条失败消息提供“重试此消息”，assistant 失败按钮会查找原 user 正文/模型/Agent/UUID 重发。打开别的对话或重新加载页面会清掉内存 pendingSend，需先读取历史核对，不能假定跨刷新保留未接收消息的 UUID。

切换/销毁调用 stopPolling：递增 generation、清计时器、abort 轮询与流连接；每次响应用 generation/对话 ID 检查，防止旧结果写到新对话。SSE 失败后刷新详情；恢复显示来自数据库的部分正文及真实状态，不自行假定成功。此取消只影响浏览器连接，后端语义见第 4.7 节。

任务历史通过 `/tasks?view=history&conversation=<UUID>` 进入；SessionsView 默认打开“历史记录”，选中任务后进入“任务详情”。“返回对话”优先取 query，其次取 sessionStorage 的 `agentscope:lastConversation`。sessionStorage 只存最近 ID，聊天页打开时仍以 query 为准，不会凭此字段自动恢复所有草稿。任务卡片审核失败保留已填写内容；重试/审核后 emit refresh 更新聊天，沿用原契约。卡片将 report_generation 正文放在聊天回复，其他阶段放在“查看分析阶段”。

<a id="extension"></a>
## 10. 增量开发操作指南

### 10.1 先选扩展层

| 新需求 | 优先修改 | 通常不必修改 |
| --- | --- | --- |
| 普通聊天提示词、历史预算、摘要策略 | ChatContextAssembler；必要时 ChatModel/GeneralChatModel | 工作流工具、SDK 检查点、另建模型 HTTP 客户端 |
| 聊天增加任务入口、报告展示 | ChatService、ChatDtos、ChatView、AgentTaskCard | 重新实现 Session 调度、人审或重试 |
| 新流式客户端/页面 | conversationsApi、requestEvents/readEventStream | 重新解析 SSE 或给普通聊天添加工作流事件表 |
| 增加一种分析方法/报告模板 | capability SKILL 新版本和资源，主控调用说明 | runtime、模型客户端 |
| 改阶段顺序/出口 | orchestrator workflow/正文，新版本绑定 | 调度、检查点 |
| 从新内网系统查数据 | HTTP MCP 注册，或业务 MCP 新工具 | 自建 MCP 客户端和新 Session 执行器 |
| 增加平台上下文工具 | ToolBase + toolkit 显式注册 + 契约测试 | 开放 Shell / 全文件访问 |
| 新人工审批表单 | 契约服务、工具 Schema、读取归一化、前端类型组件 | 自建一套等待线程/恢复状态 |
| 换模型供应商 | OpenAI 兼容网关配置、模型清单和验收 | 另写供应商 HTTP 调用链 |
| 增加管理配置页面 | DTO、Controller、Service、Repository、API 模块和页面 | 绕过配置校验直接 SQL 更新 |
| SKILL 执行 Python/生成文件 | 隔离 runner 的专门项目能力，或可信脚本 MCP | 把读取附件误当成执行脚本 |

### 10.2 新增一项业务分析的完整流程

以“新增行业风险分析”举例：

1. 确定输入、输出、证据字段、金额单位、数据缺口与失败区别。
2. 优先使用现有工商/业务资金/授信工具；缺数据再新增工具，而不是复制模型/MCP 通道。
3. 新建 capability，稳定命名如 `industry-risk-analysis`；resources 中放参考口径和模板。
4. 声明 MCP 依赖，发布固定版本；主控新增加载/调用步骤与退出条件，发布新的 orchestrator 版本。
5. 修改 Agent 全量绑定，保留原主控/能力版本 ID 清单；核对必要工具仍在白名单。
6. 创建新 Session，检查运行快照模型、阶段结果、人工确认和最终报告；旧 Session 保持原流程。
7. 更新模拟 fixture/业务规则测试/文档并保存目标验收结果。

普通扩展不需要新增另一种 Agent 框架、检查点表或模型请求库。

### 10.3 新增 Java 平台工具

参考 `UpdateStageTool` / `LoadPinnedSkillTool` 的 ToolBase 写法：

1. 在 `runtime/` 新增工具，给出稳定 name、明确 JSON Schema、readOnly/concurrencySafe、权限策略。
2. 在 `callAsync(ToolCallParam)` 中读取 `parameter.getRuntimeContext()`，需要平台状态时使用 `RuntimeExecutionContext`。
3. 结果保留原 `tool_call_id` 和工具 name；输出采用 ToolResultBlock，业务拒绝与技术异常分别处理。
4. 在 `AgentScopeRuntime.toolkit()` 显式注册；仅 Spring `@Component` 不会自动向 Agent 暴露工具。
5. 若调试模式也需要，单独修改 debug toolkit；正常与 debug 当前工具集合不同。
6. 有状态写入走 journal/service，保持当前执行校验；不直接从工具异步 UPDATE 状态表。
7. 增加 Schema、无上下文、权限、并发/幂等与结果测试；更新主控、退出工具要求和文档。

runtime 最后会移除未批准的 Harness 默认工具。不要靠 SDK 自动附带工具完成平台功能，也不要通过开启 Shell 达到一个有限查询工具能够完成的需求。

### 10.4 新人工交互类型

现有 RequestHumanInput 不能接一个任意 `interaction_type` 就生成任意表单。扩展时：

1. 定义新类型、版本、请求/响应 Schema、允许 action 和字段；明确历史兼容。
2. 扩展 `requestToolInputSchema` 类型 Schema 与 `normalizeForPersistence`；新增合法请求归一化。
3. 扩展 `normalizeForRead` 和 `normalizeResponse`，确保 422 发生在 consumeInteraction 前。
4. 保留 `RuntimeCommandService.respond` 的锁、身份、事务后调度及 ToolResult 恢复链。
5. workflow 的 human_interactions 声明新类型，完成标记和 retry 行为需有明确业务意义。
6. 前端按 interaction_type/version 分派组件，API envelope 仍为 `{"response":...}`。
7. 测试新旧请求、非法响应保留 pending、重复提交 409、失败恢复 waiting_human、同阶段 retry。

基础暂停/继续可复用原链路，但不要承诺仅改前端表单即可支持新类型。

### 10.5 模型网关切换

设置 `LLM_BASE_URL`、`LLM_API_KEY`、`LLM_MODEL`、`LLM_MODELS`，重启后端。base URL 是 API 前缀，例如 `http://model-gateway.internal:8000/v1`，客户端追加 `/chat/completions`。清单由本地配置生成，不通过 `/models` 远程自动发现。

网关无鉴权时仍需配置非空占位 key 以通过当前配置检查，客户端仍发送 Authorization；是否允许该 header 需按目标网关验证。协议固定为 OpenAI Chat Completions，无需额外设置 LLM_FORMAT。

所有模型名共享同一 base URL/key，由网关路由模型；当前没有每 Agent 独立凭据或不同模型协议。新 base URL 无新 key 时拒绝继承旧 DeepSeek 凭据。未配置 LLM_* 时仍可兼容 DEEPSEEK_*。

验收不止检查普通文字回答：应验证 tool calling、工具名和 arguments、流式 delta、人工外部工具恢复、长上下文、迭代限制，以及 Builder 的非流式 JSON 草稿。SDK 版本升级还需验证工具 Schema、事件映射和 AgentState 的检查点兼容。

### 10.6 新增数据库字段/表

按目标真实结构编写新的手工增量 SQL，补索引、约束和注释；迁移顺序、备份、回退及数据补齐单独记录。先改 Repository 映射，再改 Service/DTO/前端；保留历史 null/default 处理和 JSON 扩展字段。同步更新全量 DDL、表结构文档和本交付相关章节。

不要把新 DDL 放到 application 启动逻辑，也不要复用已使用的迁移编号。为后续结构变更分配新编号，并记录适用结构、执行顺序和对应后端版本。

### 10.7 Python 脚本执行接入方案（尚未实现）

读取 scripts/example.py 只向模型展示源码。后续可增加自定义工具 `run_skill_script`，通过现有 Toolkit 的 registerAgentTool 显式注册；以下仅为建议输入契约：

```json
{"skillId":"review-skill","path":"scripts/check.py","args":["--input","inputs/example.json"]}
```

接入顺序：

1. 按 runtime Session 读取固定版本，只允许执行该版本已登记的 scripts/*.py。
2. 从对象存储读取并校验资源，用 SkillPackageMaterializer 写入本次运行目录。
3. 使用 `ProcessBuilder(List<String>)` 启动独立 runner 容器，不拼接 shell 命令。
4. SKILL 包只读挂载，输入/输出独立目录，非 root 用户；限制网络、CPU、内存、时长和输出量，环境中不携带应用密钥。
5. 返回 exit_code/stdout/stderr，生成文件上传现有对象存储并返回文件引用。

Python 和 pandas/openpyxl/python-docx 等依赖预装在固定 runner 镜像，不在每次任务临时安装。上传脚本不能直接在持有数据库/模型密钥的 Java 服务环境执行；固定可信脚本也可封装为专门 MCP。此方案复用资源与调用链，但执行器、隔离和产物契约仍需开发验收。

### 10.8 扩展聊天时的标准步骤

1. 确定新增能力属于普通问答还是有工具/审核的工作流。普通问答复用 ChatModel；工作流通过 ChatService 调 RuntimeCommandService，不在聊天里直接实例化 Harness。
2. 变更上下文规则先读 ChatContextAssembler：保留成功历史筛选、角色、summary_through、报告迟到失效和输入参考边界。按实际内网模型窗口核算 token，现有 16000 字符预算不保证所有模型均适用。
3. 变更请求/状态需保持 request_id 幂等、payload 冲突检查、同对话行锁和 active_request_id/active_since 双重生成身份。保留模型在短事务外执行；流式片段回调也不得绕开生成身份校验。
4. 若接入另一模型适配器，实现 ChatModel 的 generate 与 stream；仅依赖默认 stream 会整段一次发出。复用 OpenAIModelFactory 及候选目录，验证增量是追加文本，避免 SDK 返回累计文本导致重复。
5. 任务报告改编码/多报告时同时修改 ChatService.taskResult 和卡片阶段展示规则。不要把 running、waiting_human、failed 的占位正文作为最终风险结论。
6. 前端沿用 conversationsApi/requestEvents；区分 complete 与业务成功，保留断开后 GET、原 UUID 重发、切页取消和 generation 保护。
7. 验证普通多轮、无 Agent、长历史摘要、任务迟到报告、重复/冲突 UUID、部分失败重试和流式断开；按第 12 章选择本地或目标环境测试。新增数据字段/审计/用户归属走明确迁移，并更新本手册。

当前 cutover 门禁仅在 @ 创建任务时复用，普通聊天不检查该门禁。新增“全平台只读/排空”需求必须覆盖 Conversation 写接口与普通模型调用，不能只改工作流 cutover。

<a id="deployment"></a>
## 11. 内网迁入、构建与部署

### 11.1 交付物必须分为运行包和维护包

| 交付物 | 内容 | 说明 |
| --- | --- | --- |
| 平台运行包 | 可执行 `agentscope-platform-java-0.1.0-SNAPSHOT.jar` | 平台 API/Agent；保留历史 stdio mode |
| MCP 运行包 | 可执行 `agentscope-platform-java-0.1.0-SNAPSHOT-mcp.jar` | 一个常驻进程、三个 HTTP MCP endpoint |
| 前端运行包 | `web/dist/` | 由目标 API 配置构建；部署同源代理 |
| 维护源码 | pom、src、config、scripts、docs、完整 web（含 lockfile）、示例配置 | 不只交 JAR 或 docs |
| 离线依赖 | 内部 Maven/npm 镜像或已验证缓存，必要浏览器依赖 | 在目标 OS/CPU 上验证 native Node 依赖 |
| 配置与业务资产 | MCP 注册、Agent 配置、主控/能力版本和绑定、全部 SKILL ZIP | 全量 DDL不包含这些配置数据 |
| 持久数据 | 数据库一致性备份、S3 bucket 对象、运行目录与缓存 | SQL 引用和对象必须对应 |
| 密钥 | DB、模型、对象存储、外部 MCP 凭据单独受控交付 | 不带入仓库或前端构建 |
| 验收记录 | 提交/包校验值、配置项、DB结构、readiness、测试和业务样例 | 使用目标实际结果 |

不要直接搬 `.env.local`、logs、历史 data 目录作为公共源码附件；它们可能含环境凭据、客户输入、状态或运行证据。需要的数据走受控备份/恢复流程，示例用 `.env.example`。

仅运行 JAR 和静态站点时不需要 Maven、Node 或 pnpm，也无需旧 Python AgentScope 项目。Python 3 只用于附带的模拟数据生成和只读核验脚本，不能因此将 Python runner 视为已经交付。

### 11.2 离线依赖准备与构建

仓库 Maven repository/pluginRepository 指向阿里云，目标内网需映射内部镜像（例如 Maven settings 的 mirrorOf 配置）或提供完整本地缓存。缓存包含运行依赖、BOM、构建插件、测试依赖和 Checkstyle，只有目标 JAR 所用依赖不够支持维护构建。

前端携带 lockfile，固定 pnpm 版本；缓存需要匹配目标平台。不要把本机 node_modules 当作跨 OS 的完整交付方案。浏览器测试另需 `channel: chrome` 对应的可用 Chrome。

普通构建，仓库根目录执行：

```bash
java -version
mvn -version
mvn clean verify
pnpm --dir web install --frozen-lockfile
pnpm --dir web test
pnpm --dir web build
```

离线缓存准备完整后：

```bash
mvn -o clean verify
pnpm --dir web install --offline --frozen-lockfile
pnpm --dir web test
pnpm --dir web build
```

`mvn verify` 会执行 Enforcer、Checkstyle、编译、默认测试与打包；Java 必须是 17。项目没有 Maven Wrapper、容器部署编排或 CI 发布流水线配置，内网构建/服务管理需由接手团队落地。

### 11.3 配置项逐项说明

平台配置来源是环境变量与工作目录 `.env` / `.env.local`；MCP 使用 `.env.mcp` / `.env.mcp.local`。
各自的后者覆盖前者，系统环境变量优先。MCP 只需平台数据 API 服务凭据，无数据库配置。文件按 properties 解析，不应假定完整 shell dotenv 语法、export 或命令插值均受支持。

| 变量 | 默认/用途 | 内网配置要点 |
| --- | --- | --- |
| `PLATFORM_DATA_API_TOKEN` | 平台内部数据 API 凭据，缺少时接口503 | 与 MCP_PLATFORM_DATA_TOKEN 匹配，不存入 MCP 注册行 |
| `MCP_PLATFORM_BASE_URL/DATA_TOKEN` | 平台地址 http://127.0.0.1:8000 / 必填服务凭据 | MCP 专用配置；跨主机使用 TLS，不提供数据库密钥 |
| `MCP_PLATFORM_DATA_TIMEOUT_SECONDS` | 20 秒 | 小于外层工具调用超时；失败不回退数据库 |
| `APP_HOST/APP_PORT` | 127.0.0.1 / 8000 | 同机代理可保留 loopback；跨主机按网关要求设置 |
| `TIDB_HOST/PORT` | 127.0.0.1 / 4000 | 指向目标数据库服务 |
| `TIDB_DATABASE/USER/PASSWORD` | agentscope_platform / agentscope_app / 空 | 数据库先存在；权限覆盖实际读写范围 |
| `LLM_BASE_URL/API_KEY` | 未指定时兼容 DEEPSEEK 配置 | 内网 Chat Completions 网关；路径是否含 /v1 按网关规定 |
| `LLM_MODEL/MODELS` | 以环境为准；示例为 DeepSeek 标识 | MODEL 单值；MODELS 逗号列表、去空格去重并含默认模型 |
| `DEEPSEEK_BASE_URL/MODEL/API_KEY` | api.deepseek.com / deepseek-chat / 空 | 仅旧配置兼容，生产不应依赖外网默认 |
| `PLATFORM_RUNTIME_WORKERS` | 4 | agent-runtime/chat-runtime/chat-http 各自固定线程数量；三个池独立，结合模型/MCP并发能力 |
| `PLATFORM_RUNTIME_QUEUE_CAPACITY` | 32 | 上述各线程池分别使用此有限队列容量，满后拒绝；并非持久消息队列 |
| `PLATFORM_RUNTIME_LEASE_SECONDS` | 900 | 崩溃检测窗口与心跳相关 |
| `PLATFORM_SKILL_CACHE_ROOT` | data/skill-cache | 建议绝对路径、可写、容量监控 |
| `PLATFORM_RUNTIME_RUN_ROOT` | data/runtime-runs | 同上；用于固定资源与证据 |
| `PLATFORM_APPLICATION_ROOT` | . | 绝对部署根，用于占位符解析，不自动更改子进程 cwd |
| `PLATFORM_APPLICATION_JAR` | target/agentscope-platform-java-0.1.0-SNAPSHOT.jar | 推荐绝对路径；需与实际运行 JAR一致 |
| `RUSTFS_ENDPOINT` | http://127.0.0.1:9000 | 可达 S3 endpoint；容器 localhost 是容器自身 |
| `RUSTFS_ACCESS_KEY/SECRET_KEY` | 空 | 上传/读取权限；首次上传尝试建 bucket |
| `RUSTFS_REGION/BUCKET` | us-east-1 / agentscope-skills | 恢复对象和 DB key 对应 |
| `PLATFORM_CUTOVER_MODE` | DRAIN | 按门禁逐步调整 |
| `PLATFORM_CUTOVER_ENFORCE_READINESS` | true | 生产保持启用 |
| `PLATFORM_CUTOVER_DATABASE_BACKUP_VERIFIED` | false | 实际验证数据库恢复后标记 |
| `PLATFORM_CUTOVER_DATA_BACKUP_VERIFIED` | false | 运行数据和对象存储备份证据 |
| `PLATFORM_CUTOVER_SHADOW_VERIFIED` | false | 固定样例对照验证证据 |
| `PLATFORM_CUTOVER_LEGACY_ROUTING_VERIFIED` | false | Java/Python checkpoint 正确路由与拒绝证据 |
| `PLATFORM_CUTOVER_SECURITY_VERIFIED` | false | 管理授权、进程限制及环境隔离证据 |
| `PLATFORM_LEGACY_WORKER_ENABLED` | false | 有旧会话时经过验证的 legacy worker |
| `VITE_API_BASE_URL` | /api/v1 | 前端构建参数，不是运行时后端环境变量 |
| `VITE_API_PROXY_TARGET` | http://127.0.0.1:8000 | Vite开发代理 |

启动时通过 `--spring.profiles.active` 或进程环境变量 `SPRING_PROFILES_ACTIVE` 选择 `dev`、`sit`、`uat`、`prd-st`、`prd-lp`。`APP_ENV` 不参与 profile 选择。application 与 bootstrap 的加载和覆盖规则见 [后端分层与环境配置](BACKEND_ARCHITECTURE.md)。

dev 默认 JDBC URL 带 `useSSL=false`；非 dev 的 URL 默认使用 `sslMode=VERIFY_IDENTITY`。认证、传输加密、数据库最小权限和访问路径按目标要求配置并验证。这里只描述现状，不能把 readiness 的人工布尔值当作代码已经实现这些控制的证据。

### 11.4 数据库迁移选择

| 目标数据库状态 | 使用方式 |
| --- | --- |
| 已存在的空库 | 执行当前全量 DDL 建 25 张表 |
| 恢复交付数据 | 一致性恢复 DB 与对象，核对结构、配置、数据；不重跑全量 DDL |
| 已有数据但结构不同的库 | 先备份并比对当前 DDL，制定差异升级与恢复方案；停止受影响写入，保留记录、主键、索引和外键 |

历史 SQL 不是新环境的初始化清单，不按文件名顺序批量执行。`skill_asset_object_storage.sql` 的 ALTER 不幂等，仅对缺 object_key 的表执行；`split_relation_mcps.sql` 依赖现有工商注册和绑定，不是空库初始化配置脚本。任何删除或重命名操作均需先核对数据与引用，并准备恢复方案。

模拟种子仅用于独立演练库。旧 `seed_banking_demo.sql`、`seed_zhejiang_banks_demo.sql`、`seed_multisector_demo_relations.sql` 引用了退役混合关系表，不应在现用结构原样重跑。可选杭州种子顺序见第 11.7 节。

### 11.5 启动与同源部署

在含环境配置的部署目录启动，设置 root/JAR 为实际路径：

```bash
bash scripts/start_platform.sh
# 在另一个终端启动 MCP（先配置服务凭据）
bash scripts/start_mcp.sh
curl --fail http://127.0.0.1:8000/api/v1/health
curl --fail http://127.0.0.1:8000/api/v1/models
curl --fail http://127.0.0.1:8000/api/v1/cutover/readiness
```

生产静态站点部署 `web/dist/`，`/api/` 同源转发后端，history 回退 `index.html`。下面是同机 Nginx 配置片段示意，路径及认证/TLS由目标网关补齐：

```nginx
server {
    listen 80;
    root /srv/agentscope/web;
    client_max_body_size 128m;
    location /api/ {
        proxy_pass http://127.0.0.1:8000;
        proxy_http_version 1.1;
        proxy_buffering off;
        proxy_cache off;
        proxy_read_timeout 240s;
        proxy_send_timeout 240s;
    }
    location / {
        try_files $uri $uri/ /index.html;
    }
}
```

proxy_pass 保留 `/api/...` 路径；不要误去掉前缀。这里在整个 API location 关闭缓冲/缓存，以支持 POST SSE；也可按实际路由单独设置流式 location。所有中间网关均需禁用该接口响应缓冲并允许 text/event-stream，不能等全文完成才刷新。240 秒是覆盖应用/前端 210 秒等待的示意值，代理 read_timeout 是两次读取间隔，须按目标网关语义核对。

Builder/文件是较长同步请求，普通聊天同步接口最长等待整轮生成，SSE 可能在摘要期间暂时没有 delta；反向代理限额/超时须和应用及浏览器协调，当前没有 SSE 心跳。Session 本身为异步。服务管理工具需固定 WorkingDirectory、JAVA_HOME、环境加载、重启策略和日志路径，并分别管理平台与 MCP 两个进程；历史 stdio 快照仍需允许业务 MCP 子进程启动。部署后用 `curl -N` 或浏览器验证首段在生成完成前到达，不能仅以 HTTP 200 验收流式代理。

### 11.6 切换门禁

| 模式 | 新 Java Session |
| --- | --- |
| DRAIN / SHADOW / ROLLBACK | 拒绝，返回 409 cutover_blocked |
| CANARY | readiness 对应项通过后允许；流量比例由外部网关控制 |
| FULL | shared 验证项通过且 legacy running/waiting/recoverable-failed 排空后允许 |

SHADOW 不意味着当前 HTTP API 自动执行双跑；CANARY 不会自动分配百分比；ROLLBACK 不会把 Java checkpoint 转为 Python。详细流程、legacy 隔离和回退见 [`PHASE5_CUTOVER_RUNBOOK.md`](PHASE5_CUTOVER_RUNBOOK.md)。门禁主要检查工作流会话创建（包括聊天 @ 分支），不能把它视为封锁全部写接口、普通聊天或 debug 模型调用的全局开关。

### 11.7 可选模拟演练的导入顺序

仅在独立演练库、明确需要模拟样本时导入；不能作为生产数据初始化步骤。

1. 当前 25 表结构就绪后执行 [`seed_hangzhou_bank_credit_demo.sql`](../scripts/sql/seed_hangzhou_bank_credit_demo.sql)，建立 2026-09-30 四客户批次。
2. 按需执行 [`seed_hangzhou_multisector_demo.sql`](../scripts/sql/seed_hangzhou_multisector_demo.sql)，扩充跨行业样本。
3. 准备目标 Agent、主控及五项能力包，发布并绑定确认使用的版本与 MCP；历史 v5 演练样例可参考保留模板，当前 v6 未经发布绑定不会自动生效。更换银行需同步改流程、任务与数据范围。
4. 构建 JAR 后，在仓库根目录运行下面的只读核验，java 需指向 JDK 17：

```bash
python3 scripts/verify_bank_credit_mcp.py
python3 scripts/verify_hangzhou_multisector_mcp.py
```

核验脚本固定使用 target/ JAR、模拟编码/日期及金额断言，不适用于无样本生产库。它们只读数据库、不启动 Agent/LLM，但会在本地 data/ 保存结果。四客户种子只写银行台账，不包含星澜工商/业务关系；完整关系演练还需迁移现用两张关系表的数据，不能重跑旧混合表种子补齐。

切换门禁通过后，任务输入参考 [`星澜演练`](HANGZHOU_BANK_DEMO_TASK.md) 和 [`跨行业演练`](HANGZHOU_MULTISECTOR_DEMO.md)。真实机构/企业名称不使模拟关系、金额或身份成为真实证据。

<a id="verification"></a>
## 12. 验证与交付验收

### 12.1 常规验证与测试地图

文档改动核对路径、接口、参数和示例即可；Java/前端功能增量按受影响规则运行测试，并执行既有提交检查。默认测试不证明真实模型、目标 TiDB、对象存储与网关均可用。

| 修改范围 | 可参考的现有测试 |
| --- | --- |
| HTTP 契约 | `QueryApiContractTest`、`CommandApiContractTest`、`RuntimeApiContractTest`、`SkillPackageApiContractTest`、`CutoverApiContractTest`、`ChatApiContractTest` |
| 聊天后端 | `ChatServiceTest`（历史持久化、幂等冲突、失败重试、并发、过期、任务关联、部分正文）；`ChatContextAssemblerTest`（压缩与失败历史排除）；`GeneralChatModelTest`（本地模拟网关的历史/流式适配） |
| 健康/模型 | `HealthControllerTest`、`HealthResponseJsonTest`、`OpenAIModelConfigurationTest`、`SessionModelSelectionTest` |
| 角色/依赖校验 | `PlatformCommandServiceValidationTest`、`SkillBuilderCommandServiceTest` |
| workflow | `WorkflowManifestValidatorTest`、`WorkflowGuardTest` |
| Agent 事件/调度/检查点 | `AgentScopeRuntimeStreamingTest`、`SessionExecutionCoordinatorTest`、`RuntimeStateCodecTest`、`RuntimeJournalServiceTest` |
| 人工契约 | `HumanInteractionContractServiceTest`、前端 `review.test.js`、`HumanReviewPanel.test.js`、共享 fixture |
| SKILL/资源 | `LoadPinnedSkillToolTest`、`SkillPackageMaterializerTest`、`SkillArchiveCodecTest`、`SkillMarkdownSupportTest`、`SkillObjectStorageTest` |
| MCP | `McpClientFactoryTest`、`McpArgumentsTest`、`BusinessMcpToolSchemaTest`、`BusinessMcpStdioIntegrationTest`、`BusinessMcpHttpIntegrationTest` |
| 银行业务 | `CustomerRelationServiceTest`、`BusinessFundRelationServiceTest`、`RiskExposureServiceTest`、`BankCreditScreeningServiceTest` |
| 前端任务 | `SessionsView.test.js`、`useSessionPolling.test.js`、`RunProgressPanel.test.js`、API client/modules tests |
| 前端聊天 | `ChatView.test.js`（无 Agent、显式 @、邮箱、网络失败 UUID、URL 历史、accepted/delta、失败片段重试）；`api/stream.test.js`（UTF-8 分片、CRLF、多事件、错误 JSON） |
| 普通 E2E | `web/e2e/navigation.spec.js`、`human-review.spec.js`、`task-progress.spec.js`、`chat.spec.js`，使用 API 模拟与 Chrome |

聊天功能的定向本地验证命令（模型网关为测试替身，未连接真实模型；真实 TiDB 测试另有开关）：

```bash
mvn -Dtest=ChatApiContractTest,ChatServiceTest,ChatContextAssemblerTest,GeneralChatModelTest test
pnpm --dir web exec vitest run src/views/ChatView.test.js src/api/stream.test.js
pnpm --dir web exec playwright test e2e/chat.spec.js
```

定向测试用于定位改动，不替代功能提交时的 clean verify、前端 test/build 和受影响 E2E。覆盖报告失效、跨页面审核或特殊模型窗口的新行为，应增加相应场景测试，不能仅因上表列出组件便认为所有边界都已覆盖。

### 12.2 可选真实集成测试

以下开关默认关闭；在专用验收环境配置完成后运行，不应因为名称含 test 就视为纯本地无副作用。

```bash
RUN_TIDB_INTEGRATION_TESTS=true mvn -Dtest=ExistingTidbCommandIntegrationTest test
RUN_RUSTFS_INTEGRATION_TESTS=true mvn -Dtest=RustFsStorageIntegrationTest test
RUN_DEEPSEEK_INTEGRATION_TESTS=true mvn -Dtest=RealSkillBuilderSmokeTest test
RUN_TIDB_BROWSER_INTEGRATION_TESTS=true mvn -Dtest=HumanReviewTidbMcpIntegrationTest test
RUN_CHAT_TIDB_INTEGRATION_TESTS=true mvn -Dtest=ChatTidbIntegrationTest test
pnpm --dir web test:e2e
```

| 测试 | 依赖与副作用 |
| --- | --- |
| ExistingTidbCommandIntegrationTest | 真实目标 DB，业务事务测试回滚；对象写入不随 DB自动回滚 |
| RustFsStorageIntegrationTest | 真实 S3，可能留下少量验证对象 |
| RealSkillBuilderSmokeTest | 名称/开关保留 DeepSeek，实际使用统一模型工厂；真实推理调用，DB业务记录回滚 |
| HumanReviewTidbMcpIntegrationTest | 真实 Java HTTP/TiDB/三个 stdio MCP、前端依赖、Chrome、5174 端口；创建临时会话再清理；捕获调度入口而不调用真实模型 |
| ChatTidbIntegrationTest | 真实随机端口 Java HTTP/TiDB；需当前 DDL 定义的聊天表、有效模型目录和已配置 active 主控 Agent；mock ChatModel、协调器及启动恢复，不调用真实模型/MCP；验证历史/幂等/关联报告、首段落库及断连后保存；创建临时聊天/任务后清理 |
| BusinessMcpPythonParityIntegrationTest | 可选旧 Python 项目和 venv；缺失时跳过，不是本 Java交付运行前置条件 |
| 普通 pnpm E2E | API模拟，不证明真实 Java/MCP/模型链路；需要可用 Chrome |

人审浏览器测试强制中止可能绕过清理，临时任务标题为 `human-review-tidb-mcp-` 前缀。先确认用途再清理，不按前缀误删生产数据。

ChatTidbIntegrationTest 在测试进程中设 FULL 且关闭 readiness 强制，仅为了测试创建链；不能将这一配置带入生产。测试任务输入有 `chat-integration-test:` 标识，清理顺序为自己创建的 Conversation（级联消息），再其关联 Session。强制中止可能留下临时数据，应按实际记录 ID 核对后清理。测试人工写入完成报告，不证明真实 Agent 能完成该分析。

### 12.3 内网验收用例和通过标准

| 验收步骤 | 通过标准与证据 |
| --- | --- |
| 源码离线构建 | 目标 JDK/Node/pnpm 下 clean verify、前端 test/build通过；产物和提交号留存 |
| 健康检查 | DB连通；模型 configured 字段与实际配置一致；健康成功不代替后续测试 |
| 配置读取 | SKILL/Agent/MCP/Session列表与预期配置一致，无真实密钥正文 |
| 模型清单 | 默认模型与候选清单正确；非法任务模型 422，合法选模固定在新任务 |
| 聊天结构及普通问答 | 两张 jng_chat 表、索引及外键与当前 DDL 一致；无 Agent 时可多轮对话，刷新 URL 后历史一致，模型切换按每轮生效 |
| 聊天幂等与恢复 | 同 UUID 同请求只生成一次；改请求 409；同对话并发新轮 409；失败最后一轮原 UUID 可重试，旧轮已有后续消息则 409 |
| 流式代理与部分失败 | 首段在模型结束前显示并可从 GET 读到；complete 中 failed 正确呈现；断连后 GET 能读到已保存/最终回复，旧轮不覆盖新轮 |
| 聊天 @ 与报告追问 | 普通正文/邮箱不启动任务；显式 @ 只建一任务并沿用门禁；卡片审核/retry 生效，成功报告回填，下一轮普通对话能引用报告 |
| 长历史与任务迟到 | 超预算触发摘要且完整历史保留；迟到报告失效已覆盖摘要；目标模型实际窗口、延迟、代理超时满足验收要求 |
| 三个MCP | 每个连接测试返回预期工具；业务无匹配、路径、日期/币种口径可核验 |
| 完整SKILL资产 | 五能力+主控包齐全、资源checksum正确、版本与依赖完整 |
| 附件往返 | 上传文本/二进制，下载字节校验一致；ZIP导入/导出资源完整 |
| 默认门禁 | DRAIN创建Session为409；readiness阻断项和证据吻合 |
| 真实新任务 | 门禁完成后新Session；阶段依次推进、结果完整、终态才交付；查看固定版本 |
| 人工审核 | 正常确认/修改/排除；非法422保留pending；重复409；retry不消费确认标记 |
| 人工续跑失败 | 可控故障后回到waiting_human，原交互可再次提交；新Run记录错误 |
| 普通失败恢复 | 有检查点的failed可重试；不同runtime/错误版本被拒绝；模型/绑定沿用快照 |
| 版本升级 | 新Session使用新绑定，旧Session仍使用原版本；软删除后旧任务能读取资源 |
| 重启与故障 | 过期Java任务启动扫描、旧worker完成不覆盖新状态；队列满行为有记录 |
| 生产接入控制 | 身份/管理授权、stdio限制与环境隔离验证；存储/数据库传输按内网要求验收 |
| 备份恢复 | DB、bucket对象、配置与运行数据一致恢复；抽样下载、固定版本任务可继续 |

健康接口只检查数据库及模型配置存在性，不真实推理、不验证 bucket/MCP 连通，也不检查全部迁移结构和切换证据。验收结果必须来自目标环境，不能引用原开发环境行数或“已绑定”记录代替。

<a id="operations"></a>
## 13. 日常维护与故障定位

### 13.1 从任务 ID 开始定位

依次读取 `GET /sessions/{id}` 的 status、current_stage、model_name、last_run_error、pending_interaction、stage_results、events；关联 `jng_agent_session → jng_agent_run → jng_agent_run_event`，再查 interaction 或固定资源。日志以 Session ID/Run ID 关联。

受控只读 SQL 示例（将占位 UUID 替换为实际任务 ID）：

```sql
SELECT id, agent_id, status, current_stage, updated_at,
       JSON_UNQUOTE(JSON_EXTRACT(state_json, '$.runtime')) AS runtime,
       JSON_EXTRACT(state_json, '$.version') AS checkpoint_version
FROM jng_agent_session WHERE id = 'SESSION_UUID';

SELECT id, run_type, model_name, status, error_message, created_at, updated_at
FROM jng_agent_run WHERE session_id = 'SESSION_UUID'
ORDER BY created_at DESC, id DESC;

SELECT id, status, tool_name, tool_call_id, created_at, responded_at
FROM jng_human_interaction WHERE session_id = 'SESSION_UUID'
ORDER BY created_at DESC;

SELECT sequence_no, event_type, payload_json, created_at
FROM jng_agent_run_event WHERE run_id = 'RUN_UUID'
ORDER BY sequence_no;
```

不要直接 UPDATE state_json/runtime/status 修复任务。先区分配置、资源、模型、工具、workflow 或检查点问题，然后采用现有 retry/respond、新任务或经评审的数据修复方案。

聊天故障先用 conversation_id 和 request_id 定位，GET `/conversations/{id}` 会回填/修复状态；确需只读观察时查询以下 SQL（替换占位符），@ 任务再沿 task_session_id 使用上面的工作流查询：

```sql
SELECT id, title, model_name, summary_through,
       active_request_id, active_since, updated_at
FROM jng_chat_conversation WHERE id = 'CONVERSATION_UUID';

SELECT id, sequence_no, role, request_id, agent_id, task_session_id,
       model_name, status, error_message, CHAR_LENGTH(content) AS content_chars
FROM jng_chat_message WHERE conversation_id = 'CONVERSATION_UUID'
ORDER BY sequence_no;
```

日志 `Chat generation failed for conversation ...` 仅记录对话 ID 和异常类，用户收到通用错误；定位网关失败需关联模型服务日志，不能期待消息 error_message 包含供应商原始异常。上述 SQL 避免展开客户正文，确需读正文/摘要时按受控环境流程处理。

### 13.2 常见问题定位表

| 现象 | 检查入口 | 处理方向 |
| --- | --- | --- |
| 新建任务 409 cutover_blocked | readiness mode/blockers | 按真实证据处理门禁；不要仅关闭 enforcement |
| 健康 503 | DB服务、连接参数、权限、日志 | 健康成功后仍检查表结构/模型/MCP |
| LLM key 未配置 / 401 | PlatformProperties有效配置、启动目录、环境优先级 | 新网关必须配新key；改后重启 |
| 选模 422 | /models、LLM_MODELS | 清单应为网关真实模型标识；旧任务不自动换模 |
| 聊天接口 503 / 表不存在 | jng_chat 两表、当前 DDL、DB权限 | 比对结构并手工升级；健康 UP 不证明聊天表已存在 |
| 普通回复失败/超时 | 消息 status/error_message、conversation 日志、chat-runtime 队列、网关 | 核对 90/100/180 秒各层限制；摘要也会消耗时间；先 GET，再原 UUID 重试最后失败轮 |
| 聊天 409 / 一直生成中 | active_request_id/active_since、request_id payload、新消息顺序 | 同 UUID 不改正文/Agent/模型；五分钟过期由详情读取触发；不能直接清 active 字段冒充取消 |
| SSE 200 但无逐段文本 | 响应类型、delta、代理缓冲、网关 streaming、模型适配器 | 关闭中间代理缓冲；摘要阶段暂时无 delta；默认 ChatModel.stream 是单段输出，需覆盖实时实现 |
| SSE complete 但回复失败/任务未结束 | messages.status/error_message、task.status | complete 是协议完成；failed 消息重试与工作流卡片 retry/respond 分别处理 |
| @ 任务报告不回填/追问内容旧 | task_session_id、任务状态、report_generation/output_text、summary_through | 先刷新详情；核对报告编码和摘要失效；生成中的答复不会因报告迟到自动重写 |
| MCP 缺环境变量 | test API错误中变量名、env_refs | 变量值非空；引用值是变量名，不是密钥 |
| HTTP MCP无法连接 | MCP进程8001、endpoint、Bearer变量引用、Origin、平台测试API | 先验MCP health与三条连接；旧任务可能仍用stdio快照 |
| MCP无法启动或stdio超时 | JDK/JAR/root、子进程stderr、启动cwd | 同一JARmode正确；旧占位符去除；不污染stdout |
| 工具在Server有但模型看不到 | 服务/Agent白名单、Session快照 | 修订配置并新建Session；空名单语义需核对 |
| 升级绑定后旧任务不变 | binding_snapshot/workflow_spec | 这是固定快照设计；新建任务验收新版 |
| 模型提前输出、未推进 | WORKFLOW_GUARD_CONTINUATION、unmet requirements | 检查缺工具/人审/阶段输出，纠正主控；不要直接跳阶段 |
| no_match被当成故障 | data_gaps/tool_errors、ReviewIssueClassifier | 空查询归数据缺口，保留不确定性；不能推出无风险 |
| 人工422 | detail.code/message、response、schema fixture | 修正契约；pending未消费，可重提 |
| 人工409 | Session/Interaction状态 | 刷新核对是否已被处理，不反复强制提交 |
| 续跑失败又待人工 | 最新Run错误、pending interaction | 先修复失败依赖再用同一交互响应 |
| retry409 | Session是否failed、terminal、Java envelope | 缺检查点/不兼容不能直接retry；必要时创建新任务 |
| Session长期running | Run/session updated_at、心跳、worker日志 | 区分真实执行、队列等待和失联；启动扫描仅处理过期Java |
| 队列满/创建报错 | Session列表、RUN_ERROR、线程池配置 | 避免重复建任务；评估并发/依赖容量后调参 |
| 附件503/校验失败 | S3配置、bucket、object_key、checksum | DB+对象一致恢复；不重写历史引用伪装成功 |
| 缓存checksum不符 | .package-checksum/.snapshot.json、权威DB/S3 | 在停止相关执行后隔离损坏缓存，再按固定资产重建 |
| ZIP413/422 | 文件/解压限额、SKILL frontmatter、路径 | 修正包；不绕开路径/符号链接检查 |
| SKILL删除409 | detail.agents、当前绑定 | 先换绑/解绑；历史Session资产仍保留 |
| 前端刷新404 | 代理history回退 | 页面回index.html；API不能误回HTML |
| 浏览器请求超时但任务继续 | Session真实状态、proxy/client超时 | timeout不是取消；先刷新确认再操作 |
| 时间错位 | DB session timezone、JVM、无Z串、formatTime | 按UTC存取验证，不通过前端随意加减8小时补丁 |

### 13.3 备份、升级和回退

至少备份一致性数据库、bucket、目标配置、运行数据和对应 JAR/静态产物，密钥单独管理。对象存储引用、不可变版本和运行快照必须同时可恢复。

升级前记录当前提交、配置和绑定，评估未完成 Session/SDK checkpoint 及 chat active 生成；必要时排空对应入口。工作流 cutover 不阻断普通聊天。升级包后先验 health/readiness、数据库结构、聊天、MCP和资源，再用新Session验业务。修改 SDK 或工具语义时，要专门验证旧 checkpoint 与旧快照恢复。

配置回退通过将新任务绑定指回旧已发布版本实现；已有任务仍属于它创建时的运行快照。ROLLBACK只冻结新JavaSession；已经创建的Java任务仍由Java维护。数据库有不可逆DDL时，代码回退不等于数据可回退，必须使用预先准备的恢复方案。

运行目录、事件和聊天消息表会增长，当前无自动保留期/GC/归档机制。备份包含 jng_chat_conversation/jng_chat_message 的完整正文、摘要、状态及任务关联；摘要不是历史备份的替代品。恢复后 active 超过五分钟需通过详情读取修复，不会自动重发推理。接手方需定义容量监控、日志脱敏、保留期限与可恢复历史窗口；不能单独删资源表/对象而破坏旧Session，也不能忽略聊天任务外键直接清任务。

<a id="handover"></a>
## 14. 交接清单与待完善事项

### 14.1 团队接手顺序

1. 核对交付提交和源码目录，完成目标环境离线构建。
2. 用本地/测试库跑通列表、普通聊天/SSE/原UUID重试、SKILL ZIP、三MCP、模型和一个最小workflow；核对聊天与分析任务两条链路。
3. 走完真实人审422/409/续跑失败恢复和普通retry，理解检查点链。
4. 导出并核对银行主控和五能力完整包、Agent绑定、MCP变量引用。
5. 完成目标认证、管理授权、stdio执行限制/环境隔离与备份恢复，再依据证据开启新任务。
6. 按第10章完成一个“小SKILL版本扩展”和一个“小MCP查询扩展”，并从聊天 @ 调用再追问报告，验证接手方能够沿原范式维护。

### 14.2 交付记录模板

以下待填写项由交付人与接收人共同确认，不以本文日期自动视为通过。

| 项目 | 目标记录 |
| --- | --- |
| 交付提交号 / 标签 | 待填写 |
| 后端JAR名称 / SHA-256 | 待填写 |
| 前端dist包 / SHA-256 / 构建API前缀 | 待填写 |
| JDK / Maven / Node / pnpm / OS / CPU | 待填写 |
| 内部Maven/npm镜像或缓存位置 | 待填写 |
| DB实例 / 结构基线 / 已执行迁移 | 待填写，不记录密码 |
| 聊天表结构 / 流式网关 / 幂等与断连恢复验收 | 待填写，记录两表结构及目标环境验证证据 |
| S3 endpoint / bucket / 对象迁移校验 | 待填写，不记录密钥 |
| 主控 / 五能力完整包与版本UUID | 待填写 |
| Agent / MCP配置与白名单清单 | 待填写 |
| 模型网关 / 默认模型 / 选模清单 | 待填写，不记录token |
| WorkingDirectory / 服务管理 / 日志 / 运行路径 | 待填写 |
| 认证 / 管理授权 / stdio隔离验收证据 | 待填写 |
| 未完成Java/legacy会话与责任归属 | 待填写 |
| 备份恢复证据 / readiness结果 | 待填写 |
| 测试和业务验收结果 / 未通过项 | 待填写 |
| 内网维护负责人 / 需求与故障受理方式 | 待填写 |

### 14.3 后续工作项及现有复用边界

| 工作项 | 当前状态 | 接手开发应复用/补充 |
| --- | --- | --- |
| 内网身份与管理员权限 | 未实现；聊天没有用户归属，列表/ID读取不按用户隔离 | 在现有HTTP/API边界接入统一身份和授权，覆盖聊天/任务读写、MCP管理、发布、删除；补所属用户数据与迁移 |
| stdio可执行限制与环境隔离 | 未完整实现 | 扩展McpClientFactory/部署控制，验证子进程不可继承无关模型/存储密钥 |
| 新人工交互类型 | 目前单一客户关系v1 | 复用external-tool检查点链，增加版本化契约和前端分派 |
| 绑定版本发布状态校验 | 写入层目前仅排除deleted，运行读取要求published | 补齐PlatformCommandService/Repository校验与测试，沿原绑定事务处理 |
| Python/文件生成 | runner设计阶段 | 复用固定资源、materializer、对象存储；新建隔离执行器或可信MCP |
| 高并发/多实例调度 | 有DB认领/心跳，有限本地线程池 | 增加可靠调度与跨实例验收；不能认定目前是完整HA任务系统 |
| 持续恢复/监控告警 | 启动时扫描，无持续调度扫描 | 增加基于状态/租约的监控与受控恢复，保留旧worker保护 |
| 大量任务/事件浏览 | 最近100 Session、最新Run事件、轮询 | 新分页/事件增量查询时保持API兼容和前端取消逻辑 |
| 大量聊天/流式恢复 | 最近100 Conversation、详情全量消息/逐条任务查询；无 SSE event ID/续传 | 复用 ChatRepository、requestEvents、UUID 幂等；分页/断点续传需新增契约，不能把摘要当查询分页 |
| 聊天审计与摘要精度 | 当前有完整正文及最新摘要，无摘要版本/逐请求推理审计；字符预算 | 增加可追溯记录与模型实际 token 窗口验收；保持迟到报告失效规则 |
| 审计与用户归属 | runtime user固定platform，chat 表无所属用户 | 身份和多用户权限需跨Conversation/Session/Run/interaction梳理，不能只改前端 |
| 资源GC/保留期 | 未实现自动清理 | 扫全部历史引用，定义恢复窗口与对象保留策略 |
| 真实银行数据接入 | 当前含模拟服务说明/样本 | 统一更新数据源、口径、来源与模拟标识，不改运行基础链 |

### 14.4 后续文档维护

变更接口时同步本手册路由/DTO说明与契约测试；变更聊天时同步摘要/幂等/超时/SSE/任务回填和前端恢复规则；变更工作流/工具时同步复用地图、SKILL示例和门禁语义；变更数据库时同步全量DDL、迁移和表结构文档；变更运行配置时同步 `.env.example` 与部署指南。正文保持当前实现说明，提交号和目标验收结果记录在交付清单中，不把开发过程流水写入功能说明。

开发规范、内网迁入、MCP 注册、附件与 Python 接入统一维护在本手册第 2、6、8、10、11 章。独立专项资料：[`TiDB结构`](TIDB_SCHEMA.md)、[`切换手册`](PHASE5_CUTOVER_RUNBOOK.md)、[`银行口径`](BANK_PUBLIC_OPINION_SCREENING.md)、[`前端维护`](../web/README.md)。
