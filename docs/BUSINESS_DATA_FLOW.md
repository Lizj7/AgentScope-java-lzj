# 后端业务流转、数据库事务与 ER 图

本文面向第一次接触项目的读者，依据当前工作区的代码、Mapper XML 和 `scripts/sql/tidb_schema.sql` 整理。
这里的“交易”按用户操作形成的业务流转与数据库事务理解。项目主要执行聊天和风险分析，不执行贷款放款、支付或资金清算。
本文未连接实际 TiDB；25 张表及约束是当前代码声明的结构，目标环境是否已升级仍需单独核验。

## 1. 先理解整个系统

平台把用户的一段话变成普通回答，或交给指定智能体完成多阶段分析。智能体可查询企业关系和银行授信数据，
暂停等待人工确认，再继续生成报告。

```mermaid
flowchart TD
    U[用户发送消息] --> C[聊天入口]
    C --> Q{本轮是否显式选择智能体}
    Q -->|否| L[普通模型读取聊天历史并回答]
    Q -->|是| T[创建智能体任务并固定配置]
    P[pmg 配置表：智能体、SKILL、MCP] --> T
    T --> W[执行总控 SKILL 声明的 workflow]
    W --> M[MCP 查询业务数据]
    B[bsg 业务表：关系、敞口、授信] --> M
    M --> W
    W --> H{是否需要人工确认}
    H -->|需要| R[保存检查点与人工交互]
    R --> A[人工提交响应，新增 Run 续跑]
    A --> W
    H -->|可结束| O[保存阶段产物与最终输出]
    O --> F[聊天详情读取时回填任务报告]
    L --> J[jng 聊天消息]
    F --> J
```

三组表分别回答三个问题：

| 分组 | 回答的问题 | 数量 | 日常例子 |
| --- | --- | --- | --- |
| `pmg_` 配置 | 谁来做、遵循什么流程、能调用什么工具？ | 8 | 给舆情分析智能体绑定主控 SKILL 和风险敞口 MCP |
| `jng_` 流水 | 哪个用户操作正在执行、到了哪一步、结果与检查点是什么？ | 11 | 聊天消息、任务、人审表单、阶段报告 |
| `bsg_` 业务 | 被分析的企业有哪些关系、在指定银行有什么授信？ | 6 | 股权关系、供应商往来、合同余额 |

配置由管理员维护；运行时读取配置并生成流水；业务工具读取业务数据，将证据及分析结果保存到流水表。
当前三个业务 MCP 均只读，不会因用户审核了一条关系就自动改写关系表，也不会因生成报告而修改授信余额。

## 2. 七个容易混淆的对象

| 对象 | 对应表 | 含义与区别 |
| --- | --- | --- |
| Agent | `pmg_agent` | 可重复使用的智能体配置，包含提示词及模型参数 |
| SKILL | `pmg_skill`、`pmg_skill_version` | 技能身份与版本正文；总控版本定义流程，能力版本提供方法 |
| MCP | `pmg_mcp_server` | 外部工具服务的连接配置；SKILL 依赖工具不等于获得权限 |
| Conversation | `jng_chat_conversation` | 用户长期聊天容器，一段对话可有多轮普通问答和多个分析任务 |
| Session | `jng_agent_session` | 一项分析任务，包含配置快照、进度和可恢复状态 |
| Run | `jng_agent_run` | 任务的一次执行尝试；首次、人工续跑、失败重试分别记录 |
| Interaction | `jng_human_interaction` | 某次执行产生的人审请求、响应和处理状态 |

例如一次任务在关联企业确认处暂停：创建 `Session S1` 和首次 `Run R1`；
`R1` 暂停后生成 `Interaction H1`；人工提交后新建 `R2`，仍属于 `S1`。
若之后失败并重试，再创建 `R3`。历史 Run 会保留，Session 表示整项任务的最新状态。

`jng_agent_run.session_id` 可空：调试执行可以只有 Run，不属于工作流任务。
普通聊天的消息和历史摘要不能作为 AgentScope 的 SDK 恢复检查点。

## 3. 全部 25 张表的职责

### 3.1 配置表：8 张

