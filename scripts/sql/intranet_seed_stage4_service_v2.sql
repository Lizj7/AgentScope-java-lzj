-- ============================================================================
-- intranet_seed_stage4_service_v2.sql
-- 目标：新增独立可回滚的「舆情风险排查（阶段四Service化）」v2 智能体及 v2 SKILL 种子配置
--
-- 设计原则与回滚保障：
--   1. 零侵入原 v1：完全不修改或覆盖已发布的 v1 舆情智能体（agent-risk-patrol-analyst /
--      risk-patrol-analyst）及其全部 v1 SKILL、版本、资产与绑定，随时可一键切回 v1 实现零成本回滚；
--   2. 前 3 阶段 100% 与 v1 一致：直接复用现网 v1 舆情智能体的前 3 阶段 SKILL 绑定
--      （risk-news-truth-verification / risk-event-analyze / risk-transmission-analysis），
--      阶段编码、前置约束与产物契约完全一致，仅第 4 阶段（final_report_and_save）切换为 Service 化；
--   3. 仅使用现有 workflow YAML 语法（零门禁改动、无 builtin_tools 扩展字段），
--      通过 final_report_and_save.exit_requires.tools 声明 [ExecuteCustomerScreening, SavePatrolReport]
--      触发平台受控工具按需挂载；
--   4. 权限层彻底隔离旧工具：v2 智能体仅绑定 risk-common-mcp 的 ["bd_search"]，
--      移除 lookup_customer_by_name 与 public-opinion-analyzer-mcp 全部 6 个旧阶段四工具
--      （query_rela_data / search_risk_profile_by_industry / query_cust_info_by_cust_no /
--       batch_query_cust_info_by_cust_nos / query_cust_updown_relations / news_save_data），
--      从权限层彻底杜绝模型绕过 Service 自行调用旧工具；
--   5. 幂等可重复执行：所有写入均使用 INSERT IGNORE 且仅针对新增 v2 主键（<= 36 字符业务 ID），
--      重复执行不报错、不覆盖已有数据，checksum 均按 UTF-8 正文精确计算。
--
-- 资产清单（全部为新增 v2 记录，零改动 v1）：
--   1. pmg_skill                 (2 条)：skill-risk-patrol-orch-v2、skill-risk-patrol-save-v2
--   2. pmg_skill_version         (2 条)：sver-risk-patrol-orch-v2、sver-risk-patrol-save-v2（均为不可变 published）
--   3. pmg_skill_mcp_requirement (1 条)：仅 v2 总控声明 risk-common-mcp 的 ["bd_search"] 依赖；v2 阶段四零 MCP 依赖
--   4. pmg_agent                 (1 条)：agent-risk-patrol-analyst-v2（舆情风险排查（阶段四Service化））
--   5. pmg_agent_skill_binding   (5 条)：总控 v2 + 前 3 阶段沿用 v1 当前版本 + 阶段四 v2
--   6. pmg_agent_mcp_binding     (1 条)：仅绑定 risk-common-mcp 且白名单收敛为 ["bd_search"]
--
-- 执行前置条件：
--   - 请先显式切换目标库（例如：USE riskagent; 或 USE agentscope_platform;）；
--   - 请确认已完成表结构升级（V0014 + V0015）并已部署支持阶段四 Service 化的新版后端；
--   - 请确认库中已初始化 v1 基础种子（pmg_mcp_server 中存在 risk-common-mcp，pmg_skill 中存在前 3 阶段 SKILL）；
--   - 本脚本动态按 name 匹配 risk-common-mcp 与现网 v1 舆情智能体的前 3 阶段 SKILL 版本，
--     兼容标准种子 ID 及内网历史 UUID / 克隆新版本；
--   - 如需主智能体（Super-Agent）自动调度 v2，请在配置中心将 agent-risk-patrol-analyst-v2
--     加入 platform.supervisor.allowed-subagents；直接通过 @ 选择或会话 API 指定 agent_id 即可立即试跑。
-- ============================================================================


-- ============================================================================
-- 一、新增 v2 SKILL 主表记录（pmg_skill，2 条；不修改原 v1 记录）
-- ============================================================================

INSERT IGNORE INTO `pmg_skill` (`id`, `name`, `display_name`, `description`, `status`, `latest_version_id`, `created_at`, `updated_at`, `skill_type`, `oper_no`, `role_no`) VALUES ('skill-risk-patrol-orch-v2', 'risk-patrol-orchestrator-v2', '舆情风险排查总控编排SKILL（阶段四Service化v2）', '阶段四 Service 化舆情风险排查总控工作流：前 3 阶段（真实性核验、事件理解、纯传导分析）与 v1 完全一致，第 4 阶段通过 ExecuteCustomerScreening 与 SavePatrolReport 完成后端确定性排查与受控落库。', 'published', 'sver-risk-patrol-orch-v2', '2026-12-20 12:00:00', '2026-12-20 12:00:00', 'orchestrator', '000080', 'comGroup');

