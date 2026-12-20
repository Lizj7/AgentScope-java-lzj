import './helpers/register-mocks.mjs'
import test from 'node:test'
import assert from 'node:assert/strict'
import { effectScope, nextTick, reactive, ref } from 'vue'
import { apiCalls, resetApiMocks, setApiHandlers } from './helpers/mock-apis.mjs'
import { messages as toastMessages, resetMessages } from './helpers/mock-element-plus.mjs'

const { useConversationPolling } = await import(
  '../src/composables/agentTask/conversation/useConversationPolling.js'
)
const { useConversationTaskBoard } = await import(
  '../src/composables/agentTask/conversation/useConversationTaskBoard.js'
)
const { useHistoryFormatting } = await import(
  '../src/composables/history/useHistoryFormatting.js'
)
const { useAgentTaskCard } = await import(
  '../src/composables/sessions/useAgentTaskCard.js'
)
const { useTaskStagesAndCot } = await import(
  '../src/composables/sessions/useTaskStagesAndCot.js'
)

test('useConversationPolling 在 waiting_async_job 期间持续轮询并在终态后停止', async () => {
  resetApiMocks()
  const scope = effectScope()
  const conversation = ref({
    id: 'conv-1',
    status: 'idle',
    waiting_async_job_count: 1,
    messages: [
      {
        id: 'm1',
        role: 'assistant',
        tasks: [
          {
            id: 'sess-1',
            status: 'waiting_async_job',
            active_async_job: {
              job_id: 'ajob_1',
              tool_name: 'ExecuteCustomerScreening',
              status: 'running',
              progress_json: { step: 'scan', completed: 2, total: 5, message: '排查中' }
            }
          }
        ]
      }
    ]
  })
  const workspaceFiles = ref([])
  const error = ref('')
  const refreshedBoards = []

  setApiHandlers({
    agentConversationById: async () => ({
      id: 'conv-1',
      status: 'idle',
      waiting_async_job_count: 0,
      messages: [
        {
          id: 'm1',
          role: 'assistant',
          tasks: [{ id: 'sess-1', status: 'succeeded' }]
        }
      ]
    })
  })

  const polling = scope.run(() =>
    useConversationPolling({
      conversation,
      workspaceFiles,
      error,
      onApply: (next) => {
        conversation.value = next
      },
      onRefreshTaskBoard: (id) => {
        refreshedBoards.push(id)
      }
    })
  )

  assert.equal(polling.shouldPoll.value, true)
  await polling.refresh()
  assert.equal(polling.shouldPoll.value, false)
  assert.deepEqual(refreshedBoards, ['conv-1'])
  assert.equal(
    apiCalls.some((c) => c.name === 'agentConversationById'),
    true
  )

  // 仅存在 waiting_async_job_count（消息尚未同步）时也应保持轮询
  conversation.value = { id: 'conv-1', status: 'idle', waiting_async_job_count: 1, messages: [] }
  assert.equal(polling.shouldPoll.value, true)

  polling.stopPolling()
  scope.stop()
})

test('useConversationTaskBoard 将 waiting_async_job 计入运行中并合并 active_async_job 与支持取消', async () => {
  resetApiMocks()
  resetMessages()
  const scope = effectScope()
  const conversation = ref({
    id: 'conv-2',
    messages: [
      {
        id: 'm1',
        role: 'assistant',
        tasks: [{ id: 'sess-async', status: 'waiting_async_job' }]
      },
      {
        id: 'm2',
        role: 'assistant',
        tasks: [{ id: 'sess-run', status: 'running' }]
      }
    ]
  })
  const messageList = ref(null)
  let afterCancelCount = 0

  setApiHandlers({
    listConversationTasks: async () => ({
      conversationId: 'conv-2',
      runningCount: 1,
      waiting_async_job_count: 1,
      tasks: [
        {
          sessionId: 'sess-async',
          agentName: '舆情智能体',
          status: 'waiting_async_job',
          active_async_job: {
            job_id: 'ajob_2',
            tool_name: 'ExecuteCustomerScreening',
            status: 'running',
            progress_json: { step: 'match', completed: 4, total: 8, message: '匹配关联客户' }
          }
        }
      ]
    })
  })

  const board = scope.run(() =>
    useConversationTaskBoard({
      conversation,
      messageList,
      onAfterCancel: async () => {
        afterCancelCount += 1
      }
    })
  )

  await board.refreshTaskBoard('conv-2')
  assert.equal(board.boardCounts.value.running, 2)
  assert.equal(board.boardCounts.value.waitingAsyncJob, 1)
  assert.equal(board.taskMetaMap.value['sess-async'].activeAsyncJob.job_id, 'ajob_2')
  const mergedTask = board.tasks.value.find((t) => t.id === 'sess-async')
  assert.equal(mergedTask.active_async_job.progress_json.completed, 4)

  await board.handleCancelTask(mergedTask)
  const cancelCall = apiCalls.find((c) => c.name === 'cancelConversationTask')
  assert.deepEqual(cancelCall.args, ['conv-2', 'sess-async'])
  assert.equal(afterCancelCount, 1)
  assert.equal(toastMessages.at(-1).msg, '已停止后台处理中的子任务')

  scope.stop()
})

