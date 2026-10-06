# 文档索引与内网携带范围

核对日期：2026-10-06。依据仓库代码、配置及 SQL 整理，未连接内网验证。
开发环境的“已执行”“已发布”“已绑定”、行数和测试结果，不能证明目标内网已完成对应操作。

## 交付与维护入口

[项目交付与维护手册](PROJECT_HANDOVER.md) 是开发与部署的统一入口，按章节查阅：

| 需求 | 阅读位置 |
| --- | --- |
| 项目范式、代码地图、Java 规范 | [第 1–2 章](PROJECT_HANDOVER.md#architecture) |
| Agent 通用组件、执行、人工交互与工作流 | [第 3–5 章](PROJECT_HANDOVER.md#reuse) |
| MCP 工具、注册、环境引用与扩展 | [第 6 章](PROJECT_HANDOVER.md#mcp) |
| 完整 HTTP 接口与参数 | [第 7 章](PROJECT_HANDOVER.md#api) |
| 数据库、版本、快照、附件与 ZIP | [第 8 章](PROJECT_HANDOVER.md#data) |
| 前端和增量开发；Python runner 待实现方案 | [第 9–10 章](PROJECT_HANDOVER.md#extension) |
| 内网迁入、配置、构建、部署和演练导入 | [第 11 章](PROJECT_HANDOVER.md#deployment) |
| 测试、验收、故障排查与交接清单 | [第 12–14 章](PROJECT_HANDOVER.md#verification) |

开发规范、内网迁入、双关系 MCP、附件存储与 Python 四份旧说明已合并到手册，独有内容随章保留，避免维护多份重复说明。
仅复制 docs/ 无法启动平台；交付源码、运行包、依赖、配置、完整 SKILL 资产和数据的范围见手册第 11 章。

## 独立专项资料

| 文档 | 保留原因 |
| --- | --- |
| [TiDB 表结构](TIDB_SCHEMA.md) | 当前 23 表、增量迁移和退役表依据；与全量 DDL 配套，本地执行记录单独标识 |
| [切换运行手册](PHASE5_CUTOVER_RUNBOOK.md) | 详细备份、影子验证、legacy 会话路由、灰度及回切操作 |
| [银行舆情排查口径](BANK_PUBLIC_OPINION_SCREENING.md) | 客户身份、授信快照、金额和证据的具体业务语义 |
| [项目说明](../README.md)、[前端维护](../web/README.md) | 仓库启动入口与前端工程使用说明 |

## SKILL 模板与测试资产

| 文件 | 用途 |
| --- | --- |
| [主控流程 v6](skills/opinion-risk-investigation-v6.md) | 五阶段流程和严格审核参数模板；需在目标发布并绑定，不自动生效 |
| [主体定位能力](skills/customer-entity-resolution.md) | 候选字段、证据边界和审核参数模板 |
| [主控流程 v5](skills/opinion-risk-investigation-v5.md) | 历史演练流程与模型选择测试输入；保留以便历史对照 |
| [独立杭州银行流程](skills/hangzhou-bank-public-opinion-screening.md) | 四阶段流程，直接供 WorkflowGuardTest 读取；不作为主控的能力 SKILL 同时绑定 |

这些文件包含可执行工作流声明或被测试读取的资源，不属于重复说明文档。删除文件不会更新数据库绑定；修改模板也不会自动修改已发布版本或已有 Session。

## 可选模拟演练材料

| 文件 | 用途和前提 |
| --- | --- |
| [星澜演示任务](HANGZHOU_BANK_DEMO_TASK.md) | 完全虚构的任务输入；需准备四客户台账、关系数据、对应流程和切换门禁 |
| [跨行业演练](HANGZHOU_MULTISECTOR_DEMO.md) | 24 行业映射与新闻粘贴模板，需相应模拟种子 |
| [客户明细](HANGZHOU_BANK_CUSTOMER_CATALOG.csv)、[行业映射](HANGZHOU_MULTISECTOR_CUSTOMERS.csv) | 字段粒度不同的模拟客户目录和行业/检索主体映射，不是生产客户名单 |

模拟材料不作为生产导入清单。CSV 和跨行业指南由 scripts/generate_hangzhou_multisector_demo.py 生成；重新生成后保留目标环境前提及模拟声明。导入顺序见手册第 11.7 节。
