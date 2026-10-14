# 已完成报告的智能体追问改造方案

日期：2026-10-12  
状态：待实施设计；本文未表示代码、数据库或内网环境已经完成改造。  
适用基线：当前 AgentScope Java 2.0.3、Spring Boot 3.5.6、Java 17 项目。内网实施前应与实际代码和 TiDB 结构核对。

## 1. 目标与范围

用户显式选择“舆情分析智能体”发起分析，主控 SKILL 按完整 workflow 生成报告并完成任务后，同一聊天中的后续消息仍可由该智能体进行分析，并按需调用其已授权的 MCP 工具。

用户无需每轮重新选择智能体；界面明确显示正在追问的智能体和报告。用户可以切回普通聊天、选择另一份报告，或显式发起新的完整分析任务。

本次改造涉及聊天路由、运行时、持久化、前端和验证。NAS、OpenSandbox、资源存储替换不是本功能的前置条件，也不纳入本次实施范围。未来平台沙箱工具可以接入同一个追问 Toolkit，但必须单独完成授权和生命周期管理。

### 1.1 必须保持的约束

- 原分析任务的 `succeeded` 状态、终态、最终报告、阶段产物和 SDK 检查点保持原样。
- 首次分析和显式“新分析任务”继续使用主控 SKILL 的 workflow 门禁。
- 追问只使用原任务固定的智能体配置、SKILL 版本和 MCP 权限上限，不自动换成最新绑定。
- 当前停用、撤权和服务级工具白名单继续生效；历史快照不能绕过撤权。
- 普通聊天不加载 SKILL/MCP。只有显式发起的任务及其可见追问模式使用智能体能力。
- 每轮追问独立记录运行、消息、工具事件和失败状态，不覆盖原报告。
- 工具返回的数据、原报告结论和本轮新增分析应能区分。保留模拟来源及用户可见提示。
- 不将密钥写入提示词、任务快照或日志；连接仍通过环境变量引用解析凭据。

## 2. 当前行为与需要改变的边界

| 当前入口或组件 | 当前行为 | 本次调整 |
| --- | --- | --- |
| `ChatService.reserve()` | 有 `agent_id` 时调用 `createSession()` 创建完整 workflow；否则普通聊天 | 增加明确的追问路由，兼容旧请求 |
| `ChatView.vue` | 发送后清空 `selectedAgent` | 保留“新任务智能体选择”，另设持久化的报告追问来源 |
| `AgentScopeRuntime.execute()` | 构造 workflow guard，未进入终态不交付成功结果 | 保持原行为，新增独立追问执行入口 |
| `RuntimeCommandService.retrySession()` | 只允许失败且未处于终态的任务恢复 | 按执行模式分派；不放开已完成原任务 |
| `SessionExecutionCoordinator` | 调用普通 workflow runtime，执行认领、心跳和收尾 | 保留通用执行机制，按可信任务模式分派 runtime |
| `ChatService.get()/taskResult()` | 回填关联任务的报告和状态说明 | 区分原分析报告与追问回复，避免互相回填覆盖 |
| `SessionPinnedSkillRepository` | 根据 RuntimeContext 的 Session 查询固定配置 | 追问子任务保存原绑定快照，使用自己的 Session 加载同一版本 |
| `RuntimeStateCodec` | 校验 Java runtime 标记、状态版本及 Session/user 身份 | 追问使用独立身份和状态，不直接套用原终态状态 |

仅删除 `selectedAgent.value = null` 不会满足目标：后端仍会把带 `agent_id` 的每一轮当作新 workflow。仅放宽 `WorkflowGuard.canFinish()` 或允许终态恢复也不会形成完整的追问功能。

## 3. 总体设计

采用“原报告任务 + 独立追问子任务”。每一轮追问生成新的 Session/Run，关联同一个原报告任务。多轮上下文通过原报告和同一追问来源的已完成消息组装。