INSERT IGNORE INTO `pmg_skill` (`id`, `name`, `display_name`, `description`, `status`, `latest_version_id`, `created_at`, `updated_at`, `skill_type`, `oper_no`, `role_no`) VALUES ('skill-risk-patrol-save-v2', 'risk-final-report-and-save-v2', '阶段四Service化排查与落库SKILL（v2）', '承接阶段三传导产物，依次调用受控异步工具 ExecuteCustomerScreening、受控落库工具 SavePatrolReport（两节式报告正文，不手抄名单）与 PublishStageResult 完成终态发布与 PDF/Excel 归档。', 'published', 'sver-risk-patrol-save-v2', '2026-12-20 12:00:00', '2026-12-20 12:00:00', 'capability', '000080', 'comGroup');


-- ============================================================================
-- 二、新增 v2 SKILL 不可变发布版本（pmg_skill_version，2 条）
-- ============================================================================

INSERT IGNORE INTO `pmg_skill_version` (`id`, `skill_id`, `version_no`, `markdown`, `checksum`, `status`, `change_note`, `created_at`, `updated_at`) VALUES ('sver-risk-patrol-orch-v2', 'skill-risk-patrol-orch-v2', 1, '---\nname: risk-patrol-orchestrator-v2\ndescription: 内网生产客户舆情风险排查工作流（阶段四Service化v2：前3阶段与v1完全一致，阶段四改用受控异步服务 ExecuteCustomerScreening 与受控落库工具 SavePatrolReport）\nworkflow:\n  version: 1\n  initial: news_truth_verification\n  stages:\n    news_truth_verification:\n      next:\n        - event_analyze\n      exit_requires:\n        tools:\n          - bd_search\n        stage_output: true\n    event_analyze:\n      next:\n        - transmission\n      exit_requires:\n        tools:\n          - bd_search\n        stage_output: true\n    transmission:\n      next:\n        - final_report_and_save\n      exit_requires:\n        stage_output: true\n    final_report_and_save:\n      exit_requires:\n        tools:\n          - ExecuteCustomerScreening\n          - SavePatrolReport\n        stage_output: true\n      terminal: true\n---\n\n# 工作流说明（内网生产版舆情客户风险排查，阶段四 Service 化 v2 版）\n\n## 执行总则（最高优先级，覆盖下文任何描述）\n\n1. 本工作流分为严格顺序执行的四个阶段：`news_truth_verification` → `event_analyze` → `transmission` → `final_report_and_save`（终态）。前 3 个阶段与 v1 舆情排查智能体完全一致，仅第 4 阶段升级为后端确定性 Service 排查与受控落库。\n2. 进入每个阶段前必须先调用 `UpdateStage` 推进阶段，并调用 `load_skill_through_path(skillId="<子SKILL名>", path="SKILL.md")` 加载对应子 SKILL 后严格执行。\n3. **业务参考文档与脚本校验（阶段二、阶段三强制）**：\n   - 阶段二（`risk-event-analyze`）与阶段三（`risk-transmission-analysis`）均附带完整的 `references/` 与 `scripts/validate_output.py`；\n   - 执行前必须按子 SKILL 要求读取对应的 `references/` 文件，并将输出纯 JSON 分别落盘至 `/workspace/work/event_analyze_output.json` 与 `/workspace/work/transmission_output.json`，再调用 `execute` 运行对应的 `scripts/validate_output.py` 校验通过（退出码 0、输出 `OK:`）后，使用 `PublishStageResult`（推荐携带 `artifact_file_ref` 零重复复用已校验 JSON）发布阶段结果。\n4. **阶段三纯传导分析边界（严禁调用业务 MCP 工具）**：\n   - 阶段三 `transmission` **只输出受影响企业和行业清单及三层负面因子树，严禁调用任何业务 MCP 工具**。\n   - 全部客户查号、行业检索、上下游关系拓展、关联图谱扩围、宽表匹配与排查名单落库统一在阶段四由后端 Service 执行。\n5. **阶段四 Service 化执行边界（强制）**：\n   - 阶段四 `final_report_and_save` 严禁手抄客户名单，也无需手工循环查询宽表或翻页台账；\n   - 必须依次执行 `ExecuteCustomerScreening`（后端异步完成四渠道排查、宽表核验与 `work/screening_result.json` 原子落盘）→ 恢复后撰写报告文案并调用 `SavePatrolReport`（传入 `screening_result_file_ref: "work/screening_result.json"` 完成 SHA-256 核验与幂等落库）→ 调用 `PublishStageResult`（传 `artifact_file_ref: "work/screening_result.json"` 及 `data.uid`）结束流程。\n6. **阶段摘要（`PublishStageResult.summary`）全局格式规范**：\n   - 每个阶段的 `summary` 必须极度精炼，**严格控制在 40~60 字（约 50 字）**，采用 Markdown 格式并**必须用 `**加粗**` 突出核心结论与关键数字**（1 句紧凑话，方便前端卡片预览加粗样式），禁止展开解释；完整细节一律放入 `content_markdown`。\n\n## 阶段一 `news_truth_verification`（舆情真实性校验）\n加载子 SKILL `risk-news-truth-verification`（`SKILL.md`），使用 `bd_search` 完成真实性校验、置信度评分与主体锚点初判，调用 `PublishStageResult` 发布结果。\n\n## 阶段二 `event_analyze`（事件理解）\n加载子 SKILL `risk-event-analyze`（`SKILL.md`），读取 `references/event-rules.md` 与 `references/output-schema.json`，严格执行四前置关卡、五类锚点与双轨道规则，调用 `bd_search` 做有限事实核实（确保证实/证伪/冲突来源均含非空 `url` 和 `date`），将纯 JSON 写入 `/workspace/work/event_analyze_output.json` 并运行 `python3 /workspace/skills/risk-event-analyze/scripts/validate_output.py /workspace/work/event_analyze_output.json` 校验通过，最后调用 `PublishStageResult` 发布结果。\n\n## 阶段三 `transmission`（传导分析 — 不调用业务工具）\n加载子 SKILL `risk-transmission-analysis`（`SKILL.md`），读取 `/workspace/work/event_analyze_output.json`（或阶段二上下文 JSON），按要求读取 `references/shared-rules.md`、`references/taxonomy.md`、`references/output-schema.json` 及匹配当前卡片的对应模板 `references/template-0x-*.md`。**严禁调用任何业务 MCP 工具**，仅输出受影响企业清单（`affected_enterprises[]`）、受影响行业清单（`affected_industries[]`）与三层负面因子树，将纯 JSON 写入 `/workspace/work/transmission_output.json` 并运行 `python3 /workspace/skills/risk-transmission-analysis/scripts/validate_output.py /workspace/work/transmission_output.json` 校验通过，最后调用 `PublishStageResult` 发布结果。\n\n## 阶段四 `final_report_and_save`（后端确定性排查 Service 与受控落库，终态）\n加载子 SKILL `risk-final-report-and-save-v2`（`SKILL.md`），严格按 3 步执行：\n1. 调用受控异步工具 `ExecuteCustomerScreening`（`transmission_artifact_ref: "work/transmission_output.json"`），等待后端 Service 完成 A/B/C/D 四渠道排查、宽表核验并落盘 `work/screening_result.json`（含逐户 `relation_desc` 与 `conduction_path`）；\n2. 异步作业完成恢复后，严格依据返回的精确统计摘要与前 3 阶段分析结论撰写 `report_title`、`report_summary`（≤300 字单段纯文本）和两节式 `report_markdown`（仅含 `1. 舆情事件概述` 与 `2. 舆情事件解析`），调用 `SavePatrolReport`（传 `screening_result_file_ref: "work/screening_result.json"`，严禁手抄客户名单）落库并获取 `uid`；\n3. 调用 `PublishStageResult`（传 `stage_code: "final_report_and_save"`、`artifact_file_ref: "work/screening_result.json"` 及携带 `uid` 的 `data`）完成终态发布与 PDF/Excel 归档。\n\n## 最终答案格式要求\n最终答案须包含：落库回执信息（`saveStatus`、`uid` 或错误原因、`reportTitle`、`warningDate`、`customerCount`、`totalUsedAmt`）以及四阶段结构化核心分析摘要。\n\n## 数据传递规则\n- 每个阶段完成后必须调用 `PublishStageResult` 将本阶段产物发布到 `content_markdown`；\n- 阶段二产出的 JSON 落盘 `/workspace/work/event_analyze_output.json`（推荐通过 `artifact_file_ref` 发布），供阶段三直接读取；\n- 阶段三产出的 JSON 落盘 `/workspace/work/transmission_output.json`（推荐通过 `artifact_file_ref` 发布），供阶段四 `ExecuteCustomerScreening` 直接读取；\n- 阶段四由后端 Service 产出 `/workspace/work/screening_result.json` 并由 `SavePatrolReport` 与 `PublishStageResult`（`artifact_file_ref: "work/screening_result.json"`）受控复用。\n', '21b2f1f3728afeb81d40d3f93f3347330d044cbacfe5e0273aaa8cf17e066945', 'published', '新增阶段四 Service 化总控编排 SKILL（独立 v2，前 3 阶段与 v1 一致，仅第 4 阶段切换为 ExecuteCustomerScreening + SavePatrolReport）', '2026-12-20 12:00:00', '2026-12-20 12:00:00');