| 表 | 一行代表什么 | 与其他表怎么协作 |
| --- | --- | --- |
| `pmg_agent` | 一个智能体配置 | 通过两张绑定表选择技能版本和工具服务 |
| `pmg_skill` | 一个技能身份 | 保存名称、类型和最新已发布版本指针 |
| `pmg_skill_version` | 一个技能的某个版本 | 保存正文、版本号和校验值；Agent 固定绑定版本 UUID |
| `pmg_skill_asset` | 某版本的一项附件 | 按版本保存资源路径、校验值、正文或对象存储引用 |
| `pmg_mcp_server` | 一个 MCP 注册配置 | 保存 transport、连接地址、服务级工具白名单和变量名引用 |
| `pmg_agent_skill_binding` | 一个 Agent 对一个 SKILL 的版本绑定 | 记录版本 UUID 和 `orchestrator/capability` 角色 |
| `pmg_agent_mcp_binding` | 一个 Agent 对一个 MCP 的授权绑定 | 保存启用状态和智能体级工具白名单 |
| `pmg_skill_mcp_requirement` | 一个 SKILL 对一个 MCP 的依赖声明 | 保存必需工具；依赖当前挂在技能身份上，不是版本上 |

一个 Agent 必须有一个总控 SKILL，可有零个或多个能力 SKILL；这是应用校验规则，
并非数据库中一条约束就能保证。绑定表的唯一键限制同一 Agent 只能绑定同一 SKILL 的一个版本。
版本属于指定 SKILL、类型与绑定角色一致、MCP 依赖被满足等条件也由服务层校验。

### 3.2 流水表：11 张

| 表 | 一行代表什么 | 与其他表怎么协作 |
| --- | --- | --- |
| `jng_chat_conversation` | 一段聊天 | 保存模型选择、历史摘要、当前生成请求占用 |
| `jng_chat_message` | 一条用户或助手消息 | 属于聊天；可通过 `task_session_id` 关联分析任务 |
| `jng_agent_session` | 一项分析任务 | 保存 Agent 引用、配置快照、workflow 定义与推进状态、SDK 检查点 |
| `jng_agent_message` | 一条任务消息 | 保存任务初始输入、人工响应和执行输出等消息 |
| `jng_agent_run` | 一次执行尝试 | 属于 Agent；工作流 Run 还属于 Session |
| `jng_agent_run_event` | 一条执行事件 | 按 Run 排序，记录模型、工具及运行事件 |
| `jng_agent_stage_result` | 一次阶段产物发布 | 同时关联 Session 和产生它的 Run，保存报告正文与结构化证据 |
| `jng_human_interaction` | 一次人工交互 | 同时关联 Session 和发起请求的 Run；保存请求及响应 |
| `jng_skill_builder_session` | 一个技能构建草稿 | 保存建议名称、正文、就绪程度和发布结果 |
| `jng_skill_builder_message` | 一条构建器对话 | 属于 Builder Session，用于补充和生成草稿 |
| `jng_skill_builder_asset` | 一项构建器草稿附件 | 属于 Builder Session，发布时复制到版本附件表 |

阶段报告使用通用 `jng_agent_stage_result`，阶段含义由 SKILL 声明决定。
表名以流水为前缀，但其中也保存最终报告；目前没有独立的“银行风险报告主表”。

### 3.3 业务表：6 张

| 表 | 一行代表什么 | 用来回答什么问题 |
| --- | --- | --- |
| `bsg_corporate_relation` | 一条企业工商、股权或控制关系 | 企业之间是否存在持股、控制或其他工商关联？ |
| `bsg_business_fund_relation` | 一条带来源证据的业务或资金关系 | 谁向谁供货、服务或付款？金额和证据是什么？ |
| `bsg_customer_exposure` | 一条通用敞口记录 | 某持有人对某交易对手的敞口、已用、逾期等是多少？ |
| `bsg_bank_customer` | 某银行客户身份的一个历史版本 | 企业在指定日期是否为该银行客户，对应什么内部客户号？ |
| `bsg_bank_credit_snapshot_batch` | 某银行某业务日期的同步批次 | 数据是否同步完成，客户及授信覆盖是否完整？ |
| `bsg_bank_credit_facility_snapshot` | 某批次的一笔授信合同或业务快照 | 已用信、未提款和表外金额分别是多少？ |