test('useHistoryFormatting 将 waiting_async_job_count 展示为活跃运行态', () => {
  const scope = effectScope()
  const formatting = scope.run(() =>
    useHistoryFormatting({
      route: { query: {} },
      conversations: ref([])
    })
  )
  const item = { id: 'c1', runningTaskCount: 1, queuedTaskCount: 0, waiting_async_job_count: 1 }
  assert.equal(formatting.statusDotClass(item), 'is-running')
  assert.equal(formatting.statusDotTitle(item), '运行中 2（含后台处理 1）')

  const onlyAsync = { id: 'c2', runningTaskCount: 0, queuedTaskCount: 0, waiting_async_job_count: 1 }
  assert.equal(formatting.statusDotClass(onlyAsync), 'is-running')
  assert.equal(formatting.statusDotTitle(onlyAsync), '运行中 1（含后台处理 1）')
  scope.stop()
})

test('useAgentTaskCard 在 waiting_async_job 下展示进度、支持停止且不弹出人工审核表单', async () => {
  resetApiMocks()
  const scope = effectScope()
  const emitted = []
  const props = reactive({
    task: {
      id: 'sess-card',
      status: 'waiting_async_job',
      currentStage: 'transmission',
      stageResults: [],
      pendingInteraction: { id: 'stale-hi-1', requestJson: {} },
      active_async_job: {
        job_id: 'ajob_3',
        tool_name: 'ExecuteCustomerScreening',
        status: 'running',
        progress_json: { step: 'scan', completed: 6, total: 10, message: '扫描高风险敞口' }
      },
      events: [
        {
          id: 'ev-1',
          eventType: 'ASYNC_SERVICE_PROGRESS',
          payloadJson: { tool_name: 'ExecuteCustomerScreening', completed: 6, total: 10, message: '扫描高风险敞口' }
        }
      ]
    },
    activeAsyncJob: null,
    queuePosition: 0,
    toolNameMap: {},
    stageNameMap: {}
  })

  const card = scope.run(() =>
    useAgentTaskCard(props, (event, payload) => emitted.push({ event, payload }))
  )

  assert.equal(card.statusText.value, '名单排查中')
  assert.equal(card.asyncJobProgress.value.countText, '6 / 10')
  assert.equal(card.asyncJobProgress.value.stageText, '扫描高风险敞口')
  assert.equal(card.canCancel.value, true)
  assert.equal(card.showHumanReview.value, false)
  assert.equal(card.hasTracePanel.value, true)
  assert.equal(card.traceSummaryText.value, '名单排查中 · 扫描高风险敞口 · 进度 6 / 10')
  assert.equal(card.asyncServiceEvents.value.length, 1)

  card.handleCancel()
  assert.equal(emitted.length, 1)
  assert.equal(emitted[0].event, 'cancel')
  assert.equal(emitted[0].payload.id, 'sess-card')

  // waiting_human 且存在 pendingInteraction 时才允许显示人工审核表单
  props.task.status = 'waiting_human'
  await nextTick()
  assert.equal(card.showHumanReview.value, true)

  // 从 waiting_async_job 变为 failed 不应自动触发 retry
  props.task.status = 'waiting_async_job'
  await nextTick()
  props.task.status = 'failed'
  await nextTick()
  assert.equal(
    apiCalls.some((c) => c.name === 'sessionsRetryApi'),
    false
  )

  scope.stop()
})

test('useTaskStagesAndCot 在 waiting_async_job 下返回正确标签与取消状态', () => {
  const scope = effectScope()
  const props = reactive({
    task: {
      id: 'sess-wb',
      status: 'waiting_async_job',
      stageResults: [],
      events: [],
      active_async_job: {
        job_id: 'ajob_4',
        tool_name: 'CustomBatchTool',
        status: 'running',
        progress_json: null
      }
    },
    taskMetaMap: {},
    activeAsyncJob: null,
    toolNameMap: {},
    stageNameMap: {}
  })
  const wb = scope.run(() => useTaskStagesAndCot(props))
  assert.equal(wb.statusText.value, '后台处理中')
  assert.equal(wb.canCancelActive.value, true)
  assert.equal(wb.asyncJobProgress.value, null)
  scope.stop()
})
