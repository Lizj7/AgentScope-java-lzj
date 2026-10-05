---
name: customer-entity-resolution
description: 使用客户关系 MCP 定位主体客户和关联企业，生成待人工确认的候选集合。
---

# 主体客户与关联企业定位

必须优先使用客户关系 MCP。候选结果应包含标准客户编码、名称、关系类型、方向、路径、
置信度和证据来源。区分纵向上下游、横向股权/控制、金融债权和同业关系。
模拟数据只能用于演示，必须明确标记。候选集合交给用户确认；确认结果仍须保留证据质量与模拟性质，不能由确认本身证明我行客户身份或业务关系。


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
