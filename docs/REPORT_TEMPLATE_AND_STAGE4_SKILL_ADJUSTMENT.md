# 舆情风险排查报告模板与第四阶段 SKILL 调整说明

## 一、调整背景与目标

对照业务最新提供的《舆情风险排查分析报告》模板，对后端 PDF 渲染模板、前端报告展示页签及第四阶段 SKILL（`risk-final-report-and-save` / `ext-final-report-and-save`）进行统一对齐：

1. **视觉风格**：PDF 调整为黑白简洁公文风，去除蓝色头部边框、KPI 卡片条、任务会话行及彩色徽章。
2. **报告头元信息**：精简为单行两栏 `报告时间`（格式 `yyyy-MM-dd`，优先取 `warningDate`，缺省回退当日日期）与 `报告编号`（`uid`）。
3. **章节顺序**：由 `一、核心排查摘要 → 二、涉险排查客户名单 → 三、舆情风险分析总结` 调整为 **`一、排查摘要 → 二、分析总结 → 三、排查名单`**。
4. **排查名单表格**：严格对齐业务 9 列顺序，其中「条线」取 `bizLine`、「所属机构」仅展示 `nodeName`（不拼接 `teamName`）。
5. **前端报告页签**：在「分析报告」Tab 顶部顺带拼出「一、排查摘要」，正文衔接「二、分析总结」（兼容历史数据不重复标题）。
6. **第四阶段 SKILL**：将 `reportSummary` 规范为业务固定句式（用信金额单位与宽表一致为元），将 `reportMarkdown` 从旧四段式（触发原因/排查步骤/影响评估/风控建议）重构为固定三段式（`1. 舆情事件概述`、`2. 舆情事件解析`、`3. 风险传导分析`）。

> 本次调整不涉及数据库 DDL 变更，`bsg_news_patrol_report` 与 `bsg_news_patrol_customers` 现有列（含 `biz_line`、`node_name`、`report_summary`、`report_markdown`）均已完整支持。

---

## 二、代码与脚本修改清单

| 类别 | 文件路径 | 修改内容摘要 |
| --- | --- | --- |
| 后端 PDF 模板 | `src/main/java/com/hzbank/risk/newsagent/service/platform/PatrolReportPdfService.java` | 1. 改为黑白简洁公文风 CSS（纯白底、纯黑文字、浅灰表头 `#f2f2f2`、深灰细线边框 `#333333`，去掉 KPI 卡片与彩色徽章）；<br>2. 头部改为 `报告时间`（`yyyy-MM-dd`）+ `报告编号`（`uid`），移除「任务会话」「生成时间」行；<br>3. 章节顺序与标题调整为 `一、排查摘要` → `二、分析总结` → `三、排查名单`；<br>4. 排查名单表头与列映射调整为：`序号 \| 客户名称 \| 客户号 \| 传导类型 \| 条线(bizLine) \| 所属机构(仅 nodeName) \| 业务品种 \| 用信余额(两位小数) \| 担保方式`。 |
| 后端单元测试 | `src/test/java/com/hzbank/risk/newsagent/service/platform/PatrolReportPdfServiceTest.java` | 补充 `bizLine` 字段用例，断言：<br>- 头部输出 `报告时间：2026-12-12` 与 `报告编号`，不含「任务会话」「命中客户数」；<br>- 章节出现顺序严格满足 `一、排查摘要 < 二、分析总结 < 三、排查名单`；<br>- 9 列新表头齐全，展示 `bizLine` 与 `nodeName`，不拼接 `teamName`。 |
| 前端报告页签 | `web/src/components/sessions/TaskResultPanel.vue` | 新增 `composeReportMarkdown(record)`：从 `listReport` 返回记录读取 `reportSummary` 与 `reportMarkdown`，顶部拼出 `## 一、排查摘要`、正文衔接 `## 二、分析总结`（内置正则检测防止与历史自带标题的报告重复）；并将 `onMounted` 替换为 `watch(listSourceId, ..., { immediate: true })` 确保切换任务时自动刷新。 |
| 内网种子 SKILL SQL | `scripts/sql/intranet_seed_agents_v1.sql` | 1. 更新 `pmg_skill`（`skill-risk-patrol-report-save`）描述；<br>2. 同步更新总控 SKILL（`sver-risk-patrol-orch-v1`）阶段四描述并重算 SHA-256 `checksum`；<br>3. 更新第四阶段 SKILL（`sver-risk-patrol-save-v1`）步骤 2 编号（渠道 D 移至汇总去重前）、步骤 4 业务报告模板规范、步骤 5 区分 `PublishStageResult.summary` 与 `reportSummary`，并重算 SHA-256 `checksum`。 |
| 外网/参考 SKILL 文档 | `output/排查名单与报告skill.md` | 同步更新 `ext-final-report-and-save` 的步骤 4、步骤 5 与关键约束（保留原外网工具名 `ext_lookup_customer_by_name`）。 |

