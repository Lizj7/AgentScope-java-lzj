# TiDB 表结构与维护说明

当前数据库使用 25 张表，表名按 `bsg_`（业务事实）、`pmg_`（配置）、`jng_`（运行流水）分组。
完整字段、类型、默认值、中文注释、索引和外键以 [tidb_schema.sql](../scripts/sql/tidb_schema.sql) 为准。
数据库为独立 TiDB 数据库 `agentscope_platform`，应用通过 MyBatis-Plus XML Mapper 和 Spring 事务读写。

## 当前表清单

| 表 | 用途 |
| --- | --- |
| bsg_bank_customer | 银行客户身份历史版本、内部客户号和图谱企业映射 |
| bsg_bank_credit_snapshot_batch | 银行及业务日期的客户/授信同步状态与数据完整性 |
| bsg_bank_credit_facility_snapshot | 逐合同已用信、未提款及表外金额 |
| bsg_corporate_relation | 工商、股权和控制关系 |
| bsg_business_fund_relation | 尽调业务、上下游及资金关系 |
| bsg_customer_exposure | 现用 get_customer_exposures 与 aggregate_risk_exposure 工具的数据源 |
| pmg_agent | 智能体配置 |
| pmg_agent_skill_binding | 智能体固定 SKILL 版本与主控/能力角色 |
| pmg_agent_mcp_binding | 智能体 MCP 权限与工具白名单 |
| pmg_mcp_server | MCP 服务连接和服务白名单 |
| pmg_skill | SKILL 基本信息和最新版本 |
| pmg_skill_version | 不可变 SKILL 版本正文 |
| pmg_skill_asset | SKILL 版本资源与对象存储引用 |
| pmg_skill_mcp_requirement | SKILL 所需 MCP 与工具 |
| jng_chat_conversation | 多轮对话、模型选择、工作区生命周期与生成租约 |
| jng_chat_message | 聊天消息、幂等请求和历史单任务引用 |
| jng_chat_message_task | 主子架构下助手消息与 1~N 并发子任务的关联（V0013） |
| jng_task_artifact | 任务受控归档产物索引表（PDF/过程归档/主智能体文档，V0013） |
| jng_agent_session | 会话状态、多任务排队优先级、工作区模式与绑定/工作流快照（V0013 扩展） |
| jng_agent_message | 会话消息 |
| jng_agent_run | 单次执行与会话关联 |
| jng_agent_run_event | 执行事件日志 |
| jng_agent_stage_result | 阶段报告与证据 |
| jng_human_interaction | 人工审核请求与响应 |
| jng_skill_builder_session | SKILL 构建草稿与发布状态 |
| jng_skill_builder_message | SKILL 构建消息 |
| jng_skill_builder_asset | SKILL 构建资源草稿 |

聊天 API、状态与上下文见 [交付手册](PROJECT_HANDOVER.md#chat)，聊天字段与外键说明见手册第 8.6 节。

## 关系与约束

- SKILL 正文和附件按不可变版本保存；Agent 绑定版本 UUID，已有任务保存固定配置和资源快照。
- `pmg_skill_mcp_requirement` 为 SKILL 身份级依赖；运行任务的 MCP 权限来自固定绑定与工具白名单。
- MCP 双服务部署复用现有 `pmg_mcp_server` 的 transport/url/header 变量引用字段，配置切换无 DDL。
  数据库访问由平台内部数据 API 统一提供，MCP 服务无数据库连接；Agent/SKILL 绑定继续引用原 MCP UUID，
  完整历史任务连接快照保留；切换和回退见
  [双服务部署](MCP_HTTP_DEPLOYMENT.md)。
- 一个 `jng_agent_session` 可对应多次 `jng_agent_run`；消息、阶段结果及人工交互按任务关联，事件按 Run 排序。
- `jng_chat_message.conversation_id` 引用 `jng_chat_conversation`，删除级联；`task_session_id` 可空，引用 `jng_agent_session`，删除限制；`agent_id` 当前没有数据库外键。
- 聊天消息在会话内保证 sequence_no 唯一，以及 request_id/role 组合唯一；user/assistant 各最多保存一条同请求消息。
- 聊天历史和最新摘要保存在聊天表；分析工作流检查点仍在 Agent 运行表，不能互作恢复状态。
- 数据库时间按 UTC 约定；部署时核对数据库会话时区、CURRENT_TIMESTAMP 与 JDBC 配置。

## 初始化与后续变更

空数据库执行当前全量 DDL；脚本不创建数据库。应用保持 `spring.sql.init.mode=never`，启动不自动建表或迁移。
全量 DDL 不含 Agent、SKILL、MCP 配置及业务数据，交付时需另行恢复或导入。

已有数据的数据库先备份，再比对当前 DDL 的表、字段、索引和外键。结构不同的库按差异制定手工升级方案，
记录适用结构、执行顺序、对应后端版本及恢复办法，不按历史 SQL 文件顺序批量执行，也不删表重建。
TiDB DDL 不属于业务事务；失败后先核对实际结构与引用，再决定恢复或继续。
后续新增结构变更使用新的迁移编号，同步更新全量 DDL、Repository 和交付手册。

## 数据与业务口径

金额使用 DECIMAL/BigDecimal，不能跨币种直接相加。授信的已用信、未提款和表外金额分别保存与返回，
不能用批准额度减已用信推算未提款。客户有效期、机构归属、批次覆盖和完整性是独立条件。

不要假定目标 TiDB 已启用 CHECK 强制校验。业务导入与查询服务仍需校验负金额、银行归属、
客户身份有效期和无效引用，异常数据不得作为完整授信批次发布。
模拟数据保留来源及用户可见提示，不能把演练身份、关系或金额当成真实业务证据。
完整口径见 [银行舆情排查说明](BANK_PUBLIC_OPINION_SCREENING.md)。

## 结构核验与验收

在目标环境比对 SHOW CREATE TABLE、字段、索引和外键，确认 25 张现用表与全量 DDL 一致。
已有数据升级还需核对行数、主键、关键字段和父子引用，保证历史聊天、任务及报告完整。
数据库、对象存储与配置一致备份；恢复时先核对父子关系与对象引用。

聊天集成测试先确认目标为本地开发库，准备当前聊天表及有效主控 Agent 后执行：

```bash
RUN_CHAT_TIDB_INTEGRATION_TESTS=true mvn -Dtest=ChatTidbIntegrationTest test
```

该测试使用模拟模型及调度入口，创建临时聊天/任务并清理本次记录，不验证真实模型或业务 MCP。
真实内网验收与备份恢复步骤见 [交付手册](PROJECT_HANDOVER.md#verification)。