企业图谱编码、银行内部客户号、客户身份版本 UUID 是三种不同标识。
`entity_code` 用于图谱匹配，`bank_customer_id` 是银行客户号，授信表的 `customer_id` 引用身份版本 UUID。

## 4. 按用户操作梳理业务流转

### 4.1 发布技能并配置智能体

1. 创建 SKILL：写入 `pmg_skill` 和首个 `pmg_skill_version`，有附件则写 `pmg_skill_asset`，有依赖则写 `pmg_skill_mcp_requirement`。
2. 发布新版本：锁定 SKILL，分配新的 `version_no`，新增版本与资源；发布时更新 `latest_version_id`，保留旧版本。
3. 创建或更新 Agent：校验主控、能力、版本、MCP 状态和必需工具；写 `pmg_agent`，替换该 Agent 的两组绑定。
4. 新任务使用当时有效绑定；已有任务继续使用自己的快照，不随最新版本指针自动升级。

`pmg_skill.latest_version_id` 是应用维护的逻辑指针，当前 DDL 没有对应外键。
MCP 密钥通过环境变量注入，数据库保存变量名引用，不保存明文密钥。

### 4.2 普通多轮聊天

1. 创建聊天：新增 `jng_chat_conversation`。
2. 发送消息：短事务锁定对话，校验幂等请求，保存 `pending` 用户消息，设置 `active_request_id/active_since`。
3. 调用普通模型：读取成功历史和摘要，必要时压缩历史；这一段在数据库事务外执行。
4. 流式输出：首段及后续部分正文通过短事务保存为助手消息。
5. 收尾：更新消息状态、最终正文和摘要，释放当前生成占用。失败保留已收到正文并标记失败。

唯一键 `(conversation_id, request_id, role)` 使同一请求最多各有一条 user/assistant 消息。
相同请求 ID 及内容重复提交可返回已保存结果；改变内容、智能体或实际模型会冲突。
同一对话的普通生成通过行锁串行化；不同对话独立。
普通聊天不读取技能或挂载业务 MCP，也不生成工作流 Session/Run。

### 4.3 聊天中显式选择智能体

1. 前端选择智能体并提交 `agent_id`；后端不会仅凭正文出现 `@` 字符启动任务。
2. 在聊天预占事务中调用任务创建服务：新增 Session、首个 queued Run 和任务用户消息，固定配置及工作流。
3. 保存聊天助手占位消息及 `task_session_id`，释放聊天生成占用。
4. 事务提交后调度 Agent 执行。聊天消息发送成功时，分析任务可能仍在运行或等待人审。
5. 聊天详情读取时查询关联任务并回填占位说明或最终报告。当前成功报告优先取最后一个非空 `report_generation` 阶段正文，再回退到 `output_text`。
6. 下一轮默认普通聊天；只有再次提交非空 `agent_id` 才发起新的分析任务。

直接通过任务 API 创建 Session 也走相同执行链，但不必存在聊天消息。
聊天详情 GET 会锁行、处理过期生成占用和回填任务报告，具有写入副作用。

### 4.4 智能体任务、人工审核与重试

```mermaid
sequenceDiagram
    participant U as 用户
    participant S as 任务服务
    participant D as TiDB
    participant R as Agent运行器
    participant M as 模型与MCP
    U->>S: 创建任务
    S->>D: T1：Session + queued Run R1 + 输入消息 + 快照
    Note over S,D: 提交后调度执行
    R->>D: 认领 R1，更新为 running
    R->>M: 根据固定主控执行阶段和工具查询
    R->>D: 多个短事务：事件、阶段产物、状态
    R->>D: T2：保存检查点、人审请求；Session/R1 waiting_human
    U->>S: 提交人工响应
    S->>D: T3：锁 Session/Interaction；保存响应、消息和新 Run R2
    Note over S,D: 提交后用原 SDK 检查点续跑
    R->>M: 使用原工具调用 ID 提交外部结果
    R->>D: 多个短事务：后续阶段产物与事件
    R->>D: T4：Session/R2 成功、最终输出及消息
```