### 排查名单表格字段映射对照

| 列序 | 新表头 | 实体字段 | 数据库列 | 相比旧版变化 |
| --- | --- | --- | --- | --- |
| 1 | 序号 | 行号（从 1 递增） | - | 表头由「序」改为「序号」 |
| 2 | 客户名称 | `customerName` | `customer_name` | 与客户号对调，提前到第 2 列 |
| 3 | 客户号 | `customerCode` | `customer_code` | 与客户名称对调，移至第 3 列 |
| 4 | 传导类型 | `conductionType` | `conduction_type` | 表头由「传导」改为「传导类型」，取消彩色徽章 |
| 5 | 条线 | `bizLine` | `biz_line` | 由「行业（`industryAgg`）」改为「条线（`bizLine`）」 |
| 6 | 所属机构 | `nodeName` | `node_name` | 由「机构/团队」改为仅展示 `nodeName` |
| 7 | 业务品种 | `busiType` | `busi_type` | 保持不变 |
| 8 | 用信余额 | `usedAmt` / `usedAmtStr` | `used_amt` | 统一保留两位小数右对齐（单位：元） |
| 9 | 担保方式 | `guarMode` | `guar_mode` | 保持不变 |

---

## 三、已部署环境升级说明

1. **后端与前端发布**：更新并重启后端服务、重新构建部署前端资源后，**新生成的任务**将自动按黑白简洁公文风生成并归档 PDF；历史已归档到 NAS 的旧任务 PDF 保持只读留痕、不被覆盖。
2. **SKILL 热更新（遵循已发布版本不可变约定）**：
   - 对于已初始化完成的开发/测试/生产库，请在 **SKILL 工作台**打开 `risk-final-report-and-save`（关联排查、宽表匹配与落库 SKILL），将下文「四、调整后的第四阶段 SKILL」完整正文粘贴进去，**发布为新版本（如 v2）**，并在智能体管理中将舆情风险排查智能体的绑定版本切换至该新版本（同时可按需为总控 SKILL `risk-patrol-orchestrator` 发布新版本，同步阶段四说明文字）。
   - 对于全新初始化的空白库，直接执行已更新的 `scripts/sql/intranet_seed_agents_v1.sql` 即可。

---

## 四、调整后的第四阶段 SKILL（内网生产版 `risk-final-report-and-save`）

> 可直接整体复制以下 Markdown 正文到 SKILL 工作台发布新版本。

```markdown
---
name: risk-final-report-and-save
description: 基于传导分析输出的受影响企业和行业清单，通过工具调用收集全部受关联客户号、分批匹配排查宽表、按业务报告模板撰写排查摘要与三段式分析总结，并调用 news_save_data 落排查名单与报告。
---

# Final Report & Save Skill（关联客户排查、宽表匹配与落库）

本阶段承接阶段三（`transmission`）产出的纯传导分析结果（受影响企业清单 + 受影响行业清单），统一完成全部业务工具调用：
**解析传导范围 → 多渠道收集受关联客户号 → 汇总去重与最高传导级别合并 → 分批匹配排查宽表 → 按业务模板撰写排查摘要与分析总结 → 调用 `news_save_data` 落排查名单与报告 → 发布终态阶段结果**。

## 输入

- **必需输入**：阶段三（`transmission`）产出的传导分析 JSON：
  - 优先使用 `read_file` 读取 `/workspace/work/transmission_output.json`；
  - 若文件不存在，则从对话上下文中上一阶段 `PublishStageResult` 发布的 `content_markdown` 的 `### 详细数据` JSON 代码块提取。
- 核心字段：`analysis_status`、`results[].formal_screening_allowed`、`results[].analysis_basis`、`results[].affected_enterprises[]`、`results[].affected_industries[]`、`results[].factor_index[]`、`results[].analysis_note`、`warnings[]`。

## 工作流

所有 MCP 工具调用**必须携带 `<runtime-context>` 中的 `sessionId`**。严格按以下 5 步依次执行：

### 步骤 1：解析传导范围与排查开关判定

