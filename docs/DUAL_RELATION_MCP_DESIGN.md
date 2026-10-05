# 双关系 MCP 与内网数据模型

核对日期：2026-10-04。本文描述当前 Java 实现。实际字段、索引和约束以
[TiDB 表结构](TIDB_SCHEMA.md) 和 [全量 DDL](../scripts/sql/tidb_schema.sql) 为准。

## 当前数据域与工具

| 启动模式 | 注册 name | 数据源 | 工具 |
| --- | --- | --- | --- |
| `customer-relations` | `customer_relations` | `bsg_corporate_relation` | `search_customers`、`get_related_companies`、`get_relation_path` |
| `business-fund-relations` | `business_fund_relations` | `bsg_business_fund_relation` | `search_business_entities`、`get_business_partners`、`get_fund_flows`、`get_business_relation_path` |
| `risk-exposures` | `risk_exposures` | `bsg_customer_exposure` 及三张银行客户/授信表 | `get_customer_exposures`、`aggregate_risk_exposure`、`screen_bank_credit_customers` |

工商 MCP 负责股权、控制及工商关系；业务资金 MCP 负责尽调上下游、交易和资金关系。
风险敞口 MCP 独立保留，不能用企业间资金关系替代银行客户身份或授信台账。
`GET /api/v1/customer-relations` 的展示数据从两张现用关系表读取。
旧混合表 `bsg_customer_relation` 已在原开发库退役，不属于当前结构。

## 关系与金额口径

两个关系域通过稳定主体编码连接。查询名称仅用于寻找候选；银行客户筛选使用精确企业编码、
机构、身份有效期和业务日期，不按名称自动确认客户。
上游/下游随查询主体而变化，分析时同时保留商品/服务方向、资金方向、来源日期和证据。
同业关系不能证明交易、股权或风险传导；模拟关系在人工确认后仍是模拟。

三张银行业务表分别为 `bsg_bank_customer`、`bsg_bank_credit_snapshot_batch`、
`bsg_bank_credit_facility_snapshot`。通用敞口表不是客户身份证明；银行金额使用
`screen_bank_credit_customers` 返回值。不同日期和币种分组，已用信、未提款及表外金额分别展示，
批准额度不参与重复相加。完整状态与缺口规则见 [银行舆情排查](BANK_PUBLIC_OPINION_SCREENING.md)。

## 内网 MCP 注册

三个 stdio MCP 使用同一个可执行 JAR，通过 `--platform.mcp-server=<启动模式>` 选择服务。
注册配置的 `command` 使用 `{java}`，`args_json` 使用
`["-jar", "{application_jar}", "--platform.mcp-server=<启动模式>"]`，`cwd` 使用 `{application_root}`。
Java 从运行服务的 JDK 解析 `{java}`，根据 `PLATFORM_APPLICATION_ROOT` 和
`PLATFORM_APPLICATION_JAR` 解析 JAR 绝对路径；配置值须与内网部署目录一致。
当前运行时不支持旧 `{python}`、`{project_root}` 占位符。
`cwd` 虽保存在注册记录中，当前 `McpClientFactory` 未将它传给 stdio 启动器，不能依赖它切换子进程工作目录。
服务应从部署配置所在目录启动，并为 MCP 的 `env_refs_json` 显式配置 TiDB 环境引用；
设置 application root 只用于解析路径，不会自动切换工作目录。

服务白名单、Agent MCP 绑定及 SKILL 工具依赖需一起核对。
[split_relation_mcps.sql](../scripts/sql/split_relation_mcps.sql) 当前只同步注册与绑定，
依赖既有工商 MCP 注册及 Agent 绑定，不创建关系表、不回填旧混合表，也不是空库全量初始化脚本。
检查目标数据后再按需使用；已有注册 ID 不同的环境需按实际 ID 调整。

更新 MCP 或 SKILL 后新建 Session 验证；已有 Session 保存固定快照，不能靠修改注册记录升级历史任务。
迁入与验收顺序见 [内网指南](INTRANET_DEPLOYMENT.md)。

## 后续建模建议

统一主体主表和尽调证据表可改善消歧及证据复用，目前没有实现 `bsg_entity` 和
`bsg_due_diligence_evidence`。新增字段及唯一键需另行设计和验证，不能直接导入现用表。