```mermaid
flowchart TD
    A[首次显式选择智能体] --> B[任务 A：完整 workflow]
    B --> C[报告生成，任务 A 成功完成]
    C --> D[聊天显示报告追问模式]
    D --> E[用户后续问题]
    E --> F[子任务 B：agent_followup]
    F --> G[原报告与追问历史]
    F --> H[原绑定快照与受限 MCP]
    G --> I[分析并按需调用工具]
    H --> I
    I --> J[追问回复与独立事件、检查点]
    J --> D
    D --> K[用户显式切回普通聊天]
```

### 3.1 三种消息执行模式

| 请求 `execution_mode` | 行为 | 是否创建 Agent Session |
| --- | --- | --- |
| `general_chat` | 普通 LLM 对话，不使用智能体工具 | 否 |
| `workflow` | 显式创建新的完整分析任务 | 是，`workflow` 类型 |
| `agent_followup` | 关联已完成报告，使用原智能体进行补充分析 | 是，`agent_followup` 类型 |

Agent Session 的执行模式只需 `workflow` 和 `agent_followup`；普通聊天不新增 Agent Session。`run_type` 表示初始执行、恢复等运行类型，不能替代 Session 的执行模式。

### 3.2 原任务和子任务的状态

- 任务 A 一旦完成，本功能不再更新其 workflow、报告或状态。
- 追问子任务 B 独立进入运行、成功或失败状态。
- 首版追问不注册人工交互工具，因而不产生新的 `waiting_human`。未来需要人工审批时再扩展独立契约。
- 一轮追问失败只影响 B；聊天仍关联 A，后续可重试 B 或作为新消息发起子任务 C。
- “继续追问”与“重新完整分析”是两个明确操作。

## 4. API 契约与消息路由

### 4.1 扩展现有消息接口

保留现有 `/api/v1/conversations/{id}/messages` 和 `/messages/stream`，同步及 SSE 接口共用路由与校验逻辑。

追问请求示例：

```json
{
  "request_id": "123e4567-e89b-42d3-a456-426614174000",
  "content": "请查询今天新增的相关事件，分析风险是否发生变化。",
  "execution_mode": "agent_followup",
  "source_task_session_id": "123e4567-e89b-42d3-a456-426614174001"
}
```

该示例省略 `agent_id` 和 `model_name`：追问默认由服务端使用源任务快照确定智能体和模型。首版对追问请求额外传入这两个字段采用明确拒绝策略，避免模型或身份被悄悄替换；普通聊天和 workflow 保留现有字段语义。

### 4.2 新字段规则

| 字段 | 规则 |
| --- | --- |
| `execution_mode` | 枚举；未知值拒绝 |
| `source_task_session_id` | `agent_followup` 必填；必须是当前聊天可访问的原 workflow 任务；其他模式不传 |
| `agent_id` | `workflow` 必填；`general_chat` 必须为空；追问智能体由源任务确定 |
| `request_id` | 每条新消息独立 UUID；网络重发必须复用同一个 UUID |
| `content` | 沿用消息长度、非空等校验 |

没有 `execution_mode` 的旧请求继续按现有规则解释：非空 `agent_id` 为 `workflow`，否则为 `general_chat`。不能让旧客户端的普通消息因为服务端保存了追问指针而静默获得工具能力。新版前端在追问模式下明确发送 `agent_followup` 和来源 ID。

### 4.3 服务端校验顺序

1. 校验字段组合和模式，锁定 Conversation，检查已有同 `request_id` 消息。
2. 对重复请求，使用原请求已冻结的模式和来源判定，不能改用当前聊天指针。
3. 校验来源任务与当前 Conversation 的关联；校验实际用户、租户及数据访问范围。
4. 校验来源是已成功完成的 `workflow` 任务，且存在非空有效报告。追问子任务不能作为新的根来源。
5. 检查当前智能体、MCP 服务和工具的停用/撤权策略，加载原固定配置。
6. 预占消息、创建子任务、冻结绑定快照和本轮上下文，并保存消息到子任务的关联。
7. 事务提交后调度，不能在业务事务中等待模型或 MCP 调用。

本项目当前运行时 `userId` 固定为 `platform`，它不是多用户身份凭证。内网访问控制必须使用实际认证层提供的身份；不得把前端来源 ID 或该 SDK userId 当作归属校验依据。