1. 检查 `analysis_status` 与每条 `results[]` 的 `formal_screening_allowed`、`analysis_basis`：
   - 若 `analysis_status == "无可分析对象"`，或所有 `results[]` 的 `formal_screening_allowed` 均为 `false`（例如纯假设情景、传闻或已证伪舆情），**不得编造或强行落入正式排查名单**，跳过步骤 2~3，直接令最终 `customers = []`，并在步骤 4 撰写情景预排查/核验说明报告后调用 `news_save_data` 落库。
   - 若存在 `formal_screening_allowed == true` 的结果卡，从这些结果卡中提取：
     - **具名受影响企业**：`affected_enterprises[]` 中 `identification_status == "具名"` 的企业名称（`canonical_name`、`name`）及其传导级别 `impact_degree`（`直接` / `间接` / `传导`）；
     - **待匹配企业类型**：`affected_enterprises[]` 中 `identification_status == "类型待匹配"` 的 `description` 与 `relation_role`（用于上下游拓展参考与报告中的风险提示，不直接编造客户）；
     - **受影响行业**：`affected_industries[]` 中的 `industry`、`segment`、`vulnerability_profile` 及其传导级别 `impact_degree`。

### 步骤 2：多渠道工具调用，收集全部受关联客户号

按以下四个渠道收集所有受关联的行内客户号，并在完成后统一去重合并：

1. **渠道 A — 具名受影响企业查号（`lookup_customer_by_name`）**：
   - 对步骤 1 提取的每个具名受影响企业（规范名与核心商号简称，如“恒大”“蔚来”），调用 `lookup_customer_by_name(keyword=..., sessionId=...)`；
   - 收集返回的匹配客户号（`customer_no`、`customer_name`、`industry_agg`），继承该企业在传导清单中的 `impact_degree`（`直接` / `间接` / `传导`）。
2. **渠道 B — 受影响行业检索客户号（`search_risk_profile_by_industry`）**：
   - 对 `affected_industries[]` 中的受影响行业/细分关键词（若企业锚点触发行业外溢也纳入对应行业关键词），调用 `search_risk_profile_by_industry(keyword=..., sessionId=...)` 获取行业客户列表（`custNo`、`custName`、`industryAgg`）。
   - **大结果落盘与 100% 确定性甄别规则（强制）**：
     - 若工具返回 `"offloaded": true`（已落盘至 `tool_results/*.json`），严禁仅凭 `sample_items` 下结论！必须使用 `task_read_json_page(file_ref, array_path, offset, limit=25)` 从 `offset=0` 顺序翻页至 `has_more=false`（或结合沙箱 Python 脚本读取 `/workspace/work/tool_results/*.json` 辅助去重统计），逐条结合 `industryAgg` 与 `custName` 按三级显式标准裁定：
       1. `retain`（纳入）：`industryAgg` 与主营业务命中本次传导链中的受影响行业/脆弱细分；
       2. `exclude`（排除-字面误命中）：仅因关键词字面重叠命中但主营与本次传导路径无关；
       3. `exclude`（排除-无关金融同业）：银行/证券/保险/信托等金融同业，除非本次事件明确存在金融同业信用/敞口传导机制，否则统一排除。
     - 每审完一页即调用 `task_record_screening_decisions(ledger_name="screening_ledger", source_file_ref=..., decisions=[...])` 记录逐条去向，全部翻页完成后调用 `task_verify_screening_ledger` 核实 `coverage_complete=true`（`missing_count=0`）。
   - 保留客户继承对应受影响行业条目的 `impact_degree`。
3. **渠道 C — 上下游关联关系拓展（`query_cust_updown_relations`）**：
   - 对渠道 A 命中的核心客户号（以及渠道 B 中最核心的重点客户号，若数量超过 100 个则分批调用），调用 `query_cust_updown_relations(custNos=[...], sessionId=...)`，获取关联上下游记录（`relatedCompanyCustNo`、`relatedCompanyName`、`relationTypeName`、`ratioValue`）：
     - 若 `relatedCompanyCustNo` 非空，直接收入候选客户号集合；
     - 若 `relatedCompanyCustNo` 为空但 `relatedCompanyName` 有效，可按需再调用 `lookup_customer_by_name` 尝试反查客户号；
     - 上下游关联客户的传导级别在被关联方传导级别基础上降一跳（`直接 → 间接`、`间接 → 传导`、`传导 → 传导`）。
