# 双关系 MCP 与内网数据模型设计

> 本文保留原迁移设计。2026-10-04 已完成新客户/授信接入及旧表清理，当前结构以 `docs/TIDB_SCHEMA.md` 和 `scripts/sql/tidb_schema.sql` 为准。

## 1. 结论

当前已经实现两个只读关系 MCP，并使用两张物理关系表：

1. `customer-relations`：横向工商与控制关系，读取 `bsg_corporate_relation`；
2. `business-fund-relations`：纵向交易、上下游和资金往来，读取
   `bsg_business_fund_relation`。

为兼容现有 Skill、Agent 绑定和历史 Session，第一个 MCP 保留原标识 `customer_relations` 和原有
三个工具名，但显示名称已调整为“工商关联关系 MCP”。新增 MCP 标识为
`business_fund_relations`。

现有 `risk_exposures` 不应被第二个 MCP 替代。它表达银行视角的授信、贷款、担保和逾期敞口，
与“尽调报告中识别出的企业间交易/资金关系”在数据来源、口径和权限上都不同。因此目标状态是
三个业务 MCP：两个关系 MCP 加一个风险敞口 MCP。

生产环境强烈建议再增加企业主表 `bsg_entity` 和证据表
`bsg_due_diligence_evidence`。两张关系表是最小可行设计，四张表更适合审计、实体消歧和同一证据
复用。

## 2. 当前实现与问题

当前 Java `customer-relations` MCP 的三个工具都读取 `bsg_customer_relation`：

- `search_customers`
- `get_related_companies`
- `get_relation_path`

该表同时保存：

- `CONTROLS`、`HISTORICAL_EQUITY` 等工商/控制关系；
- `SUPPLIER_TO`、`FINANCES`、`CREDITOR_OF` 等交易/资金关系。

这会带来以下问题：

- 横向工商关系通常按工商变更事件更新，纵向关系通常按尽调报告和报告期更新，时态口径不同；
- 股权比例和控制链字段不适合表达交易金额、次数、集中度、付款方向；
- 工商信息与尽调报告往往属于不同数据域、权限域和数据负责人；
- 同一个 `relation_type` 过滤器无法清晰表达“控制关系”和“资金链关系”；
- 通用最短路径会把股权、供应、资金和同行关系混在一条路径中，容易产生错误解释。

## 3. 推荐数据模型

### 3.1 企业/主体主表（推荐）

`bsg_entity` 统一两个 MCP 的实体编码。自然人实控人也作为主体保存，但由 `entity_type` 区分，
并通过权限规则限制敏感字段。

核心字段：

| 字段 | 含义 |
| --- | --- |
| `entity_code` | 内部稳定主体编码，两个 MCP 的连接键 |
| `entity_name`、`former_names_json` | 标准名称与曾用名 |
| `entity_type` | `company`、`person`、`organization` |
| `unified_social_credit_code` | 企业统一社会信用代码，可按权限脱敏 |
| `industry_code`、`industry_name` | 统一行业分类 |
| `region_code` | 注册地/经营地标准编码 |
| `status` | 在营、注销、未知等 |
| `source_system`、`updated_at` | 主数据来源和新鲜度 |

### 3.2 横向工商关系表

表名：`bsg_corporate_relation`。

建议字段：

| 字段 | 含义 |
| --- | --- |
| `id` | 关系记录 ID |
| `source_entity_code`、`target_entity_code` | 统一主体编码 |
| `relation_type` | `EQUITY_HOLDING`、`ACTUAL_CONTROLLER`、`LEGAL_REPRESENTATIVE`、`GROUP_AFFILIATE` 等 |
| `ownership_pct` | 持股比例，统一存 0～1 |
| `voting_rights_pct` | 表决权比例，统一存 0～1 |
| `control_method` | 股权、协议、一致行动、任职控制等 |
| `direct_or_indirect` | 直接或间接关系 |
| `valid_from`、`valid_to` | 工商关系有效期 |
| `source_system` | 工商数据源 |
| `evidence_ref` | 原始登记或数据批次引用 |
| `confidence` | 数据可信度 |
| `status`、`metadata_json` | 状态与扩展属性 |

方向约定必须固定：股东/控制人作为 `source`，被持股/被控制主体作为 `target`。反向遍历由 MCP
生成 `traversed_reverse`，不能通过复制反向边实现。

推荐唯一键：

```text
(source_entity_code, target_entity_code, relation_type, valid_from)
```

### 3.3 纵向业务与资金关系表

表名：`bsg_business_fund_relation`。

一行建议表示“某份尽调报告、某个报告期、同一币种和交易类型下的一条汇总关系”，不要把每笔
银行流水直接塞进关系图表。原始流水保留在来源系统或明细层。

建议字段：

| 字段 | 含义 |
| --- | --- |
| `id` | 关系记录 ID |
| `party_a_code`、`party_b_code` | 统一主体编码，不预先固化上下游视角 |
| `business_relation_type` | 采购、销售、物流服务、借款、还款、担保、应收、应付等 |
| `goods_service_direction` | 商品/服务从 A 到 B 或从 B 到 A |
| `fund_direction` | 资金从 A 到 B 或从 B 到 A |
| `amount`、`currency` | 报告期汇总金额和币种 |
| `transaction_count` | 报告期内交易笔数 |
| `period_start`、`period_end` | 统计期间 |
| `concentration_pct` | 对主体采购/销售/资金的集中度 |
| `related_party_flag` | 尽调是否认定为关联交易 |
| `report_id`、`evidence_id` | 尽调报告及证据引用 |
| `evidence_page`、`evidence_quote` | 页码及可审计摘录 |
| `as_of_date` | 报告口径日 |
| `confidence`、`extraction_method` | 人工/模型抽取及可信度 |
| `status`、`metadata_json` | 状态与扩展属性 |