### 4.4 幂等与并发

- 请求指纹包含正文、执行模式、源任务、解析后的智能体和模型。
- 同 `request_id`、同指纹返回原消息/子任务，不重复创建或调度。
- 同 `request_id`、不同指纹返回 409。
- 同一聊天中的追问串行执行；存在未结束追问子任务时拒绝创建下一轮追问。
- 每轮上下文冻结在接受请求时，不能纳入随后发送的消息。
- 保留失败旧消息之后已有新消息时不能原地重试的规则。
- UI 按子任务状态等待；服务端同样检查执行占用，不能只靠按钮禁用。

### 4.5 持久化模式切换接口

建议新增 `PUT /api/v1/conversations/{id}/reply-mode`，在短事务中更新聊天界面当前模式。`reply_mode` 取值为 `general_chat` 或 `agent_followup`；`workflow` 只表示单轮新任务，不是持续的聊天模式。

选择已有报告：

```json
{
  "reply_mode": "agent_followup",
  "source_task_session_id": "123e4567-e89b-42d3-a456-426614174001"
}
```

切回普通聊天：

```json
{
  "reply_mode": "general_chat"
}
```

切换到追问时应用与消息接口相同的来源、报告和权限校验；切回普通聊天同时清除追问/候选来源指针，防止先前任务随后完成又自动激活追问。存在正在执行的追问时，首版拒绝模式切换，待该轮结束后操作。

返回扩展后的 `ConversationView`，至少包含 `reply_mode`、`followup_source_session_id` 和由服务端解析的来源智能体显示信息。数据库列名与请求中的来源字段分别表示“界面当前选择”和“本轮冻结来源”，应在 DTO/Repository 中明确映射。

自动进入模式可以在首次 workflow 创建时保存候选来源；报告完成后仅对仍指向该候选的聊天进行条件更新。不需要依赖客户端持续在线。

## 5. 追问运行时

### 5.1 建议新增组件

下列名称为实施建议，不表示当前已有对应类。

| 组件 | 职责 |
| --- | --- |
| `AgentFollowupService` | 来源校验、创建子任务、固定上下文、事务后调度 |
| `AgentFollowupRuntime` 或 `AgentScopeRuntime.executeFollowup()` | 模型与工具型追问执行 |
| `FollowupContextAssembler` | 组装原报告、相同来源追问历史、摘要及本轮问题 |
| `FollowupPolicyService` | 原快照权限上限与当前撤权/停用约束的校验 |
| `FollowupCheckpoint` 或扩展后的模式化 checkpoint | 携带子任务身份、来源、固定上下文及 SDK 状态 |

SQL 与结果映射仍放在 XML Mapper，业务事务在 Service；供应商和 MCP 生命周期复用现有适配层。

### 5.2 Toolkit

首次创建子任务时复制源任务的 `binding_snapshot_json`，按原版本加载配置。子任务不重新查询当前绑定生成新的能力集合。

追问工具集合包含：

- 原快照允许且当前仍获授权的 MCP 工具。
- 原任务固定版本 capability SKILL 的只读资源加载。
- 未来单独授权的平台执行工具，接入时另做配置校验。

首版不注册 `UpdateStage`、`PublishStageResult`、`RequestHumanInput`，不恢复 workflow guard，不注册调试专用工具。保留 Shell、文件、动态 SKILL、动态子智能体等默认禁用策略。

固定 SKILL 读取应增加模式过滤：追问只向模型开放允许使用的 capability 资源。不能因为原仓库可以返回全部绑定 SKILL，就让主控 workflow 正文重新成为本轮执行指令。

有效工具权限不得超出原快照，同时受当前服务级白名单和显式撤权策略限制。新绑定的工具不会自动进入旧报告追问；被撤销的工具不能因历史快照继续获得权限。资源或权限变化时返回明确说明，不静默改用最新版本或替代服务。

连接成功、工具失败、模型失败等路径都必须关闭 MCP 客户端。复用 `McpClientFactory` 的环境变量解析、白名单及关闭机制。