4. **渠道 D — 行内关联图谱扩围（`query_rela_data`）**：
   - 对已命中的核心企业客户号调用 `query_rela_data(objId=<custNo>, sessionId=...)` 查询行内关联图谱，将关联客户号按关联层级降一跳（`直接 → 间接`、`间接 → 传导`、`传导 → 传导`）纳入候选集合。
5. **汇总去重与最高级合并**：
   - 将渠道 A、B、C、D 收集到的全部关联客户号去重合并（在沙箱可用时建议用 Python 脚本汇总写入 `/workspace/work/candidate_customers.json`，确保零遗漏、零重复）；
   - 同一客户号经多条渠道或链路命中时合并为一条，`conductionType` 取层级最靠前者（**`直接 > 间接 > 传导`**）。

### 步骤 3：分批匹配排查宽表（`batch_query_cust_info_by_cust_nos`）

1. 若步骤 2 汇总的候选客户号集合为空，跳过本步并令最终落库 `customers = []`。
2. 否则将去重后的全部候选客户号按 **每批最多 200 个**（建议每批 100~200 个，**严禁逐户循环调用 `query_cust_info_by_cust_no`**）切片，依次调用 **`batch_query_cust_info_by_cust_nos(custNos=batch, sessionId=...)`**，验证每个候选客户号是否在排查宽表 `bsg_news_cust_profile_snapshot` 中：
   - **`records[]` 中返回的客户（在排查宽表中）**：确认命中，纳入最终排查名单；以宽表实时返回字段（`custNo`、`custName`、`industryAgg`、`nodeName`、`teamName`、`busiType`、`usedAmt`、`bizLine`、`guarMode`）为准汇总敞口与客户明细；
   - **`notFoundCustNos[]` 中的客户（不在排查宽表中）**：明确剔除，**不进入排查名单**，并统计剔除数量与原因供阶段产物留痕。

### 步骤 4：按业务模板撰写报告并调用 `news_save_data` 落排查名单

PDF 报告与前端报告页签会自动拼装「报告标题 + 报告时间/报告编号 + 一、排查摘要 + 二、分析总结 + 三、排查名单表格」，因此本步骤须严格按业务报告模板分别生成 `reportTitle`、`reportSummary` 与 `reportMarkdown`：

1. **`reportTitle`（报告标题）**：
   - 采用固定格式：`{核心舆情事件简述}风险排查分析报告`（例如：`国际航协下调2026年全球航空业利润预测风险排查分析报告`）。
2. **`reportSummary`（对应报告「一、排查摘要」，纯文本，不超过 300 字）**：
   - 使用单段纯文本（不带 `#` 标题或 `**` Markdown 标记），严格按以下句式组织：
     > `{事件简述}，经四阶段全链路排查：该舆情事件置信度{高/中/低}、锚定{主锚点对应的行业或主体客户}，传导识别{K}条链路（{链路1}/{链路2}/...），匹配我行信贷客户命中{M}户，合计用信{X}元。`
   - 若未命中行内客户（`customers = []`），写明 `匹配我行信贷客户命中0户，合计用信0元`；若因假设情景或舆情不属实未开启正式排查，需在句尾简要注明原因。
   - 用信金额必须直接累加步骤 3 宽表 `records[]` 的实时 `usedAmt`（单位与宽表一致为**元**，保留两位小数），严禁估算或编造。
3. **`reportMarkdown`（对应报告「二、分析总结」，Markdown 正文）**：
   - **禁止重复顶层结构**：`reportMarkdown` 不得再输出报告总标题、`一、排查摘要`、`二、分析总结` 顶层标题，也不得在正文末尾重复拼接客户名单表格，更不要写入工具调用次数/分页台账等技术执行过程。
   - **必须严格采用以下固定三段式结构**（直接从 `1.` 开始），忠实汇总阶段一至阶段三的真实结果：
     ```markdown
     1. **舆情事件概述**：概括事件核心事实（发布/发生时间、主体、关键变动与公开数据）。**置信度{高/中/低}**。列出阶段一核验的多条来源及来源等级（如官方媒体、权威媒体、行业权威等），说明事实要素（主体、时间、金额等）是否相互吻合或存在冲突。

     2. **舆情事件解析**：说明事件类型与锚点分类（单一锚点或交叉事件），明确主锚点与辅助锚点（如有），点明核心冲击源与直接作用对象，并补充阶段二核实的关键量化数据或背景依据（假设情景须明确标注非事实属性）。

     3. **风险传导分析**：写明阶段三使用的传导分析模板（如 `宏观市场事件模板（04_宏观市场事件）`），构建三层负面因子树：
        - **第1层（直接）**：<用 `→` 串联直接负面传导链路，多条以分号分隔>
        - **第2层（间接）**：<用 `→` 串联间接负面传导链路，多条以分号分隔>
        - **第3层（传导）**：<用 `→` 串联延伸传导负面链路，多条以分号分隔>
     ```
