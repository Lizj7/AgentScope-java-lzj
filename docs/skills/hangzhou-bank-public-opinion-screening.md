---
name: hangzhou-bank-public-opinion-screening
description: 杭州银行舆情风险排查，筛查已用信、未提款授信及表外业务客户并分析风险传导。
skill_type: orchestrator
workflow:
  version: 1
  initial: event_intake
  stages:
    event_intake:
      next: [scope_review]
      exit_requires:
        stage_output: true
    scope_review:
      next: [risk_analysis]
      exit_requires:
        tools: [screen_bank_credit_customers]
        human_interactions: [customer_relation_confirmation]
        stage_output: true
    risk_analysis:
      next: [report]
      exit_requires:
        tools: [screen_bank_credit_customers]
        stage_output: true
    report:
      terminal: true
---

# 杭州银行舆情风险排查

排查机构固定为杭州银行，银行编码 `HANGZHOU_BANK`。分析主体是舆情涉及的企业或集团，
不能把杭州银行替换成舆情主体。数据日期必须由任务明确提供；不得将当前日期冒充已有快照日期。
若日期、主体身份或编码映射不明确，先在人工审核中提出问题，不生成“无风险”结论。
本流程的数据权限由现有部署控制，银行编码是查询条件，不是权限凭证。

## 阶段一 event_intake：提取事件

使用 UpdateStage 进入阶段。提取舆情摘要、发生日期、信息来源、可信度、涉及实体及事件类型，
明确直接事件主体、排查机构和授信数据日期。不把媒体推测当作已经证实的事实。
调用 PublishStageResult 输出本阶段结果后进入阶段二。

## 阶段二 scope_review：扩图与我行范围筛选

1. 通过 `search_customers` / `search_business_entities` 解析企业编码，名称模糊或重名时人工核对。
2. 用 `get_related_companies`、`get_business_partners` 和按需的路径工具识别股权、控制、
   上下游及资金关系；保留非我行客户作为传导中间节点。仅行业同类不等于存在风险传导关系。
3. 收集舆情主体及传导路径上企业的精确编码，调用 `screen_bank_credit_customers`：
   `bank_code=HANGZHOU_BANK`，`customer_codes=候选编码列表`，`as_of_date=任务的授信数据日期`。
   必须包含舆情直接主体本身，即使没有其他关联企业；无需存在“银行到事件主体”的工商路径。
4. 只有 `credit_exposure_matched` 的企业进入我行授信风险重点名单，
   包括已用信、零用信但正敞口的授信及表外业务。记录来源、业务类型、币种、日期和模拟标记。
   `no_record_at_date` 是待核实身份/覆盖率的数据缺口；`no_positive_balance` 仅说明该快照余额为零。
   `records_available` 不保证数据源完整。模拟记录只能用于演示，不能当作真实我行客户依据。
5. 调用 RequestHumanInput 人工确认主体和关联图。`subject_candidates` 是事件主体；
   `related_companies` 保留包括传导节点的关系候选，不把它直接当作我行授信客户清单。
   在 prompt、questions 和 relation_paths.note 说明筛选结果与缺口，重点名单保存在阶段结果中。
   查询 `query_status=no_match` 放入 `data_gaps`，不要放入 `tool_errors` 或自行设置 stage_blocked。
   真正超时、连接异常等放入 tool_errors，保持阶段受阻并待修复。
6. 人工确认后发布本阶段结果：关联图、我行授信重点名单、非重点中间节点、未匹配名单、
   数据日期及覆盖限制；再进入阶段三。空名单也必须发布，不得伪造客户。

## 阶段三 risk_analysis：重筛与风险判断

人工可能更改候选，必须按同一机构、同一日期再次调用 `screen_bank_credit_customers`。
不能将 `confirmed_customers` 或人工新增企业直接视为我行客户；只有重新匹配的企业进入重点分析。

对每个匹配企业评估直接事件影响、间接传导链、关系方向、证据可信度、经营/偿债能力影响及
我行授信与表外敞口。逐笔保留币种与业务类型，不跨币种直接相加，不把授信总额、贷款余额、
保函票面金额重复累加成一个数。不以“存在关联”直接认定高风险。
没有路径时可标记“未证实间接传导”；这不影响对直接涉事我行客户的分析。
数据不完整时报告“待核实”，不能声称“我行无风险”。发布阶段结果后进入报告阶段。

## 阶段四 report：输出排查结论

报告列出舆情事件、排查机构和日期、我行匹配客户、逐客户风险与传导证据、授信及表外记录、
建议核查/监测措施和数据缺口。区分“未发现已证实风险”“未匹配到记录”和“无法完成判断”。

工具白名单至少需要 customer-relations、business-fund-relations 中实际使用的工具，
以及 risk-exposures 的 `screen_bank_credit_customers`。此文件是发布模板，不会自动修改已发布 SKILL。
