# 会话停止接口 — 前端联调文档

## 1. 功能说明

用户可手动停止正在执行中的会话（含两种类型）。调用后：
- **智能体任务**：立即中断后端执行线程（不等 lease 超时），DB 标记 session/run/interaction 为终止态，会话不可再 retry
- **普通 LLM 对话**：立即中断模型生成线程，已生成的部分内容保留，消息状态标记为 `stopped`

## 2. 统一停止接口

### POST `/api/v1/conversations/{id}/stop` （推荐）

前端只需传 `conversationId`，后端自动路由：
- 若会话中存在关联的智能体任务 → 走智能体停止链路
- 否则 → 走普通 LLM 对话停止链路（cancel FutureTask）

**路径参数：**

| 参数 | 类型 | 说明 |
|------|------|------|
| id | string | `jng_chat_conversation.id`，即前端当前的 conversationId |

**请求体：** 无

**成功响应 (200)：** 返回 `ConversationView`（同 `GET /api/v1/conversations/{id}`），消息列表中对应消息的 `status` 变为 `"stopped"`。

**错误响应：**

| HTTP 状态码 | 场景 |
|-------------|------|
| 404 | conversationId 不存在 |
| 409 | 当前没有正在进行的生成任务 / 智能体会话已是终态 |

### 前端交互逻辑（统一）

```js
// 何时显示停止按钮：conversation 状态为 running
showStopButton = conversation.status === 'running'

// 点击停止
await fetch(`/api/v1/conversations/${conversationId}/stop`, { method: 'POST' })
// 刷新会话详情即可看到 stopped 状态
```

### 识别 stopped 终态

消息列表中 `message.status === 'stopped'` 时：
- 展示"已被手动停止"提示
- 隐藏停止按钮
- 停止轮询

---

## 3. 智能体停止接口（底层，通常无需直接调用）

### POST `/api/v1/sessions/{sessionId}/stop`

**路径参数：**

| 参数 | 类型 | 说明 |
|------|------|------|
| sessionId | string | `jng_agent_session.id`，即前端消息中的 `taskSessionId` |

**请求体：** 无

**请求头：** 需携带登录态（与其他接口一致）

### 成功响应 (200)

返回 `AgentSessionView`，结构同 `GET /api/v1/sessions/{sessionId}`：

```json
{
  "id": "sess-xxx",
  "agentId": "agent-yyy",
  "title": "...",
  "status": "stopped",
  "currentStage": "report_generation",
  "inputText": "...",
  "outputText": null,
  "startedAt": "2026-11-06T10:00:00",
  "finishedAt": "2026-11-06T10:05:32",
  "createdAt": "2026-11-06T10:00:00",
  "updatedAt": "2026-11-06T10:05:32",
  "lastRunError": "manually stopped by user",
  "pendingInteraction": null,
  "messages": [],
  "stageResults": [],
  "events": [],
  "modelName": "qwen-max"
}
```

### 错误响应

| HTTP 状态码 | 场景 | 响应体示例 |
|-------------|------|-----------|
| 404 | sessionId 不存在 | `{"detail":"智能体会话不存在"}` |
| 409 | 会话已是终态（stopped/succeeded/failed） | `{"detail":"会话已终止，无法停止"}` |

> 注意：`succeeded` 和 `failed` 状态的会话同样返回 409，因为 stop 只对 `running` 和 `waiting_human` 生效。

### 智能体状态文案映射

| session.status | 展示文案 |
|----------------|---------|
| `running` | 智能体分析正在进行… |
| `waiting_human` | 智能体分析正在等待人工审核 |
| `succeeded` | 展示 stageResults 中 report_generation 的 contentMarkdown |
| `failed` | 智能体分析失败，可在任务卡片中重试 |
| `stopped` | **智能体分析已被手动停止。** |

### 与 retry 的关系

- `stopped` 状态 **不可** retry（retry 仅允许 `failed`）
- 如需重新分析，用户应发起新消息创建新会话

## 4. 时序图

```
前端                    后端 Controller          Coordinator              Runtime线程
 │                         │                        │                        │
 │── POST /stop ──────────▶│                        │                        │
 │                         │── coordinator.stop() ─▶│                        │
 │                         │                        │── thread.interrupt() ─▶│
 │                         │                        │   stopped.set(true)     │
 │                         │                        │                        │◀─ block() 被唤醒
 │                         │                        │                        │  抛出 SessionStoppedException
 │                         │── journalService.      │                        │
 │                         │   stopSession() [TX]   │                        │
 │                         │   (DB: run→failed,     │                        │
 │                         │    interaction→cancel, │                        │
 │                         │    session→stopped)    │                        │
 │◀── 200 AgentSessionView │                        │                        │
 │                         │                        │        finally: 清理槽位│
```

## 5. 注意事项

- 停止操作是**幂等安全**的：第二次调用会收到 409，不会报错崩溃
- 若会话处于 `waiting_human`（等待人工确认），stop 同样有效——取消 pending interaction 并标记 stopped
- 停止后 `events` 列表中不会有额外事件写入（运行线程直接退出）
- 前端轮询 `GET /api/v1/sessions/{id}` 时，`status=stopped` 即为最终态，无需继续轮询
