# TiDB 当前表结构与开发环境迁移记录

> 表结构为 2026-10-04 开发环境基线。下文已执行迁移、备份路径、行数及测试结果均为本地记录，
> 不代表内网现状；迁入操作见 [内网指南](PROJECT_HANDOVER.md#deployment)。

全量建表 SQL：[`scripts/sql/tidb_schema.sql`](../scripts/sql/tidb_schema.sql)。
其中列出了所有保留表的字段、表注释、字段注释、主键、唯一键、索引和外键。
它只用于空数据库初始化，现有数据库不能以重建方式套用。
数据库沿用 `.env.local` 中配置的 `agentscope_platform`，没有创建新数据库。

## 保留表清单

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
| jng_agent_session | 会话状态和绑定/工作流快照 |
| jng_agent_message | 会话消息 |
| jng_agent_run | 单次执行与会话关联 |
| jng_agent_run_event | 执行事件日志 |
| jng_agent_stage_result | 阶段报告与证据 |
| jng_human_interaction | 人工审核请求与响应 |
| jng_skill_builder_session | SKILL 构建草稿与发布状态 |
| jng_skill_builder_message | SKILL 构建消息 |
| jng_skill_builder_asset | SKILL 构建资源草稿 |

## 开发环境迁移记录（不作为内网待执行清单）

| 文件 | 内容 |
| --- | --- |
| V0009__bank_customer_credit.sql | 新建三张银行客户/授信表，全部有中文注释 |
| V0010__existing_table_comments.sql | 为 20 张现用既有表补齐注释，保持字段类型、默认值、索引、外键 |
| V0011__drop_retired_tables.sql | 删除四张退役表，执行前核对引用、关系迁移和运行状态 |
| V0012__bank_customer_profiles.sql | 新增客户行业、区域、规模、评级及授信风险 metadata_json |
| seed_hangzhou_bank_credit_demo.sql | 4 个客户身份和 4 条授信业务，均为模拟，不代表全行覆盖 |

迁移文件位于 `scripts/sql/migrations/`，V0009、V0010、V0011、V0012 均已在本次配置的 TiDB 执行，
客户模拟种子也已写入；由用户明确授权执行，不通过启动自动迁移。
后端已重启且健康检查 UP。最终回查保留表 23 张，表注释缺失 0、字段注释缺失 0、退役表残留 0，
删除后原关系仍保留；跨行业扩充后工商 135 条、业务 178 条，展示共 313 条。
旧 Alembic 标记 `pmg_schema_version` 不用于 Java 迁移。

TiDB 当前 `tidb_enable_check_constraint=OFF`，该实例没有保存 V0009 中声明的 CHECK。
因此全量 SQL 以实际 SHOW CREATE 为准，不声称数据库已强制验证金额。
筛选服务在读取前检查负金额、银行归属、客户身份有效期及无效引用，异常数据会阻断筛选。
导入程序仍必须完成这些检查后才能发布批次。未修改 TiDB 全局设置。

## 退役表与恢复

| 表 | 删除依据 |
| --- | --- |
| bsg_customer_relation | 重复的混合关系表，141 条均已在工商 59 条和业务 82 条中找到，核心字段一致；展示接口已改查现用两表 |
| bsg_opinion_analysis | 空表且当前代码无读写引用；报告实际保存于阶段结果/会话 |
| bsg_opinion_document | 空表且当前代码无读写引用；任务输入实际保存于会话 |
| pmg_schema_version | 旧 Python/Alembic 标记，无 Java 运行引用，已保存原标记 |

原开发环境备份含原 DDL 与数据：`data/db-backups/2026-10-04-retired-tables.sql`，受 git 忽略，不提交仓库，也不会随源码迁入内网；目标环境须单独生成自己的备份。
恢复须先创建父表再创建子表，并只在兼容的空目标表执行备份 INSERT，不能覆盖现有数据。
删除前已确认无运行/排队任务、无视图或触发器，所有 Session 和历史版本保留。

## 验证口径

完整 Maven 构建：132 个测试，123 个通过，9 个外部环境测试按条件跳过，Checkstyle 和打包通过。
`python3 scripts/verify_bank_credit_mcp.py` 已对真实配置的 TiDB 和打包 stdio MCP 进行只读验证：
机构、日期、企业编码隔离、客户身份、已用信、未提款及表外范围通过。
测试只读模拟样本，不调用 LLM、不创建智能体任务，详细结果保存在 `data/bank-credit-mcp-verification.json`。
新主控 v5 已发布并绑定 Agent，原能力及 MCP 权限保留。

模拟样本三个授信客户的 CNY 已知金额分别为：已用信 25,000,000、未提款 18,250,000、
表外 8,750,000。三类分列，不合成混合总额，批准额度不参与相加。
批次覆盖不完整，所以金额完整性标记为 false，不能用于真实银行业务结论。

## 跨行业扩充（已执行）

V0012 新增客户行业、区域、规模、评级，以及授信业务 `metadata_json` 风险资料；每列都有注释。
`seed_hangzhou_multisector_demo.sql` 已写入，重复执行未增加记录：新增 100 个客户身份、390 条授信快照、
390 条通用敞口、76 条工商关系和 96 条业务关系。现有银行客户 104、授信快照 394、通用敞口 455。
真实新闻检索主体未写入银行客户主表，全部新增客户及业务数据为模拟。
两日期批次均只覆盖演示组合，两个 complete 标记保持 false。

全量 DDL 已按本次实际 TiDB SHOW CREATE TABLE 更新，23 张保留表的表/字段注释缺失数均为 0。
新增数据清单及金额对账见 `scripts/sql/hangzhou_multisector_manifest.json`；MCP 只读校验脚本为
`scripts/verify_hangzhou_multisector_mcp.py`。同客户不同日期/币种的通用敞口改为分组返回，混合总额为空。

最终验证：完整 Maven 构建 132 项（123 通过、9 项条件跳过），Checkstyle 与打包通过。
实际 MCP 对两个日期逐币种金额与全部 24 行业两跳假设路径验证通过。
390 条新授信与敞口的关联编号缺失、机构/客户/日期/币种不一致、金额不一致均为 0。
原星澜 4 客户样例只读核验也通过。后端已加载最终打包实现，流程 v5 已发布绑定，未启动模型任务。