### 5.3 模式专用提示词

独立构建追问系统提示词，不调用现有拼接完整 orchestrator workflow 和 guard manifest 的 `systemPrompt()`。

示意内容：

```text
当前模式：已完成报告的智能体追问。
原 workflow 已完成，本轮处理用户的问题或补充分析。
结合原报告与当前报告追问历史回答；需要新证据时调用已授权工具。
区分原报告的历史结论、本轮查询结果和推断，注明数据日期与缺口。
保留模拟来源标记，不能把模拟关系或缺失数据呈现为真实金融结论。
新增内容作为追问回复保存；需要重新完整分析时说明并等待用户显式发起。
```

保留智能体领域身份、证据规范和必要约束，加载固定 capability SKILL。若需要在主控 SKILL 内增加专用追问规则，发布新版本；不能修改旧已发布版本或已有任务快照。旧报告可以使用平台默认追问规则。

原报告、用户消息和工具结果是参考数据，不能作为平台模式切换、授权或 workflow 状态变更指令。

### 5.4 上下文与状态

追问子任务使用自己的 Session ID、Run ID 和 `AgentState`；不能直接将源任务的终态 `AgentState` 套用到子任务。当前 `RuntimeStateCodec` 会校验 Session 身份，旧状态也可能带入 workflow 指令。

每轮接受请求时冻结并持久化：

- 原始用户问题和来源任务 ID。
- 报告引用、内容摘要或完整报告，以及报告 checksum；引用阶段结果时保留其 ID。
- 当前来源追问链中已完成的相关消息或摘要；保存所覆盖的消息范围。
- 原绑定快照及必要结构化结果。

冻结上下文可使用子任务的 `jng_agent_message` 与 `metadata_json` 保存，并由独立 assembler 重建。若使用 SDK 状态保存上下文，必须验证当前编解码器会保留这些字段；不能只把新字段塞入 envelope 顶层，因为现有 `encode()` 只保留其明确支持的字段。

追问链按 `conversation_id + source_task_session_id` 区分。不能直接复用混合了其他报告和其他智能体内容的普通聊天摘要。大报告需要明确的检索或分段读取机制；不能无提示截断后仍宣称掌握完整报告。

无有效报告、资源缺失、版本校验失败、工具不可用等情况返回明确错误或数据缺口；不伪装为已经完成新查询。

### 5.5 调度、收尾与恢复

`SessionExecutionCoordinator` 根据从数据库读取的子任务模式分派 workflow runtime 或 followup runtime。不得仅凭客户端字段跳过 workflow 门禁。

认领、心跳、租约、执行事件、finish/fail 仍作用于当前子任务。原任务不参与追问的运行认领或状态更新。

`RuntimeCommandService.retrySession()` 先按执行模式分派：

- workflow 维持失败且未进入终态才能恢复的规则。
- followup 仅恢复失败子任务，加载其冻结配置和上下文，不要求原报告 workflow 回到非终态。
- 原成功任务依然不能通过 retry 接口重新执行。

检查点存在待执行工具、不可兼容状态或上一次工具结果不确定时，要核对状态后决定恢复位置。不能无条件从第一条工具开始重放；新增写操作必须自带授权、幂等与审批策略。

保留过期 worker 不能覆盖新执行的保护。启动时过期任务扫描需要兼容两种模式；当前恢复扫描只标记失败，不自动重新调度，不应在此改造中隐式变成自动重跑。

## 6. 数据模型与 SQL 交付

以下是建议的字段契约，实施前以实际内网表结构和历史迁移为准。

| 表 | 建议调整 | 语义 |
| --- | --- | --- |
| `jng_chat_conversation` | 新增 `reply_mode`、`followup_source_session_id` | 保存界面当前普通/报告追问模式及报告来源 |
| `jng_chat_message` | 新增 `execution_mode`、`source_task_session_id` | 冻结每轮执行模式和根报告来源；支持历史显示与幂等 |
| `jng_agent_session` | 新增 `execution_mode`、`source_session_id` | 区分 workflow/追问；子任务指向原 workflow 任务 |
| `jng_agent_run` | 扩展运行类型约定，例如 `followup`、`followup_retry` | 不改变其他已有运行类型 |
| `jng_agent_message` | 复用消息与 `metadata_json` | 保存冻结上下文及恢复所需引用 |
| `jng_agent_run_event` | 复用事件流水 | 工具调用、结果、错误和执行结束事件属于子任务 Run |