INSERT IGNORE INTO `pmg_skill_version` (`id`, `skill_id`, `version_no`, `markdown`, `checksum`, `status`, `change_note`, `created_at`, `updated_at`) VALUES ('sver-risk-patrol-save-v2', 'skill-risk-patrol-save-v2', 1, '---\nname: risk-final-report-and-save-v2\ndescription: 阶段四 Service 化排查与落库 SKILL（v2）：调用受控异步排查服务 ExecuteCustomerScreening 生成 work/screening_result.json，基于返回摘要撰写报告文案并调用 SavePatrolReport 受控落库，最后调用 PublishStageResult 完成终态发布与归档。\n---\n\n# Final Report & Save Skill v2（后端 Service 确定性排查与受控落库）\n\n本阶段承接阶段三（`transmission`）落盘的 `work/transmission_output.json`，不再由模型手工调用旧业务 MCP 工具，而是通过平台受控工具完成确定性 3 步闭环：\n**步骤 1 调用 `ExecuteCustomerScreening` → 步骤 2 撰写文案并调用 `SavePatrolReport` → 步骤 3 调用 `PublishStageResult` 发布终态并触发 PDF/Excel 归档**。\n\n## 输入\n\n- **必需输入**：阶段三校验通过并落盘的 `work/transmission_output.json`（由后端 `ExecuteCustomerScreening` 直接从任务工作区读取）。\n- **上游结论**：阶段一（真实性核验与来源等级）、阶段二（事件理解、主/辅锚点与量化依据）、阶段三（传导范围与开关判定）已发布的阶段结论。\n\n## 工作流（严格按以下 3 步顺序执行）\n\n### 步骤 1：调用 `ExecuteCustomerScreening` 执行后端异步排查\n\n1. 直接调用受控异步工具 **`ExecuteCustomerScreening`**，传入参数：\n   ```json\n   {\n     "transmission_artifact_ref": "work/transmission_output.json"\n   }\n   ```\n2. 后端异步 Service 自动完成以下全部确定性逻辑，**模型不得自行重复查询或编造**：\n   - 检查 `analysis_status` 与 `formal_screening_allowed` 开关（假设情景或无可分析对象自动短路跳过，输出空名单与明确 `skip_reason`）；\n   - 按统一口径执行 A 渠道（具名企业查号）、B 渠道（行业检索）、C 渠道（上下游关系拓展）、D 渠道（行内关联图谱扩围）四渠道排查与最高传导级别合并（`直接 > 间接 > 传导`）；\n   - 批量核验行内排查宽表 `bsg_news_cust_profile_snapshot`，自动生成逐户关联关系（`relation_desc`）与完整风险传导路径（`conduction_path`），精确汇总用信余额并原子落盘至 `work/screening_result.json`（附 SHA-256 指纹）。\n3. 提交后任务会进入 `waiting_async_job` 挂起并实时向前端推送排查进度；作业完成后系统自动在**只读工作区**恢复本轮，并将精简回执 JSON 回填为工具结果，关键字段包括：\n   - `job_id`、`result_file_ref`（固定为 `"work/screening_result.json"`）、`result_sha256`\n   - `summary_json.formal_screening_executed`、`summary_json.skip_reason`\n   - `summary_json.summary`：`total_customers`（精确命中户数）、`direct_count`、`indirect_count`、`conduction_count`、`total_used_amt`（精确合计用信金额，单位：元，保留两位小数）、`not_found_count`\n   - `summary_json.channel_stats`、`summary_json.warnings`、`summary_json.sample_records`（前 N 条代表客户样例）。\n4. 若需确认当日日期，可调用 `GetCurrentTime` 获取准确 `yyyy-MM-dd` 日期；**严禁尝试篡改 `work/screening_result.json` 或绕过 Service 手工查询**。\n\n### 步骤 2：撰写报告文案并调用 `SavePatrolReport` 受控落库\n\nPDF 报告与前端报告页签会自动拼装「报告标题 + 报告日期/推送人 + 一、排查摘要 + 二、分析总结 + 三、排查名单表格（换页展示 10 列含关联关系）」，Excel 导出自动承载 11 列全量明细（含关联关系与传导路径）。请基于阶段一~三真实结论与步骤 1 返回的精确统计摘要，撰写如下字段并调用 **`SavePatrolReport`**（严格使用 snake_case 参数名）：\n\n1. **`report_title`（报告标题，必填）**：\n   - 固定格式：`{核心舆情事件简述}风险排查分析报告`（例如：`某集团债券违约事件风险排查分析报告`）。\n2. **`report_summary`（对应 PDF「一、排查摘要」，必填，单段纯文本，严格不超过 300 字）**：\n   - 使用单段纯文本（**不得包含 `#` 标题或 `**` Markdown 标记**），严格按以下句式组织：\n     > `{事件简述}，经四阶段全链路排查：该舆情事件置信度{高/中/低}、锚定{主锚点对应的行业或主体}，传导识别{K}条链路（{核心链路简述}），匹配我行信贷客户命中{total_customers}户，合计用信{total_used_amt}元。`\n   - **数字零偏差约束**：命中户数与合计用信金额（单位：元，保留两位小数）**必须逐字采用**步骤 1 返回的 `summary_json.summary.total_customers` 与 `summary_json.summary.total_used_amt`，严禁估算、四舍五入改写或自行重算；\n   - 若 `formal_screening_executed == false` 或命中 0 户，须写明 `匹配我行信贷客户命中0户，合计用信0.00元`，并在句尾简要注明 `skip_reason`（如假设情景或舆情不属实未开启正式排查）。\n3. **`report_markdown`（对应 PDF「二、分析总结」，必填，Markdown 正文）**：\n   - **严格对齐最新 A4 横排 PDF 模板约定：仅撰写以下两节（直接从 `1.` 开始），不再另起第三节**——逐户关联关系（`relation_desc`）与完整传导路径（`conduction_path`）已由后端排查 Service 精确写入排查名单，由 PDF 名单表与 Excel 明细表统一承载，避免报告正文冗余；\n   - **禁止重复顶层结构与名单**：不得输出报告总标题、`一、排查摘要`、`二、分析总结` 顶层标题，不得手抄或拼接客户明细表格，不得写入异步作业/工具调用等技术执行细节；\n   - 固定两节格式：\n     ```markdown\n     1. **舆情事件概述**：概括事件核心事实（发生/披露时间、核心主体、关键变动与公开数据）。**置信度{高/中/低}**。列出阶段一核验的多条权威来源及来源等级（官方/监管/权威媒体等），说明事实要素（主体、时间、金额等）是否相互吻合或存在冲突。\n\n     2. **舆情事件解析**：说明事件类型与主/辅锚点分类，点明核心冲击源与直接作用对象，补充阶段二核实的关键量化数据或背景依据；若为假设情景须明确标注非事实属性及正式排查开关状态。\n     ```\n4. **`warning_date`（预警日期，必填）**：执行当日日期，严格 `yyyy-MM-dd` 格式。\n5. **`source_batch_no`（可选）**：无指定来源批次时省略或留空。\n6. **`screening_result_file_ref`（必填）**：固定传入 `"work/screening_result.json"`（即步骤 1 返回的 `result_file_ref`）。**严禁手抄客户名单**，后端会校对 `result_sha256` 指纹后自动从磁盘全量读取全部去重客户（含 `relation_desc` 与 `conduction_path`）并执行会话级幂等落库。\n7. 调用 `SavePatrolReport` 后检查回执：\n   - 成功时获取 `uid`、`saveStatus`、`customerCount`、`totalUsedAmt`、`warningDate`（如遇恢复重试，后端按同会话幂等复用原 `uid` 并返回 `alreadySaved: true`，直接视为成功进入步骤 3）；\n   - 若因参数校验（如 `report_summary` 超过 300 字）返回 `ERROR`，修正参数后重新调用；若返回数据库持久化失败（`save_failed`），禁止盲目死循环重试，如实记录错误原因进入步骤 3。\n\n### 步骤 3：调用 `PublishStageResult` 完成终态发布与归档\n\n获取 `SavePatrolReport` 回执后，必须调用 **`PublishStageResult`** 完成终态发布，驱动任务归档（自动产出分析过程 `.md`、A4 横排 10 列排查报告 `.pdf` 与 11 列排查名单 `.xlsx`）：\n\n- `stage_code`: `"final_report_and_save"`\n- `stage_name`: `"结果产出与落库"`\n- `status`: 落库成功填 `"success"`；落库失败填 `"failed"`\n- `artifact_file_ref`: `"work/screening_result.json"`（复用后端已落盘的完整排查 JSON，零重复生成）\n- `summary`: **严格控制在 40~60 字（约 50 字）**，与 `report_summary` 区分使用，用于前端阶段卡片预览，1 句话带 `**加粗**` 交代精确命中户数、传导分布、合计用信规模与落库 UID，示例：\n  `后端Service核验命中 **2 户**（直接1/间接1/传导0），合计用信 **200.00 元**，已落库（UID: `xxx`）。`\n- `data`: 轻量结构化落库回执对象，**成功时必须包含 `uid`**（严禁手抄全量客户数组）：\n  - 成功：`{"saveStatus": "成功", "uid": "<SavePatrolReport返回的uid>", "warningDate": "yyyy-MM-dd", "customerCount": N, "totalUsedAmt": "X.XX"}`\n  - 失败：`{"saveStatus": "失败", "code": "<错误码>", "message": "<错误信息原文>", "warningDate": "yyyy-MM-dd", "customerCount": N}`\n- `content_markdown`: 包含精炼可读的三段正文（严禁手抄全量客户 JSON 或全量明细表，后端会依据 `artifact_file_ref` 自动水合完整结构化数据）：\n  1. `### 落库回执`（`saveStatus`、`uid` 或 `code`+`message`、`reportTitle`、`warningDate`、`customerCount`、`totalUsedAmt`）\n  2. `### 一、排查摘要`（步骤 2 的 `report_summary`）\n  3. `### 二、分析总结`（步骤 2 的两节式 `report_markdown`）\n\n## 关键约束\n\n1. **严禁手抄客户名单**：全量排查客户（含 `relation_desc` 与 `conduction_path`）必须由 `ExecuteCustomerScreening` 落盘 `work/screening_result.json` 并由 `SavePatrolReport` 校验 SHA-256 后从磁盘读取落库。\n2. **数据绝对一致**：`report_summary`、`PublishStageResult.summary`、`data` 与最终回复中的命中户数、传导分布及合计用信金额（元，保留两位小数）必须与 `ExecuteCustomerScreening` / `SavePatrolReport` 回执完全一致。\n3. **报告正文严格两节**：`report_markdown` 仅撰写 `1. 舆情事件概述` 与 `2. 舆情事件解析` 两节，不再输出额外章节，禁止重复输出报告总标题、顶层章节标题或客户名单表格。\n4. **`report_summary` 硬上限**：必须为单段纯文本且严格 ≤ 300 字，避免被 `SavePatrolReport` 参数校验拒绝。\n', '25c1fec65eea3655d728b1dcbf896e212714a842b66e040f6dcce1ce233596bc', 'published', '新增阶段四 Service 化排查与落库 SKILL（独立 v2，3 步闭环、两节式 report_markdown，严禁手抄名单）', '2026-12-20 12:00:00', '2026-12-20 12:00:00');


