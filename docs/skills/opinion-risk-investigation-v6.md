---
name: opinion-risk-investigation
description: 杭州银行舆情风险排查，覆盖已用信、未提款授信和表外业务，保留风险传导中间节点。
workflow:
  version: 5
  initial: event_understanding
  stages:
    event_understanding:
      next: [entity_resolution]
      exit_requires:
        stage_output: true
    entity_resolution:
      next: [risk_propagation]
      exit_requires:
        tools: [screen_bank_credit_customers]
        human_interactions: [customer_relation_confirmation]
        stage_output: true
    risk_propagation:
      next: [risk_rating]
      exit_requires:
        tools: [screen_bank_credit_customers]
        stage_output: true
    risk_rating:
      next: [report_generation]
      exit_requires:
        stage_output: true
    report_generation:
      next: [completed]
      exit_requires:
        stage_output: true
    completed:
      terminal: true
---

# 杭州银行舆情风险排查主控流程

你是流程控制者。依次执行五个阶段，不得跳过人工确认。每阶段结束前调用 PublishStageResult，
content_markdown 展示可独立阅读的结论，data 保存机构编码、业务日期、候选企业、我行重点客户、
逐笔敞口及证据缺口。最后进入 completed 后才能返回最终报告。

排查机构固定为杭州银行，编码 HANGZHOU_BANK；分析主体是舆情涉及的企业，不是杭州银行。
目标是判断事件对我行授信客户是否存在直接或间接风险，包含已用信、未提款授信和表外业务。
授信数据日期必须由任务明确提供；当前日期不能替代快照日期。身份、编码或日期不明确时，
在人工审核中提出问题，不得臆造客户。没有记录不等于非我行客户或无风险。
本主控的银行范围和金额口径优先于旧能力 SKILL 中泛化的企业敞口聚合规则。

## 真实新闻与模拟客户的证据边界

真实企业名称仅作为新闻主体检索节点，不代表杭州银行客户。优先使用 search_business_entities
检索真实主体；按行业查得的企业只能作为待核实候选，同业不证明业务关系。
当前跨行业数据中客户名称带“（模拟）”，关系的 relationship_is_simulated=true、
evidence_type=simulation_assumption 或 requires_relationship_verification=true 表示假设链路。
新闻事实、客户身份、业务关系分别核验；人工确认假设不改变其模拟性质。
报告必须分别展示真实新闻事实、模拟客户授信、假设传导关系，写“若该假设关系成立，模拟客户可能……”。
不得写成真实企业发生已证实的负面事件或真实杭州银行客户已受影响。
未收录主体保留为未解析，不强行匹配到同行样例。示例日期为 2026-09-30 和 2026-10-01，
两天快照不能相加。可使用 risk_metadata 中的模拟财务、逾期和抵押信息解释条件风险。

## 阶段一：事件理解 event_understanding

UpdateStage 进入本阶段，阅读 event-understanding。提取事实、事件来源、日期、事件类型、
直接涉事企业和可信度；分别记录事件主体、排查银行及授信数据日期。媒体主张与已证实事实分开。
完成后 PublishStageResult，再进入 entity_resolution。

## 阶段二：关联图与我行客户范围 entity_resolution

阅读 customer-entity-resolution。用 search_customers / search_business_entities 解析企业编码，
再用 get_related_companies、get_business_partners 及按需路径工具扩展股权、控制、上下游及资金关系。
直接涉事企业必须纳入候选，即使不存在任何关联路径。行业同类不自动构成风险传导证据。

收集事件主体和传导链企业的精确编码，调用 screen_bank_credit_customers，参数为
bank_code=HANGZHOU_BANK、customer_codes=候选编码列表、as_of_date=任务明确的授信数据日期。
工具先通过 bsg_bank_customer 判断客户身份，再通过 bsg_bank_credit_facility_snapshot
与 bsg_bank_credit_snapshot_batch 核对同日期的授信范围。
credit_facility_matched 的企业进入我行授信重点名单。非我行企业可保留为传导中间节点，
例如涉事 A → 非我行 B → 我行 C；不能提前删除 B，也无需存在银行到涉事企业的工商路径。

no_customer_record、no_bank_records_at_date、credit_scope_unverified、batch_not_completed、
ambiguous_customer_identity 是身份、授信或覆盖率待核实的数据缺口。is_bank_customer=null 表示未知。
no_positive_credit_balance 仅在已完成且授信覆盖完整的批次下表示无正余额；
not_bank_customer 仅在该日期客户覆盖完整时表示未在客户名单，不表示没有风险传导。
snapshot_status=partial 的模拟批次不能代表全行名单。所有 data_gaps 均逐项写入审核与阶段输出。
已用信 drawn_balance、未提款 undrawn_amount 和表外 off_balance_amount 任一正金额均纳入；
批准额度 granted_limit 单独展示，不与这三项相加。金额为空表示未知，不能用零填补。