人审前把检查点、Session/Run 状态、最终批次事件、待处理交互及存在的输出消息一起提交。
审核响应事务锁定 Session 与 Interaction，检查所属关系、状态和响应契约；
有效响应把交互从 `pending` 改为 `completed`，保存人工消息并新建续跑 Run。
无效响应不会消费交互；重复处理会冲突。

续跑失败时，新 Run 保留失败记录，Session 恢复到原人工检查点，原交互重新开放为 `pending`。
普通任务失败重试只接受 `failed` 且具备有效 Java 检查点的任务，创建新的 recovery Run，沿用固定配置。
重试不保证外部操作恰好执行一次；事件和阶段产物可能已有记录，不能把后续失败理解为整条任务已回滚。

### 4.5 以银行舆情风险排查为例

以下流程来自仓库中的主控示例 `docs/skills/opinion-risk-investigation-v6.md`。
它说明当前业务设计，不代表目标数据库已发布或绑定该版本；平台实际执行的是任务固定的主控版本。

| 阶段 | 做什么 | 主要读表 | 主要落库 |
| --- | --- | --- | --- |
| 事件理解 | 提取事实、主体、来源、排查银行和授信日期 | 任务输入与固定 SKILL | 第一阶段结果、事件、工作流状态 |
| 主体与关联企业 | 解析企业编码，扩展关系，筛选我行客户，等待人工确认 | 工商关系、业务资金关系、银行客户、批次、授信快照 | 查询事件、人审请求与检查点；确认后发布阶段结果 |
| 风险传导 | 按人工调整后的候选重新筛选，分析路径及逐笔授信 | 同上，必须再次调用银行授信筛选 | 传导阶段结果、证据及工作流状态 |
| 风险定级 | 结合证据和敞口给出逐客户等级、理由及核查建议 | 已有阶段证据，按需查询 | 定级阶段结果 |
| 报告生成 | 汇总结果与缺口，进入终态 | 各阶段结果 | 最终阶段报告、Session/Run 输出；聊天读取时回填 |

“查询关系”与“筛选我行授信客户”是两件事：A → B → C 是传导路径，
即便 B 不是我行客户，也应保留为中间节点；再对候选企业精确编码筛选我行客户及合同金额。

银行查询同时约束 `bank_code`、`as_of_date`、身份有效期与已完成批次：

1. 在 `bsg_bank_customer` 中找日期有效的客户身份：`valid_from <= 日期 < valid_to`，无截止则持续有效。
2. 找 `bsg_bank_credit_snapshot_batch` 中同银行同日期的批次，检查状态和两项覆盖完整性。
3. 授信快照通过 `customer_id` 关联身份版本、通过 `batch_id` 关联该批次，核对机构一致性与金额有效性。
4. 分币种返回已用信 `drawn_balance`、未提款 `undrawn_amount`、表外 `off_balance_amount`，保留来源和模拟标记。

`bsg_customer_exposure` 供通用敞口工具使用，不作为我行客户身份证明，也不能拿其金额替代银行逐笔授信。
批准额度 `granted_limit` 单独展示，不与余额重复相加；未提款由源系统提供，不以批准额度减余额推算。
跨日期存量和不同币种不能直接相加；空金额为未知，不当作零。
缺记录且覆盖不完整时，结论是未知，而不是非客户或无风险；模拟证据始终保留模拟提示。

### 4.6 SKILL 构建器

Builder 的草稿对话、资源和状态先保存在三张 `jng_skill_builder_*` 表。
生成器直接调用模型产生草稿，不使用业务 Agent 工作流或 MCP。
发布时校验主控声明、MCP 依赖及资源，再新增正式 SKILL 或新版本，复制资源引用，
更新 Builder 的发布状态与 `published_skill_id`。发布不自动为 Agent 改绑。
当前 Builder 创建及对话生成在服务事务内调用模型，属于与普通聊天不同的长事务边界。

## 5. 数据库事务如何保证协作

事务表示一组数据库修改一起成功或一起回滚。多阶段任务由多个事务组成，
不是把模型执行、MCP 网络请求和几分钟的人工等待包进一个大事务。

