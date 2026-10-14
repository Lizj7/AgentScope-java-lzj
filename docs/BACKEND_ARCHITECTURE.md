# 后端分层与环境配置

后端使用 Java 17、Spring Boot 3.5.6、AgentScope Java 2.0.3、MyBatis-Plus 3.5.12 和 Lombok。
本次重构替换数据库访问实现，沿用已有表、主键、历史数据、事务和 snake_case 接口；错误文案改为中文。
没有数据库结构变更，不需要执行迁移 SQL。

## 包职责

| 包/目录 | 职责 |
| --- | --- |
| `api`、`api.internal` | 公开接口、内部数据接口、HTTP 参数与访问控制 |
| `dto` | 接口请求与响应对象，维持 snake_case JSON 契约 |
| `service` | 业务规则、事务、聊天及运行日志协调 |
| `persistence.repository` | 调用 Mapper，组合查询结果和固定版本快照 |
| `persistence.mapper` | MyBatis Mapper 接口，单表实体通过 `BaseMapper<Entity>` 绑定 |
| `persistence.entity` | 单表的一行数据，供同名 `BaseMapper<Entity>` 和单表 XML 查询复用；表与字段显式映射 |
| `persistence.projection` | `*Projection` 查询结果：联表、跨表合并、别名与计算字段，不用于表写入 |
| `persistence.support` | JSON 数据转换与可空命名参数绑定 |
| `resources/mapper` | 查询、更新、行锁、动态筛选、集合参数及结果映射 XML |
| `common.exception` | 项目异常类及统一 HTTP 异常响应 |
| `common.constant` | 中文错误文案、状态、角色、SKILL 类型、传输方式和边界值 |
| `config` | Spring 组件装配、事务模板、配置绑定与客户端初始化 |
| `runtime`、`workflow` | SDK 执行、检查点、工具和 SKILL 工作流声明解析 |
| `mcp` | 业务服务和工具协议适配；平台内调用 Repository |
| `com.agentscope.mcp` | 独立 MCP 进程，仅通过 HTTP 调用平台数据接口 |

依赖方向为 `Controller → Service → Repository → Mapper/XML → TiDB`。运行适配层按原有流程调用
Service/Repository。查询投影通过 Java 属性读取，不使用 `ResultSet` 或字符串列名读取结果。
`QueryParameters` 只承载 XML 的输入参数，支持 null；不能作为查询结果容器使用。

所有已有的业务 SQL 位于 XML。集合使用 `<foreach>`，条件使用 `<if>`，数值使用 `#{...}`
预编译绑定，不能用 `${...}` 拼接外部输入。`FOR UPDATE`、执行租约校验和 Spring 事务保留。
MyBatis-Plus 通用 Mapper 提供单表模型绑定；需要明确锁、快照或历史约束的操作仍走 XML 方法。

Mapper 按实际操作的表归属命名，如 `PmgSkillMapper extends BaseMapper<PmgSkillEntity>`；
同一表的读写集中到同名 XML，Repository 通过多个 Mapper 组合业务操作。跨表关系查询、
授信一致性检查与数据库连通性检查使用专用 Mapper，不绑定无关实体。

Entity 与 Projection 不需要一一配对。单表字段直接返回 Entity；例如聊天会话与消息分别
返回 `JngChatConversationEntity`、`JngChatMessageEntity`。只有结果超出单表含义时才建立
Projection，例如 `AgentSessionSummaryProjection` 包含会话字段和最近运行的模型名称，
`AgentSkillBindingProjection` 包含绑定、SKILL 名称与版本号。旧 `data` 包已删除，避免混合
同一 Repository 的多种查询字段，也避免被 `.gitignore` 中的运行数据目录规则忽略。

本次整理将原 22 个聚合 DAO 拆分为 25 个实体 Mapper 和 3 个专用查询 Mapper；
18 个混合 Data 类替换为单表 Entity 与 10 个查询 Projection。原先没有引用的 13 个 Entity
已用于对应表的 Mapper 或结果映射；25 个实体均有实际用途，不按“生成了表就保留模型”扩张。
SQL、行锁、参数、执行顺序和数据库结构保持原有行为。

Spring 依赖通过 `@RequiredArgsConstructor` 和 final 字段注入；`lombok.config` 复制 `@Qualifier`
到生成的构造器参数，避免聊天、任务与心跳执行器混用。HTTP 与对象存储客户端在配置层构建。
SDK 工具需要调用父类 builder 初始化，保留显式构造器。
日志沿用 SLF4J，MyBatis 也使用 SLF4J 日志实现。

## 五套环境配置

平台配置为 `application.yml` 加 `application-{环境}.yml`；独立 MCP 为 `application-mcp.yml`
加 `application-mcp-{环境}.yml`。环境均为 `dev`、`sit`、`uat`、`prd-st`、`prd-lp`。

这是 Spring Boot 项目，未引入 Spring Cloud。`bootstrap.yml`/`bootstrap-mcp.yml` 通过基础
application 的 `spring.config.import` 加载；每套 application 配置再显式导入对应 bootstrap
环境配置。这些文件实际参与配置加载，但不创建 Spring Cloud 的独立 bootstrap 上下文。

| 环境 | 本地环境文件 | 数据库配置 |
| --- | --- | --- |
| dev（默认） | 平台导入 `.env`、`.env.local`；MCP 导入 `.env.mcp`、`.env.mcp.local` | 平台保留本地开发默认值 |
| sit / uat / prd-st / prd-lp | 不导入开发环境文件 | 平台要求注入主机、数据库、用户名、密码，默认 `sslMode=VERIFY_IDENTITY` |

非 dev 的 MCP 服务要求注入平台地址、内部接口 token 和 MCP token。MCP 的 bootstrap 不包含数据源。
五套配置始终保持 `spring.sql.init.mode=never`，禁止启动自动建表和迁移。

通过命令行或进程环境明确选择环境，例如：

```bash
java -jar target/agentscope-platform-java-0.1.0-SNAPSHOT.jar --spring.profiles.active=sit
SPRING_PROFILES_ACTIVE=prd-st ./scripts/start_platform.sh
SPRING_PROFILES_ACTIVE=prd-lp ./scripts/start_mcp.sh
```

`APP_ENV` 不参与 Spring profile 选择。环境凭据、地址、连接池和日志覆盖值由部署系统注入，
不在配置文件中保存真实凭据。切换环境前核对目标数据库与配置，不把本地验证当作目标环境验收。

## 开发与验证

- 每个生产类型和方法维护 Javadoc；对事务、锁、快照、输入校验等关键逻辑补充代码注释。
- 新增异常统一放在 `common.exception`，中文错误信息和共享业务取值放在 `common.constant`。
- Checkstyle 检查生产代码的类型/方法注释，禁止 JDBC 结果映射和注解 SQL。
- H2 行为测试通过真实 MyBatis XML Mapper 执行；JDBC 仅在测试中用于创建夹具和独立核对结果。
- `EnvironmentProfilesTest` 验证平台与独立 MCP 五套环境的 application/bootstrap 加载和关闭自动 DDL。
- Java 17 下执行 `mvn verify`。真实 TiDB 集成测试仍需显式开启并先核对目标为本地开发库。