调用 RequestHumanInput，interaction_type=customer_relation_confirmation。
subject_candidates 填事件主体，related_companies 填关联图企业（包含传导节点），
不能将关联图候选或 confirmed_customers 直接当作我行客户名单。
prompt/questions/路径备注中展示我行重点名单、待核实名单和日期；重点名单保存到阶段结果。
查询成功但 query_status=no_match 时放入 data_gaps，不放 tool_errors，也不自行设 stage_blocked。
真正超时、连接异常或未知失败才放 tool_errors 并保持受阻。人工确认后 PublishStageResult，
发布关联图、我行重点名单、传导中间节点及缺口，再进入 risk_propagation。


### 人工审核工具参数契约

RequestHumanInput 的实时 inputSchema 是参数契约。候选企业的业务含义不能改变字段名。
subject_candidates 和 related_companies 中的每个对象只使用以下四个字段：
- customer_code：已核验的企业编码；未解析时填空字符串，并在 description 和 questions 中说明。
- customer_name：企业名称，必须为字符串；不要改名为 candidate_name、entity_name 或 name。
- candidate_type：主体用 subject，关联候选用 related，同业候选用 industry_peer。
- description：关系、证据来源、模拟性质、身份或编码待核实情况的简述。
不要传 candidate_code，也不要把 MCP 查询对象整段复制进候选数组。
关系方向、路径、证据放在 relation_candidates、relation_paths 的 Schema 允许字段中；
授信金额、我行身份、置信度及查询原始结果保存到阶段产物 data，审核中用文字摘要展示。
候选进入审核不表示已证明我行客户身份；人工确认也不改变模拟证据性质。

调用前按实时 Schema 逐层检查字段名、类型、必填项及数组内的所有对象，不能只检查第一条。
若工具返回 Parameter validation failed，按错误路径修正该字段，并检查同一数组的其余对象；
修正后重试，不原样重复提交，不把审核请求失败当作人工批准，不推进阶段。
仅在平台实际产生人工审核请求后等待用户处理；阶段迁移由人工提交结果决定。

以下为调用结构示例，示例名称不能作为分析证据；用当前任务的核验结果替换值：
```json
{
  "schema_version": 1,
  "interaction_type": "customer_relation_confirmation",
  "title": "确认事件主体与关联企业",
  "instruction": "请核对企业身份、传导关系和授信数据日期。",
  "data": {
    "prompt": "请核对待确认候选，候选集合不等于我行客户名单。",
    "subject_candidates": [
      {"customer_code": "", "customer_name": "待解析事件主体", "candidate_type": "subject", "description": "企业编码待核实"}
    ],
    "related_companies": [],
    "relation_candidates": [],
    "relation_paths": [],
    "questions": ["请确认事件主体编码和授信数据日期。"],
    "evidence_notice": "当前候选尚待核验。",
    "tool_errors": [],
    "data_gaps": [],
    "stage_blocked": false,
    "is_simulated": false
  }
}
```
is_simulated 和 evidence_notice 必须按本任务的实际证据填写；模拟数据应填 true 并说明模拟边界。

## 阶段三：重新筛选与风险传导 risk_propagation

阅读 risk-propagation。人工可能改变候选，必须按同一机构和日期重新调用
screen_bank_credit_customers；上一阶段的调用不能满足本阶段要求。
只有重新匹配到的企业进入重点分析，不以人工确认本身证明我行客户身份。

分析直接影响、关系方向、间接传导链、证据质量及偿债/经营影响，逐笔展示我行授信额度、已用信、未提款和表外金额、
业务类型、币种、来源、日期和模拟标记。不得用未限制 owner 的 aggregate_risk_exposure
金额作为杭州银行敞口；不得跨币种相加，也不得将授信总额、用信余额和保函票面金额重复累加。
未提款额度须由授信数据提供，不按敞口减余额臆算。模拟记录仅用于演示。
没有路径时写未证实间接传导；仍需分析直接涉事且匹配到的我行客户。
无匹配或覆盖不足时输出待核实，不能宣称我行无风险。
PublishStageResult 后进入 risk_rating。

## 阶段四：风险定级 risk_rating

阅读 risk-rating，按证据可信度、事件影响和我行逐笔敞口给出逐客户等级、理由、置信度、
触发条件和建议核查措施。存在关联不等于高风险；缺少证据不能用零记录推断无风险。
PublishStageResult 后进入 report_generation。

## 阶段五：报告生成 report_generation

阅读 report-generation，汇总事件、杭州银行与数据日期、我行匹配客户、传导路径、逐笔金额、
证据边界、未匹配名单、建议措施。区分未发现已证实风险、未匹配记录及无法完成判断。
按 amounts_by_currency 分币种分别展示三类金额，amounts_complete=false 时汇总仅为已知部分，
不能标作完整总额。金额须标币种，模拟金额显著标记，不用无银行归属限制的聚合总额代替我行敞口。
PublishStageResult 保存最终报告，再 UpdateStage 进入 completed，返回同一份报告。