| 操作 | 同一事务的主要修改 | 锁与边界 |
| --- | --- | --- |
| 创建 SKILL | 技能、首版、附件、依赖 | `PlatformCommandService` 类级 Spring 事务 |
| 新建版本 | 新版本、附件、可选依赖变更、最新发布指针 | 锁技能行，串行分配版本号 |
| 创建/修改 Agent | 配置与两组绑定 | 更新时锁 Agent；先校验再替换绑定 |
| Builder 发布 | 新技能或版本、附件、依赖、草稿发布状态 | 锁 Builder；追加版本时还锁 SKILL |
| 普通聊天预占 | 用户消息、当前请求占用、模型选择 | `TransactionTemplate` 短事务，锁 Conversation |
| 聊天保存/收尾 | 部分正文或最终消息状态、摘要、释放占用 | 每次短事务；校验请求 ID 和开始时间，拒绝旧生成覆盖 |
| 聊天 @ 创建任务 | 聊天预占、Session、Run、任务消息、聊天任务关联 | 任务创建加入聊天事务；失败回滚，提交后调度 |
| 创建独立任务 | Session、queued Run、用户消息、配置与工作流快照 | `RuntimeCommandService.createSession`；提交后调度 |
| 发布阶段结果 | 新增阶段产物、更新 SDK/工作流状态 | `REQUIRES_NEW` 独立事务；锁 Session，校验当前 Run |
| 事件/阶段切换/心跳 | 一批事件，或状态更新，或 Run/Session 续租 | 各自 `REQUIRES_NEW`，不会随后续任务失败整体撤销 |
| 完成或人工暂停 | Run 状态、Session 输出/检查点、最后事件、可选输出消息及人审请求 | 锁 Session，拒绝过期执行覆盖 |
| 提交人审 | 交互响应、工作流状态、人工消息、新 queued Run | 同时锁 Session 和 Interaction；提交后续跑 |
| 失败重试 | Session 重新运行、新 queued Run | 锁 Session，检查失败状态及 Java 检查点 |

数据库行锁和当前执行校验负责跨线程/进程一致性；运行协调器还提供本机防重入、认领和心跳。
提交后的调度与 TiDB 事务不是一个原子操作：队列拒绝时，任务记录可能已创建并落失败。
HTTP 创建成功也只表示已创建，最终分析成功以 Session 状态及交付正文为准。

业务快照导入是另一条数据准备链：建立 `loading` 批次 → 导入身份及逐合同快照 →
核对来源、机构、身份有效期、金额、重复合同与覆盖 → 最后发布 `completed`。
这是当前导入约定，不是平台已实现自动 ETL 的声明；MCP 查询不负责导入。
TiDB DDL 不属于上述业务事务，应用启动也不自动建表或迁移。

## 6. ER 图

为保持可读性，拆成四组。下面 ER 图的连线均对应当前 DDL 的真实外键；
`||` 表示一个，`o|` 表示零或一个，`o{` 表示零或多个。字段仅选取关键项，不是完整数据字典。
ER 连线用于表示父子及可选关系，不表示执行顺序。

### 6.1 智能体、技能版本与工具配置

```mermaid
erDiagram
    pmg_agent ||--o{ pmg_agent_skill_binding : agent_id
    pmg_skill ||--o{ pmg_agent_skill_binding : skill_id
    pmg_skill_version ||--o{ pmg_agent_skill_binding : skill_version_id
    pmg_skill ||--o{ pmg_skill_version : skill_id
    pmg_skill_version ||--o{ pmg_skill_asset : skill_version_id
    pmg_agent ||--o{ pmg_agent_mcp_binding : agent_id
    pmg_mcp_server ||--o{ pmg_agent_mcp_binding : mcp_server_id
    pmg_skill ||--o{ pmg_skill_mcp_requirement : skill_id
    pmg_mcp_server ||--o{ pmg_skill_mcp_requirement : mcp_server_id

    pmg_agent {
        varchar id PK
        varchar name UK
        text system_prompt
        varchar model_name
    }
    pmg_skill {
        varchar id PK
        varchar name UK
        varchar skill_type
        varchar latest_version_id "逻辑指针，无外键"
    }
    pmg_skill_version {
        varchar id PK
        varchar skill_id FK
        int version_no "技能内版本号"
        text markdown
    }
    pmg_skill_asset {
        varchar id PK
        varchar skill_version_id FK
        varchar relative_path
        varchar object_key
    }
    pmg_agent_skill_binding {
        varchar id PK
        varchar agent_id FK
        varchar skill_id FK
        varchar skill_version_id FK
        varchar binding_role
    }
    pmg_mcp_server {
        varchar id PK
        varchar name UK
        varchar transport
        json tool_allowlist_json
    }
    pmg_agent_mcp_binding {
        varchar id PK
        varchar agent_id FK
        varchar mcp_server_id FK
        json tool_allowlist_json
    }
    pmg_skill_mcp_requirement {
        varchar id PK
        varchar skill_id FK
        varchar mcp_server_id FK
        json required_tools_json
    }
```