-- ============================================================================
-- 三、新增 v2 SKILL MCP 依赖声明（pmg_skill_mcp_requirement，1 条）
--     仅 v2 总控声明前 3 阶段必需的 bd_search；v2 阶段四零业务 MCP 依赖
-- ============================================================================

INSERT IGNORE INTO `pmg_skill_mcp_requirement` (`id`, `skill_id`, `mcp_server_id`, `required_tools_json`, `required`, `created_at`, `updated_at`)
SELECT 'sreq-orch-v2-common-v1', 'skill-risk-patrol-orch-v2', m.`id`, '["bd_search"]', 1, '2026-12-20 12:00:00', '2026-12-20 12:00:00'
FROM `pmg_mcp_server` m
WHERE m.`name` = 'risk-common-mcp'
LIMIT 1;


-- ============================================================================
-- 四、新增独立可回滚 v2 舆情排查智能体（pmg_agent，1 条）
--     优先自动继承现网 v1 舆情智能体（risk-patrol-analyst）的模型/温度/迭代次数/归属配置；
--     若目标库尚无 v1 记录，则按标准种子默认参数写入（deepseek-chat-v4 / 0.0 / 80）
-- ============================================================================

INSERT IGNORE INTO `pmg_agent` (`id`, `name`, `description`, `system_prompt`, `model_provider`, `model_name`, `temperature`, `max_iterations`, `status`, `created_at`, `updated_at`, `oper_no`, `role_no`)
SELECT
    'agent-risk-patrol-analyst-v2',
    '舆情风险排查（阶段四Service化）',
    '内网舆情风险排查专职子智能体（阶段四Service化v2，独立可回滚）：前3阶段（真实性核验、事件理解+脚本校验、纯传导分析+脚本校验）与原v1完全一致；阶段四改由后端确定性异步排查服务 ExecuteCustomerScreening 与受控落库工具 SavePatrolReport 执行。',
    '你是一个银行风险管理舆情分析智能体（阶段四Service化v2版），专门处理\'输入一条舆情信息，前3阶段严格按业务提供的真实性核验、事件理解与纯传导分析 SKILL（含全部 references 与 validate_output.py）完成分析，第4阶段通过受控异步排查服务 ExecuteCustomerScreening 与受控落库工具 SavePatrolReport 完成确定性排查、两节式报告撰写与幂等落库\'全链路任务。',
    a.`model_provider`,
    a.`model_name`,
    a.`temperature`,
    a.`max_iterations`,
    'active',
    '2026-12-20 12:00:00',
    '2026-12-20 12:00:00',
    a.`oper_no`,
    a.`role_no`
