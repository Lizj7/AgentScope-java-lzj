# AgentScope Platform Java

本仓库用于将现有 AgentScope Python 平台重构为 Java 17、Spring Boot 3.x 和
AgentScope Java 2.0.3。

## 当前阶段

当前正在实施“阶段 5：切换”，默认处于 fail-closed 的 `DRAIN`，尚未进入灰度或全量。
阶段 4 的两个业务 MCP 已由 Java 实现。工程继续复用现有 TiDB 数据库：

- 不创建数据库；
- 不包含 Flyway 或 Liquibase；
- 不启用 Hibernate/JPA DDL；
- `spring.sql.init.mode=never`；
- 不执行 DDL 或数据迁移；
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

阶段 5 新增 `GET /api/v1/cutover/readiness` 和 `DRAIN/SHADOW/CANARY/FULL/ROLLBACK`
门禁。默认 `DRAIN` 拒绝创建新 Java Session；只有备份、影子、路由、安全和 legacy 排空条件
满足后才允许灰度或全量。运行步骤和当前阻断项见 `docs/PHASE5_CUTOVER_RUNBOOK.md`，对抗性
审查结果见 `docs/PHASE5_ADVERSARIAL_REVIEW.md`。

阶段 3.5 补齐了原前端依赖的全部 Skill Builder 写接口：

- `POST /api/v1/skill-builder/sessions`
- `POST /api/v1/skill-builder/sessions/{id}/messages`
- `PUT /api/v1/skill-builder/sessions/{id}/draft`
- `POST /api/v1/skill-builder/sessions/{id}/assets`
- `DELETE /api/v1/skill-builder/sessions/{id}/assets/{assetId}`
- `POST /api/v1/skill-builder/sessions/{id}/publish`
- `POST /api/v1/mcp-servers/{id}/test`

Builder 使用独立、无业务 MCP 的 DeepSeek 模型调用，发布时复用现有 workflow 校验、不可变
SKILL v1、资源快照和 MCP 依赖规则。资源只允许安全目录下的 UTF-8 文本，单文件最大 1 MB；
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
- `mcp`：后续阶段的客户关系与风险敞口 MCP 能力。

## 本地运行

Java 环境必须是 JDK 17、Maven 3.9+。应用读取当前目录中被 Git 忽略的
`.env.local`，也可以直接使用环境变量。首次配置可复制 `.env.example` 后填写本地值。

```bash
mvn clean verify
mvn spring-boot:run
```

默认测试验证 API 契约、事务、版本不可变性、工作流门禁、Java 状态隔离和 SKILL 快照。
需要对现有 TiDB 执行会自动回滚的集成测试时运行：

```bash
RUN_TIDB_INTEGRATION_TESTS=true mvn -Dtest=ExistingTidbCommandIntegrationTest test
```

需要额外验证真实 DeepSeek Builder 调用时，可运行下列回滚集成测试；测试不会保留 Builder
会话或 SKILL 数据：

```bash
RUN_DEEPSEEK_INTEGRATION_TESTS=true mvn -Dtest=RealSkillBuilderSmokeTest test
```

也可以执行 `mvn package` 后运行
`java -jar target/agentscope-platform-java-0.1.0-SNAPSHOT.jar`。

健康检查地址：<http://127.0.0.1:8000/api/v1/health>。

配置示例见 `.env.example`。禁止提交真实密码或 API Key。