读法：Agent 和 SKILL/MCP 通过中间表形成多对多关系；技能有多个版本，版本有多项资源。
当前实际可调用工具由绑定、服务白名单及服务发现共同限制，SKILL 的依赖声明不授予权限。

### 6.2 聊天、分析任务与人工交互

```mermaid
erDiagram
    pmg_agent ||--o{ jng_agent_session : agent_id
    pmg_agent ||--o{ jng_agent_run : agent_id
    jng_agent_session o|--o{ jng_agent_run : session_id
    jng_agent_session ||--o{ jng_agent_message : session_id
    jng_agent_run ||--o{ jng_agent_run_event : run_id
    jng_agent_session ||--o{ jng_agent_stage_result : session_id
    jng_agent_run ||--o{ jng_agent_stage_result : run_id
    jng_agent_session ||--o{ jng_human_interaction : session_id
    jng_agent_run ||--o{ jng_human_interaction : run_id
    jng_chat_conversation ||--o{ jng_chat_message : conversation_id
    jng_agent_session o|--o{ jng_chat_message : task_session_id

    jng_chat_conversation {
        varchar id PK
        text summary_text
        int summary_through
        varchar active_request_id
        datetime active_since
    }
    jng_chat_message {
        varchar id PK
        varchar conversation_id FK
        varchar task_session_id FK "普通聊天为空"
        varchar agent_id "逻辑引用，无外键"
        varchar request_id
        int sequence_no
        varchar status
    }
    jng_agent_session {
        varchar id PK
        varchar agent_id FK
        varchar status
        varchar current_stage
        json binding_snapshot_json
        json workflow_spec_json
        json workflow_state_json
        json state_json
    }
    jng_agent_run {
        varchar id PK
        varchar agent_id FK
        varchar session_id FK "调试执行可空"
        varchar run_type
        varchar status
    }
    jng_agent_message {
        varchar id PK
        varchar session_id FK
        int sequence_no
        varchar role
        text content
    }
    jng_agent_run_event {
        varchar id PK
        varchar run_id FK
        int sequence_no
        varchar event_type
        json payload_json
    }
    jng_agent_stage_result {
        varchar id PK
        varchar session_id FK
        varchar run_id FK
        varchar stage_code
        text content_markdown
        json data_json
    }
    jng_human_interaction {
        varchar id PK
        varchar session_id FK
        varchar run_id FK
        varchar tool_call_id UK
        varchar status
        json request_json
        json response_json
    }
```

阶段产物和人工交互同时关联 Session 与 Run：前者用于整项任务查询，后者用于追溯是哪次执行产生。
两条独立外键本身不保证所选 Run 属于所选 Session，执行上下文及服务层也要保证一致性。
交互的 `run_id` 指向发起请求的 Run，人工响应后新增 Run，不把原请求改挂到新 Run。

Session 的四类 JSON 作用不同：

| 字段 | 作用 |
| --- | --- |
| `binding_snapshot_json` | 固定 Agent 参数、SKILL 版本 UUID/角色、MCP 连接、有效工具及环境变量引用 |
| `workflow_spec_json` | 固定解析后的阶段定义、允许跳转及退出条件 |
| `workflow_state_json` | 保存当前推进状态，如阶段和已满足门禁 |
| `state_json` | 保存 Java runtime envelope 与 SDK 可恢复状态 |

