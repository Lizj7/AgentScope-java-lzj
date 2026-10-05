# Java 开发规范

本工程以《阿里巴巴 Java 开发手册》的通用约束为基础。本文列出当前仓库的架构与业务不变量；
原 Python 项目的交接文档未随本仓库提供，不作为内网维护前置材料。

## 代码规范

1. 类名使用 UpperCamelCase，方法、参数和变量使用 lowerCamelCase，常量使用大写下划线。
2. 包名全小写；禁止拼音和英文混用；布尔字段不以 `is` 作为数据库字段名。
3. DTO、领域对象、数据库对象不得跨层复用；API JSON 统一使用 snake_case。
4. 金额、比例统一使用 `BigDecimal`，禁止使用 `float` 或 `double`。
5. 集合返回空集合，不返回 `null`；禁止通过异常控制正常业务流程。
6. 禁止 `System.out`、`printStackTrace` 和吞异常；日志使用参数化模板且不得输出密钥。
7. 线程池必须显式配置核心线程、最大线程、队列、命名和拒绝策略，禁止直接使用
   `Executors` 工厂创建无界线程池。
8. 时间统一按 UTC 落库；数据库现有 `DATETIME` 字段映射为明确的应用时区策略。
9. 公共 API 变更必须提供兼容性测试；FastAPI 风格错误正文保持 `{"detail": ...}`。
10. 提交前运行 `mvn clean verify`，Checkstyle 违规和测试失败均阻止构建。

## 分层约束

工程是单 Maven 模块、单 Spring Boot 服务，所有代码必须位于根目录 `src/main/java`。
逻辑边界通过 `api`、`domain`、`persistence`、`workflow`、`runtime`、`skillbuilder` 和
`mcp` package 表达，不拆分为 Maven 子模块。

依赖方向为 `api -> runtime/workflow/domain`、`persistence -> domain`、
`runtime -> domain`、`mcp -> persistence/domain`。`domain` package 禁止依赖 Spring、
AgentScope 和数据库框架。SDK 事件、消息与状态必须在 `runtime` 边界转换为平台对象。

## 数据库约束

- 直接复用 `agentscope_platform`，不得创建新数据库。
- DDL 与种子数据必须有明确任务授权；开发环境的历史授权不代表内网数据库的执行授权。
  应用启动不自动建库、建表或迁移，目标库迁移清单须按实际结构确定。
- 保持 `bsg_`、`pmg_`、`jng_` 表名前缀和现有主键。
- JSON 未知字段必须保留；模拟数据标记和免责声明不得丢失。
- 增量迁移从 `V0009` 开始，执行记录见 `docs/TIDB_SCHEMA.md`；不复用
  Alembic 的 `pmg_schema_version`，旧标记已备份后退役。