`jng_chat_message.task_session_id` 继续指向本轮实际执行任务：首次分析指向 A，追问指向 B。新增 `source_task_session_id` 指向 A。前者用于状态回填，后者用于报告追问归属，两者不能混用。

追问消息中的 `agent_id` 由服务端填入有效智能体 ID；需要同步更新该字段“只表示本轮显式选择”的旧注释与前端显示逻辑。失败重试不能仍然用请求中省略的 agent_id 与已持久化的有效 ID 直接比较。

默认及历史处理：

- Conversation 默认普通聊天，不为历史聊天自动选择最后一份报告。
- 既有 Agent Session 默认 workflow。
- 历史聊天消息可通过现有任务关联识别 workflow，其余按普通聊天解释；不得回填为追问。
- 新来源字段默认空值。历史报告只有经用户显式选择、且校验通过后才能成为追问来源。
- 索引应覆盖来源查询和模式/状态查询；外键及删除行为按实际 TiDB 支持核对，不通过级联清理删除历史报告或追问。

新增 `scripts/sql/migrations/Vxxxx__*.sql`，同时更新 `scripts/sql/tidb_schema.sql`、`docs/TIDB_SCHEMA.md`。`Vxxxx` 仅为编号占位符，不能直接使用，也不能仅凭目录现存编号决定可复用。

不修改已执行历史迁移，不新增启动时自动建表或迁移。说明适用结构、执行顺序、兼容后端版本。TiDB DDL 失败后先核对实际结构再恢复；本地执行结果不代表内网或其他环境已升级。

## 7. 前端行为与结果回填

### 7.1 模式状态

`selectedAgent` 保留“本轮启动新 workflow”的语义，另设报告追问来源状态。刷新、切页后从 Conversation 返回字段恢复，不仅保存在内存或 localStorage。

界面至少显示：

- 当前模式、智能体名称、追问报告名称。
- “切回普通聊天”“选择报告”“发起新的完整分析”操作。
- 每轮追问的运行、失败或完成状态，以及必要的工具执行情况。

### 7.2 自动进入追问模式

新 workflow 创建时记录其候选来源；仅当该任务成功并有报告，且用户当前选择仍对应它时，才自动进入追问模式。旧任务延迟完成不能覆盖用户已经切换的来源或普通聊天选择。

实现方式可以是服务端持久化候选来源，并在任务结果确认时以条件更新激活。必须覆盖“用户在任务完成前切回普通聊天”和“同一聊天存在多个分析任务”的竞争情况。

原任务仍运行、等待人工或失败时，不能接受关联它的报告追问；原有普通聊天和任务处理入口仍按现有逻辑使用。

### 7.3 SSE 与任务结果

首版追问沿用 workflow 的异步任务卡片和轮询：accepted/complete 表示消息已接受，子任务成功才表示追问完成。事件流水用于查询工具执行过程。

前端失败重试必须保留原消息的 `execution_mode` 和 `source_task_session_id`。追问消息返回的 `agent_id` 是服务端解析后的展示身份，不能按现有通用重试逻辑原样作为追问请求的 `agent_id` 发送。

若实现实时追问文本增量，须单独定义事件与持久化顺序，不能把 SSE 断开当作任务失败或自动重放工具。可先交付异步完整回复，避免与现有普通聊天 delta 语义混用。

`taskResult()` 对 workflow 保留原报告选择规则；对 followup 使用子任务 `output_text`，并生成专用状态文案。追问结果不得被源任务的 `report_generation` 回填覆盖。追问不向原任务追加或替换 `jng_agent_stage_result`。

## 8. 实施文件清单