SKILL 正文与附件仍按固定版本从版本/资源表及对象存储加载，并非所有正文都复制到 JSON。
外部业务数据、环境变量实际值、模型网关与对象存储可用性也没有被任务完全冻结。
较旧且字段不完整的快照存在回退到当前配置的兼容路径，不能假定全部历史记录具有相同快照强度。

### 6.3 技能构建草稿到正式技能

```mermaid
erDiagram
    jng_skill_builder_session ||--o{ jng_skill_builder_message : session_id
    jng_skill_builder_session ||--o{ jng_skill_builder_asset : session_id
    pmg_skill o|--o{ jng_skill_builder_session : published_skill_id

    jng_skill_builder_session {
        varchar id PK
        varchar status
        text draft_markdown
        int readiness
        varchar published_skill_id FK "草稿期为空"
    }
    jng_skill_builder_message {
        varchar id PK
        varchar session_id FK
        int sequence_no
        varchar role
        text content
    }
    jng_skill_builder_asset {
        varchar id PK
        varchar session_id FK
        varchar relative_path
        varchar object_key
    }
```

`published_skill_id` 关联技能身份，不是某个版本 UUID；正式版本及资源的关系见第一张 ER 图。
草稿附件到正式附件是发布时的复制关系，没有两张附件表之间的外键。

### 6.4 银行授信事实与独立关系台账

```mermaid
erDiagram
    bsg_bank_customer ||--o{ bsg_bank_credit_facility_snapshot : customer_id
    bsg_bank_credit_snapshot_batch ||--o{ bsg_bank_credit_facility_snapshot : batch_id

    bsg_bank_customer {
        varchar id PK "身份版本UUID"
        varchar bank_code
        varchar bank_customer_id
        varchar entity_code
        date valid_from
        date valid_to
    }
    bsg_bank_credit_snapshot_batch {
        varchar id PK
        varchar bank_code
        date as_of_date
        varchar batch_status
        boolean customer_data_complete
        boolean credit_data_complete
    }
    bsg_bank_credit_facility_snapshot {
        varchar id PK
        varchar customer_id FK
        varchar batch_id FK
        varchar facility_id
        varchar currency
        decimal granted_limit
        decimal drawn_balance
        decimal undrawn_amount
        decimal off_balance_amount
    }
    bsg_corporate_relation {
        varchar id PK
        varchar source_entity_code
        varchar target_entity_code
        varchar relation_type
    }
    bsg_business_fund_relation {
        varchar id PK
        varchar party_a_code
        varchar party_b_code
        varchar business_relation_type
        varchar goods_service_direction
        varchar fund_direction
        varchar report_id
    }
    bsg_customer_exposure {
        varchar id PK
        varchar owner_customer_code
        varchar counterparty_customer_code
        date as_of_date
        varchar currency
        decimal exposure_amount
    }
```

业务关系如何串起来需要另看下面的逻辑图。虚线表示企业编码匹配或分析过程关联，均不是数据库外键；
“企业编码”节点是匹配概念，不是一张当前存在的企业主表。

```mermaid
flowchart TD
    CR[bsg_corporate_relation<br/>source / target entity_code] -.编码匹配.-> E[候选企业精确编码]
    BF[bsg_business_fund_relation<br/>party_a / party_b code] -.编码匹配.-> E
    E -.按银行与日期匹配 entity_code.-> BC[bsg_bank_customer]
    BC -->|customer_id 外键| CF[bsg_bank_credit_facility_snapshot]
    BB[bsg_bank_credit_snapshot_batch] -->|batch_id 外键| CF
    E -.通用工具按 owner / counterparty 匹配.-> EX[bsg_customer_exposure]
    CF -.工具输出作为证据.-> SR[jng_agent_stage_result.data_json]
    EX -.工具输出作为证据.-> SR
```

