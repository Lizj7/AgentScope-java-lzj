# 文档索引与内网携带范围

核对日期：2026-10-04。依据当前工作区代码、配置及 SQL 整理；未连接内网验证。
当前约定与本地执行记录分开理解：文中的“已执行”“已发布”“已绑定”、行数和测试数量，
仅描述原开发环境，不能证明内网已完成对应操作。

## 内网开发与部署必带

| 文档 | 适用范围 |
| --- | --- |
| [内网迁入指南](INTRANET_DEPLOYMENT.md) | 依赖准备、配置、数据库选择、MCP 注册、附件备份与验收入口 |
| [Java 开发规范](DEVELOPMENT_STANDARDS.md) | 当前分层、接口兼容、金额及数据库维护约束 |
| [TiDB 表结构](TIDB_SCHEMA.md) | 当前 23 张表及增量迁移；本地执行记录单独标识 |
| [双关系 MCP](DUAL_RELATION_MCP_DESIGN.md) | 已实现的数据域、工具及注册约定 |
| [附件存储与 Python](SKILL_STORAGE_AND_PYTHON.md) | RustFS、ZIP 导入导出；Python runner 部分是待实现方案 |
| [切换运行手册](PHASE5_CUTOVER_RUNBOOK.md) | 当前代码的 readiness 门禁；含 Python 旧会话时的切换流程 |
| [银行舆情排查口径](BANK_PUBLIC_OPINION_SCREENING.md) | 客户身份、授信快照、金额及证据边界 |
| [主控流程 v6](skills/opinion-risk-investigation-v6.md) | 五阶段流程与严格审核参数模板；迁入后需发布并绑定，不自动生效 |
| [主体定位能力](skills/customer-entity-resolution.md) | 候选企业字段模板、证据边界与审核参数核对规则 |
| [主控流程 v5](skills/opinion-risk-investigation-v5.md) | 旧版本参考 |
| [项目说明](../README.md)、[前端维护](../web/README.md) | 构建、API、前端开发与静态部署 |

携带文档的同时须携带对应源码、SQL 和配置示例；仅复制 docs/ 无法启动平台。
具体运行包与维护源码的范围见内网迁入指南。

## 按需携带的模拟演练材料

| 文件 | 用途和前提 |
| --- | --- |
| [星澜演示任务](HANGZHOU_BANK_DEMO_TASK.md) | 虚构任务输入；需先导入四客户样本并绑定 v5 |
| [跨行业演练](HANGZHOU_MULTISECTOR_DEMO.md) | 24 行业演练；需导入相应模拟种子；新闻正文由操作者提供 |
| [客户明细](HANGZHOU_BANK_CUSTOMER_CATALOG.csv)、[行业映射](HANGZHOU_MULTISECTOR_CUSTOMERS.csv) | 静态模拟目录，不是生产客户名单 |
| [独立杭州银行流程模板](skills/hangzhou-bank-public-opinion-screening.md) | 另一套四阶段主控模板及工作流测试样例，不能作为 v5 的能力 SKILL 同时绑定 |

模拟演练材料不作为生产导入清单；日期、余额和假设关系保持其模拟性质。
CSV 和跨行业指南由 `scripts/generate_hangzhou_multisector_demo.py` 生成；重新生成后需保留或补回本文档的环境适用说明。

## 已移除的过期材料

阶段 4 切换记录、阶段 5 旧审查、单次可维护性审查、原双关系设计、浙江银行旧演示说明及
主控 v3/v4 已移除。现用说明分别见上表中的 MCP、切换手册、跨行业演练和主控 v5。
删除文档不改变数据库中的不可变版本，也不改变已有 Session 的固定快照。
