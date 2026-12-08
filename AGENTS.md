# 项目开发约定

本文件约定当前 Java 项目的开发、数据库变更和交付规则。
当前架构与部署依据见 `README.md`、`docs/PROJECT_HANDOVER.md` 和 `docs/TIDB_SCHEMA.md`。

## 技术栈与目录

- 后端：Java 17、Spring Boot 3.5.6、AgentScope Java 2.0.3；源码在 `src/main/java`，测试在 `src/test/java`。
- 前端：Vue 3、JavaScript、Vite、Pinia；源码在 `web/src`，浏览器测试在 `web/e2e`。
- 数据库：复用现有独立 TiDB 数据库 `agentscope_platform`，使用 MyBatis-Plus XML Mapper 和 Spring 事务。
- 不添加启动时自动建库、建表或迁移；不启用 Hibernate/JPA DDL、Flyway 或 Liquibase。

## 后端分层与可维护性

- 简单查询使用 MyBatis-Plus Wrapper，仅复杂查询逻辑在 Mapper XML 中维护。XML 查询的 Mapper 方法须声明具体入参类型，禁止使用 `Map` 传参。
- 手写 SQL 和自定义结果映射集中在 `src/main/resources/mapper`，禁止 Java 内 SQL 与 JDBC ResultSet 映射。
- 方法名应准确表达方法的功能。
- 通过事件或异步方式调用的方法，须在方法注释中标明触发事件或异步执行方式。
- DTO、Service、Repository、Mapper、Entity 和查询投影按包隔离；统一异常和中文消息分别在 `common.exception`、`common.constant`。
- 生产类和方法维护注释，关键逻辑添加代码注释；日志使用 SLF4J，依赖通过 `@RequiredArgsConstructor` 注入。
- 平台与独立 MCP 均提供 dev、sit、uat、prd-st、prd-lp 配置，bootstrap 通过 application 显式导入。

## 数据库表名与迁移

- `bsg_`：业务事实、业务文档和业务分析结果。
- `pmg_`：参数、管理配置和资源绑定。
- `jng_`：运行、会话、消息、事件、过程产物及其他流水；普通聊天同样遵守此规则。
- 不启用会创建无前缀表的 SDK 持久化功能。
- 结构变更新增 `scripts/sql/migrations/Vxxxx__*.sql`，同时更新全量 `scripts/sql/tidb_schema.sql`
  与结构文档；不要修改已执行的历史迁移或复用迁移编号，不能仅凭目录中现存文件推断编号可复用。
- 重命名通过迁移保留原数据、主键、索引和外键，禁止删表重建。TiDB DDL 不属于业务事务；
  失败后先核对实际结构再恢复，不能盲目重复执行。
- 手工升级要说明适用结构、执行顺序及后端版本；本地执行记录不能当作其他环境已经升级。

## 智能体与聊天架构

1. 每个智能体绑定一个总控 `orchestrator` SKILL 和零个或多个 `capability` SKILL。
   业务阶段和流程来自总控 SKILL 的 `workflow` 声明，不硬编码为 Java 业务 DAG。
2. 已发布 SKILL 的类型与版本不可变；修改创建新版本，已有智能体绑定与任务快照保留原版本。
3. SKILL 描述工具用法，不授予权限；MCP 权限由智能体绑定和工具白名单决定。
   创建或更新智能体前校验 SKILL 类型、MCP 依赖、可用工具和服务状态。
4. 运行时只加载当前智能体绑定的 MCP，不能给所有智能体全局挂载业务工具。
5. 人工检查点返回前保存 SDK 状态、交互、消息、运行和事件；恢复使用保存的检查点。
   不兼容的 Python 状态不能作为 Java 检查点直接恢复。
6. 通用阶段产物存入 `jng_agent_stage_result`，业务含义来自 SKILL，不增加领域专用列。
7. 用户没有显式选择 `@` 智能体时进行带持久化历史的普通 LLM 对话；普通聊天不依赖 SKILL/MCP。
   显式选择只作用于本轮，下一轮默认恢复普通聊天。接口保持 snake_case 契约。

## MCP、配置与数据

- 密钥只通过环境配置注入；MCP 行保存 `env_refs_json`、`header_env_refs_json` 等变量名引用，
  不保存明文密码、token 或 API key。不得将凭据输出到源码、日志、提示词或版本库。
- 保留服务端和智能体工具白名单；工具不可用时不能认为 SKILL 依赖已满足。
- MCP 测试在成功和失败路径均关闭客户端；连接和供应商差异集中在配置及适配层。
- 模拟关系和风险敞口必须保留模拟来源标记及用户可见提示，不能呈现为真实关系或金融结论。
- 不覆盖历史快照、报告或已有聊天；清理测试数据只能处理本次测试创建的记录。

## 验证与交付

- 后端使用 Java 17 执行 `mvn verify`，包含 Checkstyle 与单元测试。
- 前端在 `web` 执行 `pnpm test`、`pnpm build`；涉及导航或交互时执行相关 `pnpm test:e2e` 并检查页面。
- 数据库 SQL 变更核对实际 TiDB 表、行数、索引与外键；聊天集成测试用
  `RUN_CHAT_TIDB_INTEGRATION_TESTS=true mvn -Dtest=ChatTidbIntegrationTest test`，先确认目标为本地开发库。
- 保留其他人的未提交修改；`.env.local`、运行数据、日志、构建产物和依赖不纳入版本控制。
- 除非用户要求，不提交或推送。