工商关系、业务资金关系、通用敞口表没有指向银行客户表的外键。
银行客户也没有直接指向批次的外键，二者通过授信快照连接，同时由代码校验机构、日期和有效期。
业务结果进入阶段 `data_json` 或执行事件时，没有新增指向原业务记录的关系型外键。
`bsg_business_fund_relation.report_id` 是尽调证据报告编号，不是 Agent 阶段结果 UUID。

## 7. 关键唯一键、删除规则与排查入口

| 约束 | 防止什么问题 |
| --- | --- |
| 版本 `(skill_id, version_no)` 唯一 | 同一技能出现重复版本号 |
| 版本资源 `(skill_version_id, relative_path)` 唯一 | 同版本存在重复资源路径 |
| Agent 技能 `(agent_id, skill_id)` 唯一 | 同一技能在同一 Agent 上同时绑定多个版本 |
| Agent MCP `(agent_id, mcp_server_id)` 唯一 | 同一 MCP 被同一 Agent 重复绑定 |
| 聊天 `(conversation_id, sequence_no)` 与 `(conversation_id, request_id, role)` 唯一 | 消息乱序冲突及同请求同角色重复写入 |
| 人审 `tool_call_id` 唯一 | 同一次 SDK 工具调用重复创建交互 |
| 客户 `(bank_code, bank_customer_id, valid_from)` 唯一 | 同一客户同生效日出现重复身份版本；不保证有效期不重叠 |
| 批次 `(bank_code, as_of_date)` 唯一 | 同银行同日期出现多个快照批次 |
| 授信 `(batch_id, facility_id)` 唯一 | 同批次合同重复；不同日期可分别保存同合同 |

按 Session/Run/Conversation 的子消息和事件，大多配置了级联删除。
有任务引用时删除 Agent 受限；聊天消息关联的任务删除受限；Agent 绑定的技能版本及被绑定/依赖的 MCP 删除受限。
授信快照的两个外键没有指定 `ON DELETE`，不能据此假定删除父记录会级联删除授信。
Builder 发布关联的 SKILL 若物理删除，`published_skill_id` 会置空。
这些是 DDL 的删除规则，日常维护仍应保留历史；SKILL 删除实现采用软删除，保留不可变内容和附件。

遇到问题，先拿到用户操作对应的 ID：

1. 聊天异常：`conversation_id` → 两张聊天表 → `request_id/status/active_request_id`。
2. 分析异常：`task_session_id` 或 Session ID → Session 状态和快照 → 最近 Run → Run 事件。
3. 等待审核：Session → `jng_human_interaction` 的 `pending` 请求；检查请求正文及响应契约。
4. 报告错误：Session → 阶段结果及其 Run → 原查询证据、业务日期、币种和模拟标记。
5. 授信范围不符：银行/日期 → 批次完整性 → 客户有效身份 → 逐合同快照；不先从通用敞口猜客户身份。

## 8. 代码与结构依据

- 全量字段及外键：[tidb_schema.sql](../scripts/sql/tidb_schema.sql)
- 现用表概览：[TIDB_SCHEMA.md](TIDB_SCHEMA.md)
- 执行、聊天、人审及快照：[PROJECT_HANDOVER.md](PROJECT_HANDOVER.md)
- 后端依赖方向：[BACKEND_ARCHITECTURE.md](BACKEND_ARCHITECTURE.md)
- 银行业务口径：[BANK_PUBLIC_OPINION_SCREENING.md](BANK_PUBLIC_OPINION_SCREENING.md)
- 示例总控：[opinion-risk-investigation-v6.md](skills/opinion-risk-investigation-v6.md)
- 聊天编排：`src/main/java/com/agentscope/platform/service/ChatService.java`
- 配置事务：`src/main/java/com/agentscope/platform/service/PlatformCommandService.java`
- 任务创建与响应：`src/main/java/com/agentscope/platform/service/RuntimeCommandService.java`
- 运行状态与短事务：`src/main/java/com/agentscope/platform/service/RuntimeJournalService.java`
- 固定配置读取：`src/main/java/com/agentscope/platform/persistence/repository/RuntimeConfigurationRepository.java`
- 银行筛选：`src/main/java/com/agentscope/platform/mcp/exposure/BankCreditScreeningService.java`
- 实际查询、锁及更新：`src/main/resources/mapper/`