FROM `pmg_agent` a
WHERE a.`name` = 'risk-patrol-analyst'
LIMIT 1;

INSERT IGNORE INTO `pmg_agent` (`id`, `name`, `description`, `system_prompt`, `model_provider`, `model_name`, `temperature`, `max_iterations`, `status`, `created_at`, `updated_at`, `oper_no`, `role_no`) VALUES ('agent-risk-patrol-analyst-v2', '舆情风险排查（阶段四Service化）', '内网舆情风险排查专职子智能体（阶段四Service化v2，独立可回滚）：前3阶段（真实性核验、事件理解+脚本校验、纯传导分析+脚本校验）与原v1完全一致；阶段四改由后端确定性异步排查服务 ExecuteCustomerScreening 与受控落库工具 SavePatrolReport 执行。', '你是一个银行风险管理舆情分析智能体（阶段四Service化v2版），专门处理\'输入一条舆情信息，前3阶段严格按业务提供的真实性核验、事件理解与纯传导分析 SKILL（含全部 references 与 validate_output.py）完成分析，第4阶段通过受控异步排查服务 ExecuteCustomerScreening 与受控落库工具 SavePatrolReport 完成确定性排查、两节式报告撰写与幂等落库\'全链路任务。', 'openai', 'deepseek-chat-v4', 0.0, 80, 'active', '2026-12-20 12:00:00', '2026-12-20 12:00:00', '000080', 'comGroup');