“上游/下游”是相对于查询主体的角色，而不是一条边的永久属性。例如 A 向 B 提供物流服务，
从 B 的视角 A 是上游，从 A 的视角 B 是下游。表中应保存客观的商品/服务方向与资金方向，
由 MCP 根据查询主体动态派生 `upstream` 或 `downstream`。同时必须区分商品流和资金流，因为
二者通常方向相反。

推荐唯一键：

```text
(party_a_code, party_b_code, business_relation_type,
 period_start, period_end, currency, report_id)
```

### 3.4 尽调证据表（推荐）

`bsg_due_diligence_evidence` 保存 `report_id`、文件校验和、版本、页码、段落、抽取文本、密级、
访问范围和入库时间。关系表只保存 `evidence_id`，可以避免重复存储大段文本，并确保报告换版后
仍能追溯当时的证据。

## 4. MCP 边界与工具

### 4.1 `customer-relations`

只处理工商、股权、任职和实际控制，不读取尽调交易金额。

- `search_customers(keyword, limit)`：工商关系主体检索；
- `get_related_companies(customer, max_depth, relation_types)`：遍历工商、股权和控制关系；
- `get_relation_path(source_customer, target_customer, max_depth)`：只在横向关系图中寻路。

### 4.2 `business-fund-relations`

只处理尽调报告中的上下游、交易和资金往来。

- `search_business_entities(keyword, limit)`：尽调关系主体检索；
- `get_business_partners(customer, role, relation_types)`：按查询主体动态返回上游/下游；
- `get_fund_flows(customer, direction, relation_types)`：资金流入/流出；
- `get_business_relation_path(source_customer, target_customer, max_depth)`：只在纵向关系图中寻路。

两个 MCP 都输出统一的 `entity_code`、`source_type`、`as_of_date`、`confidence`、
`evidence_refs` 和 `is_simulated`/`data_classification`。工具名不要在两个 MCP 中重复，否则 Agent
日志和白名单难以区分来源。

### 4.3 `risk-exposures`

保留现有 MCP，只表达金融机构风险敞口。尽调报告中出现“某银行向企业付款/放款”可以构成一条
资金关系，但不应自动推断成准确授信余额、风险分类或逾期敞口。

## 5. 查询编排

典型编排顺序：

```text
实体识别
  ├─ corporate-relations：股东 / 实控人 / 集团成员
  ├─ business-fund-relations：上下游 / 交易 / 资金路径
  └─ risk-exposures：授信和风险敞口（有权限且确有需要时）
          ↓
按 entity_code 合并候选边
          ↓
保留来源域、口径日和证据，不把不同关系静默折叠
          ↓
人工确认
```

跨域路径应由编排层显式组合，并在每条边上保留 `relation_domain`。单个 MCP 不应跨表生成看似
同质的路径。

## 6. 权限与内网要求

- 两个 MCP 使用独立只读数据库账号和独立表授权；
- 尽调 MCP 按报告密级、机构和客户归属做行级过滤；
- 实控自然人、账户号、交易摘要等敏感字段应脱敏，MCP 默认不返回原始账号；
- 每次工具调用记录调用人、Agent、参数摘要、返回记录数和证据 ID；
- 模型抽取记录必须保留 `extraction_method`、模型/规则版本和人工复核状态；
- `confidence` 不能替代证据，低置信记录默认不进入自动关系路径；
- 所有金额必须同时返回币种、期间和口径，禁止跨币种直接求和。

## 7. 兼容迁移方案

1. 新建两张关系表和可选的主体/证据表，不修改旧表；
2. 按现有 `relation_type` 和 `metadata_json.relation_dimension` 回填：
   `horizontal` 进入工商表，`vertical` 进入业务资金表；
3. 将旧 `customer_relations` 切换到工商表，并上线新的 `business-fund-relations` MCP；
4. 在 `pmg_mcp_server` 新增两个注册记录，并为 Agent 分别配置工具白名单；
5. 新建 Session 验证，因为既有 Session 固定了 MCP 快照，不会自动获得新 MCP；
6. 更新人工确认契约，让每条关系保留 `relation_domain`、`as_of_date` 和证据；
7. 对比新旧查询结果后停止给新 Session 绑定旧 MCP；
8. 观察期结束后再停用旧注册。现有 `risk_exposures` 全程保留。

不要直接把旧 MCP 原地改名或换表：已有 Session 保存了 MCP 配置快照，原地替换会破坏历史任务
的可恢复性和结果可解释性。

## 8. 本次演示数据

`scripts/sql/seed_multisector_demo_relations.sql` 在旧表中增加 23 条可重复执行的模拟关系，覆盖：

- 金融业：金融控股、商业银行、融资租赁、商业保理；
- 房地产业：产业控股、地产集团、项目公司、物业、设计和材料供应商；
- 运输业：交通控股、智慧物流、冷链、港口、车辆维保和能源供应商；
- 跨行业：银行放款、融资租赁、保理、建筑材料采购和物流服务。

这些记录只是过渡期演示数据，使用 `metadata_json.relation_dimension` 标记横向/纵向。生产内网
数据应写入拆分后的新表。
