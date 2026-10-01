# AgentScope Platform Java

本仓库用于将现有 AgentScope Python 平台重构为 Java 17、Spring Boot 3.x 和
AgentScope Java 2.0.3。

## 当前阶段

当前已完成“阶段 2：配置写路径”。工程继续复用现有 TiDB 数据库：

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

阶段 2 已实现的配置写接口：

- `POST /api/v1/skills`
- `POST /api/v1/skills/{id}/versions`
- `POST /api/v1/mcp-servers`、`PUT /api/v1/mcp-servers/{id}`
- `POST /api/v1/agents`、`PUT /api/v1/agents/{id}`
- `PUT /api/v1/agents/{id}/skills`

已发布 orchestrator SKILL 必须包含合法的 `workflow` YAML frontmatter。版本内容只允许
新增，使用 SKILL 行锁串行分配版本号；Agent 写入前会校验 SKILL 角色、MCP 依赖、服务状态
和工具白名单。MCP 配置只接受环境变量名引用，不接受明文密钥。阶段 2 仍不接管 Agent
运行流量，MCP 连接测试和 AgentScope Java 执行属于后续阶段。

## 工程结构

这是一个单 Maven 模块、单 Spring Boot 服务。所有后端代码统一位于
`src/main/java/com/agentscope/platform`，通过 package 保持职责边界：

- `api`：HTTP API、DTO 和统一异常响应。
- `config`：Spring Boot 配置映射。
- `domain`：纯 Java 领域模型和端口。
- `persistence`：TiDB/MySQL 数据访问适配器。
- `workflow`：声明式工作流 frontmatter 解析和图校验。
- `runtime`：后续阶段的 AgentScope Java、MCP、SKILL 快照和运行事件适配。
- `skillbuilder`：后续阶段的对话式 SKILL 创建器。
- `mcp`：后续阶段的客户关系与风险敞口 MCP 能力。

## 本地运行

Java 环境必须是 JDK 17、Maven 3.9+。应用会按顺序尝试读取当前目录的
`.env.local` 和原 Python 仓库的 `../AgentScope_project/.env.local`，也可以直接使用环境变量。

```bash
mvn clean verify
mvn spring-boot:run
```

默认测试使用内存数据库验证事务、版本不可变性和并发版本号。需要对现有 TiDB 执行会自动
回滚的阶段 2 集成测试时运行：

```bash
RUN_TIDB_INTEGRATION_TESTS=true mvn -Dtest=ExistingTidbCommandIntegrationTest test
```

也可以执行 `mvn package` 后运行
`java -jar target/agentscope-platform-java-0.1.0-SNAPSHOT.jar`。

健康检查地址：<http://127.0.0.1:8000/api/v1/health>。

配置示例见 `.env.example`。禁止提交真实密码或 API Key。