-- ============================================================================
-- 五、v2 智能体 SKILL 绑定（pmg_agent_skill_binding，5 条）
--     1) 总控绑定 v2（sver-risk-patrol-orch-v2）
--     2) 前 3 阶段直接继承现网 v1 舆情智能体当前启用版本（无 v1 时按 pmg_skill.latest_version_id 兜底）
--     3) 阶段四绑定 v2（sver-risk-patrol-save-v2）
-- ============================================================================

INSERT IGNORE INTO `pmg_agent_skill_binding` (`id`, `agent_id`, `skill_id`, `skill_version_id`, `enabled`, `created_at`, `updated_at`, `binding_role`) VALUES ('bind-patrol-v2-orch', 'agent-risk-patrol-analyst-v2', 'skill-risk-patrol-orch-v2', 'sver-risk-patrol-orch-v2', 1, '2026-12-20 12:00:00', '2026-12-20 12:00:00', 'orchestrator');

INSERT IGNORE INTO `pmg_agent_skill_binding` (`id`, `agent_id`, `skill_id`, `skill_version_id`, `enabled`, `created_at`, `updated_at`, `binding_role`)
SELECT
    CASE s.`name`
        WHEN 'risk-news-truth-verification' THEN 'bind-patrol-v2-truth'
        WHEN 'risk-event-analyze' THEN 'bind-patrol-v2-event'
        WHEN 'risk-transmission-analysis' THEN 'bind-patrol-v2-trans'
    END AS `id`,
    'agent-risk-patrol-analyst-v2' AS `agent_id`,
    b.`skill_id`,
    b.`skill_version_id`,
    1 AS `enabled`,
    '2026-12-20 12:00:00' AS `created_at`,
    '2026-12-20 12:00:00' AS `updated_at`,
    'capability' AS `binding_role`