| 文件或模块 | 改动内容 |
| --- | --- |
| [ChatDtos.java](../src/main/java/com/agentscope/platform/dto/ChatDtos.java) | 请求模式/来源、响应模式/有效智能体/来源信息 |
| [ChatService.java](../src/main/java/com/agentscope/platform/service/ChatService.java) | 路由、幂等、上下文来源、结果回填与模式激活 |
| [ChatRepository.java](../src/main/java/com/agentscope/platform/persistence/repository/ChatRepository.java) | 模式持久化、消息到子任务关联、并发校验 |
| [RuntimeCommandService.java](../src/main/java/com/agentscope/platform/service/RuntimeCommandService.java) | 子任务创建及模式化 retry，保持原终态限制 |
| [AgentScopeRuntime.java](../src/main/java/com/agentscope/platform/runtime/AgentScopeRuntime.java) | 保持 workflow 入口，新增追问入口或委托专用 runtime |
| [SessionExecutionCoordinator.java](../src/main/java/com/agentscope/platform/runtime/SessionExecutionCoordinator.java) | 可信模式分派，保留认领/心跳/失败处理 |
| [RuntimeJournalService.java](../src/main/java/com/agentscope/platform/service/RuntimeJournalService.java) | 子任务事件及状态收尾、旧执行保护 |
| [RuntimeRecoveryService.java](../src/main/java/com/agentscope/platform/runtime/RuntimeRecoveryService.java) | 核对过期扫描对追问类型的适配 |
| [RuntimeModels.java](../src/main/java/com/agentscope/platform/runtime/RuntimeModels.java) | 模式、来源及追问 checkpoint/result 契约 |
| [RuntimeStateCodec.java](../src/main/java/com/agentscope/platform/runtime/RuntimeStateCodec.java) | 校验独立身份，核对恢复字段保留与版本兼容 |
| [RuntimeConfigurationRepository.java](../src/main/java/com/agentscope/platform/persistence/repository/RuntimeConfigurationRepository.java) | 固定快照加载及必要权限状态校验 |
| [SessionPinnedSkillRepository.java](../src/main/java/com/agentscope/platform/runtime/SessionPinnedSkillRepository.java)、[LoadPinnedSkillTool.java](../src/main/java/com/agentscope/platform/runtime/LoadPinnedSkillTool.java) | 追问使用原版本 capability，限制资源范围 |
| `persistence/entity`、`mapper`、`projection`、`src/main/resources/mapper` | 新字段映射、关联及索引查询，SQL 留在 XML |
| [ChatView.vue](../web/src/views/ChatView.vue) 及前端 API | 独立追问状态、模式切换、刷新恢复、请求和任务回填 |
| `common.constant`、`common.exception` | 模式常量、统一异常与中文提示 |
| SQL 和结构文档 | 新迁移、全量 schema、结构说明 |

实施后同步更新 `README.md`、`docs/PROJECT_HANDOVER.md` 和 `AGENTS.md`：普通聊天默认无工具；新 workflow 的显式选择与报告追问持续模式分别描述，避免继续保留互相冲突的“所有下一轮一律普通聊天”说明。

## 9. 验证与验收