4. 构造 `news_save_data` 入参：
   - `sessionId`：来自 `<runtime-context>` 的 `current_session_id`
   - `reportTitle`：上述规范报告标题
   - `reportSummary`：上述「一、排查摘要」单段纯文本（**不超过 300 字**）
   - `reportMarkdown`：上述固定三段式「二、分析总结」Markdown 正文
   - `warningDate`：执行当日日期，格式 `yyyy-MM-dd`
   - `sourceBatchNo`：`null`（若无指定批次）
   - `customers`：仅包含步骤 3 在排查宽表命中的客户，每项**仅保留以下两个字段**（无空值、无重复；无命中传 `[]`）：
     - `customerCode`（宽表 `custNo`）
     - `conductionType`（`直接` / `间接` / `传导`）
5. 校验顶层不含 `reportId`/`uid` 等服务端填充字段、`warningDate` 格式正确、`customers` 无重复无空值后，调用 **`news_save_data`** 落库。
6. **`news_save_data` 返回错误时禁止重试**，原样记录 `errorCode` 与 `message`。

### 步骤 5：发布终态阶段结果（`PublishStageResult`）

调用 `news_save_data` 获取响应后，必须调用 `PublishStageResult` 发布终态结果：
- `stage_code`: `"final_report_and_save"`
- `stage_name`: `"结果产出与落库"`
- `status`: 落库成功填 `"success"`；若仅落库失败但报告已产出填 `"failed"`
- `data`: 结构化对象，**成功时必须包含 `uid`**：
  - 成功：`{"saveStatus": "成功", "uid": "<接口返回的uid>", "warningDate": "yyyy-MM-dd", "customerCount": N, "totalUsedAmt": X, "customers": [...]}`
  - 失败：`{"saveStatus": "失败", "errorCode": "<错误码>", "message": "<错误信息原文>", "warningDate": "yyyy-MM-dd", "customerCount": N, "customers": [...]}`
- `summary`: **严格控制在 40~60 字（约 50 字）**，与 `news_save_data.reportSummary` 区分使用，用于前端阶段卡片预览，1 句话带 `**加粗**` 交代宽表命中数、传导分布、用信规模与落库状态，示例：
  `匹配宽表命中 **2 户**（直接1/间接1/传导0），合计用信 **200.00 元**，已落库（UID: `xxx`）。`
- `content_markdown`: 包含四段完整可读内容：
  1. `### 落库回执`（`saveStatus`、`uid` 或 `errorCode`+`message`、`reportTitle`、`warningDate`、`customerCount`）
  2. `### 一、排查摘要`（步骤 4 的 `reportSummary`）
  3. `### 二、分析总结`（步骤 4 的 `reportMarkdown`）
  4. `### 三、排查名单（实时宽表数据）`（Markdown 表格，列顺序：`序号 | 客户名称 | 客户号 | 传导类型 | 条线 | 所属机构 | 业务品种 | 用信余额 | 担保方式`，附 JSON 代码块）

## 关键约束

1. **不在排查宽表中的客户严禁落入排查名单**：仅 `batch_query_cust_info_by_cust_nos` 的 `records[]` 命中的客户才允许进入 `news_save_data.customers[]`。
2. **分批匹配宽表**：候选客户号超过 200 个时按每批 100~200 个分批调用 `batch_query_cust_info_by_cust_nos`，严禁逐户循环查询。
3. 客户字段只能取自实时工具返回数据，严禁编造金额、机构或客户名称；`reportSummary` 中合计用信金额单位与宽表一致（元）。
4. `reportMarkdown` 严格按 `1. 舆情事件概述`、`2. 舆情事件解析`、`3. 风险传导分析` 三段式输出，禁止重复输出报告总标题、`一、排查摘要`、`二、分析总结` 标题或客户明细表格。
5. 调用 `news_save_data` 时 `customers[]` 必须精简为仅含 `customerCode` 和 `conductionType`。
6. `news_save_data` 报错时**禁止重试**，在阶段产物与最终回复中如实呈现失败原因与分析结论。
```