FROM `pmg_agent` a
JOIN `pmg_agent_skill_binding` b ON b.`agent_id` = a.`id` AND b.`enabled` = 1
JOIN `pmg_skill` s ON s.`id` = b.`skill_id`
WHERE a.`name` = 'risk-patrol-analyst'
  AND s.`name` IN ('risk-news-truth-verification', 'risk-event-analyze', 'risk-transmission-analysis');

INSERT IGNORE INTO `pmg_agent_skill_binding` (`id`, `agent_id`, `skill_id`, `skill_version_id`, `enabled`, `created_at`, `updated_at`, `binding_role`)
SELECT
    CASE s.`name`
        WHEN 'risk-news-truth-verification' THEN 'bind-patrol-v2-truth'
        WHEN 'risk-event-analyze' THEN 'bind-patrol-v2-event'
        WHEN 'risk-transmission-analysis' THEN 'bind-patrol-v2-trans'
    END AS `id`,
    'agent-risk-patrol-analyst-v2' AS `agent_id`,
    s.`id` AS `skill_id`,
    s.`latest_version_id` AS `skill_version_id`,
    1 AS `enabled`,
    '2026-12-20 12:00:00' AS `created_at`,
    '2026-12-20 12:00:00' AS `updated_at`,
    'capability' AS `binding_role`