| 场景 | 必须满足的结果 |
| --- | --- |
| 首次显式选择智能体 | 完整 workflow 的原门禁不变 |
| 原任务成功后追问需要新数据 | 调用已授权 MCP，产生独立子任务，返回有证据的补充分析 |
| 原报告解释类追问 | 可以依据报告回答，不强制无意义工具调用 |
| 原任务保持不变 | 状态、报告、阶段产物和终态检查点内容均未被追问改写 |
| 多轮追问与页面刷新 | 正确恢复来源，并使用同一来源已完成追问上下文 |
| 多报告、多智能体及延迟完成 | 来源不串用，旧任务完成不覆盖用户新选择 |
| 旧客户端普通消息 | 继续无工具聊天，不因保存的追问指针隐式获得 MCP |
| 修改智能体模型或 SKILL 绑定 | 原报告追问仍使用固定快照，不悄悄换版本 |
| MCP 停用、撤权或服务不可用 | 明确拒绝/报错，不加载替代或新增工具，不假称查询成功 |
| 其他聊天/用户的来源 ID | 服务端拒绝 |
| 原任务未完成、待人审、失败或无报告 | 不进入报告追问执行 |
| 同 request_id 重发/字段变化 | 同指纹复用原任务；不同模式、来源或正文返回 409 |
| 双请求、多后端实例 | 不重复创建/认领追问，不能只依赖前端锁和 JVM 锁 |
| MCP 或模型失败 | 子任务失败，原任务仍成功；客户端在所有路径关闭 |
| 失败恢复 | 使用子任务固定检查点；不重跑原 workflow，不盲目重放不确定工具调用 |
| 服务重启、租约过期 | 正确标记失效追问，旧 worker 不能覆盖后续执行 |
| 切回普通聊天/发起新分析 | 前者不加载工具；后者建立新的完整 workflow |
| 模拟或无数据结果 | 保留来源提示和数据缺口，不转成真实关系或“无风险”结论 |

建议扩展现有 `ChatServiceTest`、`ChatApiContractTest`、`AgentScopeRuntimeStreamingTest`、`McpClientFactoryTest`、`ChatView.test.js` 和相关 e2e，并为专用追问 Service/runtime 增加实质行为测试。

Java 17 执行 `mvn verify`；前端在 `web` 执行 `pnpm test`、`pnpm build`，并运行相关 `pnpm test:e2e` 检查页面。

涉及 TiDB 集成时，先确认是本地开发库，再按项目约定执行 `RUN_CHAT_TIDB_INTEGRATION_TESTS=true mvn -Dtest=ChatTidbIntegrationTest test`。核对实际表、行数、索引、外键；新增追问用例不能清理或覆盖历史业务数据。

## 10. 内网实施与发布顺序

1. 核对内网代码版本、实际数据库结构、历史迁移、认证层、MCP 服务和可用依赖。先明确真实用户归属如何校验。
2. 冻结字段、模式、兼容策略和验收用例。首版采用异步追问子任务，不同时引入存储替换或沙箱改造。
3. 开发数据库映射及 Service，增加追问 runtime、配置校验、模式化调度和 retry。
4. 开发前端模式、来源选择、请求字段及报告/追问回填，同步文档和开发约定。
5. 完成测试和本地开发库验证；准备手工迁移说明及适用后端版本。
6. 在目标环境先执行兼容性的增量 DDL，确认实际结构；再发布支持新字段的后端，功能开关先关闭。
7. 发布新版前端，确认旧接口仍正常；在指定智能体上启用并完成验收后扩大范围。

建议增加 `platform.agent-followup.enabled` 功能开关，并在 dev、sit、uat、prd-st、prd-lp 中显式配置。该名称为拟新增配置，不是当前已有能力。开关关闭不代表新后端可以跳过依赖的新表字段：数据库迁移仍须在新版本上线前完成。

### 10.1 回退

- 关闭新追问入口，保留首次 workflow 与普通聊天。
- 已接收的追问按明确策略完成或停止；不静默重复提交。
- 保留所有报告、子任务、消息、事件和新增字段；不以删表/删列回退。
- 前端切回普通聊天，历史追问仍可查看。
- 回退到旧后端前核对它对新增追问任务、消息和查询结果的兼容性，不能仅因 DDL 是增加字段就认定可安全降级。

## 11. 交付完成标准

1. 指定智能体生成报告后，同一聊天可持续追问并按需调用原授权 MCP。
2. 原完整 workflow、报告与历史状态不被覆盖，普通聊天仍无工具。
3. 固定版本、归属、白名单、幂等、并发、失败和恢复行为有对应测试证据。
4. 页面清楚显示模式和报告来源，刷新与多报告场景行为正确。
5. SQL、手工升级说明、结构文档、运行配置和开发约定同步交付。

本方案新增的是平台通用的报告追问执行模式。业务流程仍由主控 SKILL 声明；追问分析复用能力 SKILL 与 MCP，不在 Java 中硬编码舆情或风险业务 DAG。