FROM `pmg_skill` s
WHERE s.`name` IN ('risk-news-truth-verification', 'risk-event-analyze', 'risk-transmission-analysis')
  AND s.`latest_version_id` IS NOT NULL;

INSERT IGNORE INTO `pmg_agent_skill_binding` (`id`, `agent_id`, `skill_id`, `skill_version_id`, `enabled`, `created_at`, `updated_at`, `binding_role`) VALUES ('bind-patrol-v2-save', 'agent-risk-patrol-analyst-v2', 'skill-risk-patrol-save-v2', 'sver-risk-patrol-save-v2', 1, '2026-12-20 12:00:00', '2026-12-20 12:00:00', 'capability');


-- ============================================================================
-- 六、v2 智能体 MCP 绑定（pmg_agent_mcp_binding，1 条）
--     仅保留前 3 阶段所需的 risk-common-mcp ["bd_search"]；
--     彻底移除 lookup_customer_by_name 及 public-opinion-analyzer-mcp 全部 6 个旧阶段四工具
-- ============================================================================

INSERT IGNORE INTO `pmg_agent_mcp_binding` (`id`, `agent_id`, `mcp_server_id`, `enabled`, `tool_allowlist_json`, `created_at`, `updated_at`)
SELECT 'bind-patrol-v2-mcp-common', 'agent-risk-patrol-analyst-v2', m.`id`, 1, '["bd_search"]', '2026-12-20 12:00:00', '2026-12-20 12:00:00'
FROM `pmg_mcp_server` m
WHERE m.`name` = 'risk-common-mcp'
LIMIT 1;


-- ============================================================================
-- 七、执行后核验参考 SQL（只读）
-- ============================================================================
-- 1. 对照 v1 与 v2 智能体基础信息（预期两条并存、v1 零改动）：
-- SELECT id, name, model_name, temperature, max_iterations, status FROM `pmg_agent`
-- WHERE id IN ('agent-risk-patrol-analyst', 'agent-risk-patrol-analyst-v2') ORDER BY id;
--
-- 2. 对照 v1 与 v2 的 SKILL 绑定（预期前 3 阶段完全一致，仅总控与阶段四为 v2）：
-- SELECT a.id AS agent_id, a.name AS agent_name, b.binding_role, s.name AS skill_name, sv.id AS skill_version_id, sv.version_no
-- FROM `pmg_agent` a
-- JOIN `pmg_agent_skill_binding` b ON b.agent_id = a.id AND b.enabled = 1
-- JOIN `pmg_skill` s ON s.id = b.skill_id
-- JOIN `pmg_skill_version` sv ON sv.id = b.skill_version_id
-- WHERE a.id IN ('agent-risk-patrol-analyst', 'agent-risk-patrol-analyst-v2')
-- ORDER BY a.id, b.binding_role DESC, s.name;
--
-- 3. 对照 v1 与 v2 的 MCP 绑定（预期 v2 仅绑定 risk-common-mcp 且白名单仅为 ["bd_search"]）：
-- SELECT a.id AS agent_id, a.name AS agent_name, m.name AS mcp_name, bm.tool_allowlist_json
-- FROM `pmg_agent` a
-- JOIN `pmg_agent_mcp_binding` bm ON bm.agent_id = a.id AND bm.enabled = 1
-- JOIN `pmg_mcp_server` m ON m.id = bm.mcp_server_id
-- WHERE a.id IN ('agent-risk-patrol-analyst', 'agent-risk-patrol-analyst-v2')
-- ORDER BY a.id, m.name;
