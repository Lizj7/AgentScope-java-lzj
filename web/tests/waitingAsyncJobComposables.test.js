import './helpers/register-mocks.mjs'
import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
import { fileURLToPath } from 'node:url'
import { effectScope, nextTick, reactive, ref } from 'vue'
import { apiCalls, resetApiMocks, setApiHandlers } from './helpers/mock-apis.mjs'
import { messages as toastMessages, resetMessages } from './helpers/mock-element-plus.mjs'

const { useConversationPolling } = await import(
  '../src/composables/agentTask/conversation/useConversationPolling.js'
)
const {
  clampBoardHeightRatio,
  maxBoardHeightRatioForHeight,
  shouldResetBoardOnCotExpand,
  DEFAULT_BOARD_HEIGHT_RATIO,
  EXPANDED_BOARD_HEIGHT_RATIO,
  MIN_BOARD_HEIGHT_RATIO,
  MAX_BOARD_HEIGHT_RATIO,
  MIN_DETAIL_ZONE_HEIGHT_PX,
  useConversationTaskBoard
} = await import('../src/composables/agentTask/conversation/useConversationTaskBoard.js')
const { useHistoryFormatting } = await import(
  '../src/composables/history/useHistoryFormatting.js'
)
const { useAgentTaskCard } = await import(
  '../src/composables/sessions/useAgentTaskCard.js'
)
const { useTaskStagesAndCot } = await import(
  '../src/composables/sessions/useTaskStagesAndCot.js'
)
const { parseTaskTimeMs, useTaskElapsedTimer } = await import(
  '../src/composables/sessions/useTaskElapsedTimer.js'
)
const {
  buildTaskBoardTabs,
  extractLatestCotPreview,
  filterBoardTasks,
  getTaskBoardCategory,
  sortBoardTasks,
  stripMarkdownForPreview
} = await import('../src/composables/sessions/sessionTaskUtils.js')
const { fileBadge } = await import('../src/utils/fileHelper.js')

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
  assert.equal('asyncServiceEvents' in card, false)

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
  assert.equal('asyncServiceEvents' in wb, false)
  assert.equal(wb.cotExpanded.value, false)
  scope.stop()
})

test('useTaskStagesAndCot 默认收起 CoT，运行增量不自动展开，切换任务强制重置收起', async () => {
  const scope = effectScope()
  const props = reactive({
    task: {
      id: 'task-a',
      status: 'running',
      stageResults: [],
      events: [
        {
          id: 'ev-1',
          runId: 'r1',
          eventType: 'THINKING_BLOCK_DELTA',
          payloadJson: { reply_id: 'rp1', block_id: 'b1', text: '正在核验**关联担保**风险敞口路径' },
          createdAtStr: '2026-12-20 10:00:01'
        }
      ]
    },
    taskMetaMap: {},
    activeAsyncJob: null,
    toolNameMap: {},
    stageNameMap: {}
  })

  const wb = scope.run(() => useTaskStagesAndCot(props))
  assert.equal(wb.cotExpanded.value, false)
  assert.equal(wb.cotPreviewText.value, '模型正在深度推理…')

  // 运行中新增 delta 不应自动展开
  props.task.events.push({
    id: 'ev-2',
    runId: 'r1',
    eventType: 'THINKING_BLOCK_DELTA',
    payloadJson: { reply_id: 'rp1', block_id: 'b2', text: '继续补充更多推理内容用于测试自动展开禁止' },
    createdAtStr: '2026-12-20 10:00:02'
  })
  await nextTick()
  assert.equal(wb.cotExpanded.value, false)

  // 手动展开后切换 task.id 必须强制重置为收起
  wb.toggleCot()
  assert.equal(wb.cotExpanded.value, true)
  props.task = {
    id: 'task-b',
    status: 'succeeded',
    stageResults: [],
    events: [
      {
        id: 'ev-3',
        runId: 'r2',
        eventType: 'TEXT_BLOCK_DELTA',
        payloadJson: { reply_id: 'rp2', block_id: 'b1', text: '# 总结\n已完成全部穿透核验。' },
        createdAtStr: '2026-12-20 10:02:00'
      }
    ]
  }
  await nextTick()
  assert.equal(wb.cotExpanded.value, false)
  assert.equal(wb.cotPreviewText.value, '总结 已完成全部穿透核验。')
  scope.stop()
})

test('extractLatestCotPreview 剥离 Markdown 并处理空值降级', () => {
  assert.equal(
    stripMarkdownForPreview('## **核验结论**\n- 查看 [报告](https://example.com/a) 与 `SQL`'),
    '核验结论 查看 报告 与 SQL'
  )
  assert.equal(
    extractLatestCotPreview([], '正在执行：关联图谱查询…', true),
    '正在执行：关联图谱查询…'
  )
  assert.equal(extractLatestCotPreview([], '', true), '模型正在思考分析中…')
  assert.equal(extractLatestCotPreview([], '', false), '点击按需查看模型推理过程')
  assert.equal(
    extractLatestCotPreview([{ text: '```json\n{"a":1}\n```\n**已完成**三轮风险复核' }], '', false),
    '已完成三轮风险复核'
  )
})

test('看板 4 态分类、排序、筛选与 waitingHuman 条件展示', () => {
  assert.equal(getTaskBoardCategory('running'), 'active')
  assert.equal(getTaskBoardCategory('waiting_async_job'), 'active')
  assert.equal(getTaskBoardCategory('queued'), 'active')
  assert.equal(getTaskBoardCategory('waiting_human'), 'waiting_human')
  assert.equal(getTaskBoardCategory('succeeded'), 'succeeded')
  assert.equal(getTaskBoardCategory('completed'), 'succeeded')
  assert.equal(getTaskBoardCategory('failed'), 'abnormal')
  assert.equal(getTaskBoardCategory('stopped'), 'abnormal')
  assert.equal(getTaskBoardCategory('cancelled'), 'abnormal')
  assert.equal(getTaskBoardCategory('interrupted'), 'abnormal')

  const baseTasks = [
    { id: 't1', status: 'succeeded', updatedAtStr: '2026-12-20 10:00:00' },
    { id: 't2', status: 'waiting_async_job', updatedAtStr: '2026-12-20 10:01:00' },
    { id: 't3', status: 'queued', updatedAtStr: '2026-12-20 10:02:00' },
    { id: 't4', status: 'failed', updatedAtStr: '2026-12-20 10:03:00' },
    { id: 't5', status: 'cancelled', updatedAtStr: '2026-12-20 10:04:00' }
  ]

  // 无 waiting_human 时仅展示 4 个常驻 Tab
  const tabs4 = buildTaskBoardTabs(baseTasks)
  assert.deepEqual(
    tabs4.map((t) => [t.key, t.count]),
    [
      ['all', 5],
      ['active', 2],
      ['succeeded', 1],
      ['abnormal', 2]
    ]
  )
  assert.equal(tabs4.find((t) => t.key === 'active').waitingAsyncJob, 1)
  assert.equal(tabs4.find((t) => t.key === 'active').queued, 1)

  // 存在 waiting_human 时动态插入第 5 个「待确认」Tab
  const withHuman = [...baseTasks, { id: 't6', status: 'waiting_human', updatedAtStr: '2026-12-20 09:59:00' }]
  const tabs5 = buildTaskBoardTabs(withHuman)
  assert.deepEqual(
    tabs5.map((t) => [t.key, t.count]),
    [
      ['all', 6],
      ['active', 2],
      ['waiting_human', 1],
      ['succeeded', 1],
      ['abnormal', 2]
    ]
  )

  // 优先级排序：waiting_human > waiting_async_job > queued > failed > cancelled > succeeded
  assert.deepEqual(
    sortBoardTasks(withHuman, 'priority').map((t) => t.id),
    ['t6', 't2', 't3', 't4', 't5', 't1']
  )
  assert.deepEqual(
    filterBoardTasks(baseTasks, 'active').map((t) => t.id),
    ['t2', 't3']
  )
  assert.deepEqual(
    filterBoardTasks(baseTasks, 'abnormal').map((t) => t.id),
    ['t4', 't5']
  )
})

test('useConversationTaskBoard 单页三段式支持放大还原、拖拽比例、筛选联动、切换选中与失败重试', async () => {
  resetApiMocks()
  resetMessages()
  const scope = effectScope()
  const conversation = ref({
    id: 'conv-board',
    messages: [
      {
        id: 'm1',
        role: 'assistant',
        tasks: [
          { id: 's1', status: 'failed', title: '任务一' },
          { id: 's2', status: 'succeeded', title: '任务二' }
        ]
      }
    ]
  })
  const board = scope.run(() =>
    useConversationTaskBoard({
      conversation,
      messageList: ref(null)
    })
  )

  // 已移除双 Tab workbenchMode，默认单页紧凑 1/3 看板态
  assert.equal('workbenchMode' in board, false)
  assert.equal(board.boardExpanded.value, false)
  assert.equal(board.boardHeightRatio.value, null)

  // 放大/还原看板列表区域
  board.toggleBoardExpanded()
  assert.equal(board.boardExpanded.value, true)
  assert.equal(board.boardHeightRatio.value, EXPANDED_BOARD_HEIGHT_RATIO)

  // 放大态切换选中任务立即联动 activeTask，但不强制打断放大态以便连续对比
  board.panelCollapsed.value = true
  board.selectTask({ id: 's1', status: 'failed' })
  assert.equal(board.activeTask.value.id, 's1')
  assert.equal(board.panelCollapsed.value, false)
  assert.equal(board.boardExpanded.value, true)

  board.selectTask({ id: 's2', status: 'succeeded' })
  assert.equal(board.activeTask.value.id, 's2')
  assert.equal(board.boardExpanded.value, true)

  // 一键还原恢复默认 1/3
  board.toggleBoardExpanded()
  assert.equal(board.boardExpanded.value, false)
  assert.equal(board.boardHeightRatio.value, null)

  // 拖拽高度比例边界钳制与自动判定放大态
  assert.equal(clampBoardHeightRatio('invalid'), DEFAULT_BOARD_HEIGHT_RATIO)
  assert.equal(clampBoardHeightRatio(5), MIN_BOARD_HEIGHT_RATIO)
  assert.equal(clampBoardHeightRatio(95), MAX_BOARD_HEIGHT_RATIO)
  board.setBoardHeightRatio(62.4)
  assert.equal(board.boardHeightRatio.value, 62.4)
  assert.equal(board.boardExpanded.value, true)
  board.setBoardHeightRatio(28)
  assert.equal(board.boardHeightRatio.value, 28)
  assert.equal(board.boardExpanded.value, false)
  board.resetBoardHeight()
  assert.equal(board.boardExpanded.value, false)
  assert.equal(board.boardHeightRatio.value, null)

  // 顶栏状态徽章联动：自动展开工作台并切换筛选，无 waiting_human 时回退 all
  board.panelCollapsed.value = true
  board.openBoardWithFilter('waiting_human')
  assert.equal(board.panelCollapsed.value, false)
  assert.equal(board.boardFilter.value, 'all')

  board.panelCollapsed.value = true
  board.openBoardWithFilter('abnormal')
  assert.equal(board.panelCollapsed.value, false)
  assert.equal(board.boardFilter.value, 'abnormal')

  // 失败重试调用 sessionsRetryApi
  await board.handleRetryTask({ id: 's1', status: 'failed' })
  assert.equal(
    apiCalls.some((c) => c.name === 'sessionsRetryApi' && c.args[0] === 's1'),
    true
  )

  // resetTaskBoard 重置所有看板状态
  board.setBoardExpanded(true)
  board.workbenchExpandedWide.value = true
  board.resetTaskBoard()
  assert.equal(board.boardExpanded.value, false)
  assert.equal(board.boardHeightRatio.value, null)
  assert.equal(board.boardFilter.value, 'all')
  assert.equal(board.workbenchExpandedWide.value, false)
  scope.stop()
})

test('PC 工作台防裁切动态上限、CoT 展开自动还原与单页契约', () => {
  // 动态拖拽上限：保证中区始终预留 >= 156px 可视空间
  assert.equal(MIN_DETAIL_ZONE_HEIGHT_PX, 156)
  // 768px 矮屏容器（假设 zonesHeight=500）最多 68.8%
  assert.equal(maxBoardHeightRatioForHeight(500), 68.8)
  // 1080p 大屏容器（假设 zonesHeight=860）仍受全局 78% 限制
  assert.equal(maxBoardHeightRatioForHeight(860), MAX_BOARD_HEIGHT_RATIO)
  // 极矮容器不低于 20%
  assert.equal(maxBoardHeightRatioForHeight(180), MIN_BOARD_HEIGHT_RATIO)
  assert.equal(maxBoardHeightRatioForHeight(0), MAX_BOARD_HEIGHT_RATIO)

  // 展开 CoT 自动还原条件：放大态或自定义拖拽 > 45%
  assert.equal(shouldResetBoardOnCotExpand({ boardExpanded: true, boardHeightRatio: null }), true)
  assert.equal(shouldResetBoardOnCotExpand({ boardExpanded: false, boardHeightRatio: 50 }), true)
  assert.equal(shouldResetBoardOnCotExpand({ boardExpanded: false, boardHeightRatio: 45 }), false)
  assert.equal(shouldResetBoardOnCotExpand({ boardExpanded: false, boardHeightRatio: 33 }), false)
  assert.equal(shouldResetBoardOnCotExpand({ boardExpanded: false, boardHeightRatio: null }), false)

  const panelSrc = readFileSync(
    fileURLToPath(new URL('../src/components/sessions/TaskProgressPanel.vue', import.meta.url)),
    'utf8'
  )
  const boardViewSrc = readFileSync(
    fileURLToPath(new URL('../src/components/sessions/TaskBoardView.vue', import.meta.url)),
    'utf8'
  )
  const cardSrc = readFileSync(
    fileURLToPath(new URL('../src/components/sessions/TaskBoardCard.vue', import.meta.url)),
    'utf8'
  )

  // 移除双 Tab 与跳页按钮
  assert.equal(panelSrc.includes('wb-mode-tabs'), false)
  assert.equal(panelSrc.includes('update:mode'), false)
  assert.equal(panelSrc.includes('wb-detail-subbar'), false)
  assert.equal(cardSrc.includes('查看详情 →'), false)

  // 三段式统一布局、防裁切上限、CoT 展开联动与 P1 收口均已就位
  assert.equal(panelSrc.includes('wb-zone-board'), true)
  assert.equal(panelSrc.includes('wb-board-resizer'), true)
  assert.equal(panelSrc.includes('wb-zone-detail'), true)
  assert.equal(panelSrc.includes('wb-artifacts-dock'), true)
  assert.equal(panelSrc.includes('calc(100% - 156px)'), true)
  assert.equal(panelSrc.includes('maxBoardHeightRatioForHeight'), true)
  assert.equal(panelSrc.includes('shouldResetBoardOnCotExpand'), true)
  assert.equal(panelSrc.includes('handleToggleCot'), true)
  assert.equal(panelSrc.includes('min-height: 76px;'), true)
  assert.equal(panelSrc.includes('max-height: min(45%, 196px);'), true)
  assert.equal(panelSrc.includes('overflow-y: auto;'), true)
  assert.equal(panelSrc.includes('function startBoardResize(event) {\n  stopBoardResize()'), true)
  assert.equal(boardViewSrc.includes('v-if="tasks.length >= 2"'), true)
  assert.equal(boardViewSrc.includes('放大列表'), true)
  assert.equal(boardViewSrc.includes('toggle-expand'), true)
  assert.equal(cardSrc.includes('@dblclick.stop'), true)
})

test('fileBadge 将 xlsx 与 xls 细分为独立 Excel 绿色徽章', () => {
  assert.deepEqual(fileBadge({ fileName: '排查名单.xlsx' }), { text: 'Excel', cls: 'is-excel' })
  assert.deepEqual(fileBadge({ fileName: '汇总表.XLS' }), { text: 'Excel', cls: 'is-excel' })
  assert.deepEqual(fileBadge({ fileName: '指标.csv' }), { text: '数据', cls: 'is-data' })
  assert.deepEqual(fileBadge({ fileName: '报告.pdf' }), { text: 'PDF', cls: 'is-pdf' })
})

test('工作台与对话卡片移除冗余多行后台服务进度列表，保留运行态单行进度条', () => {
  const panelSrc = readFileSync(
    fileURLToPath(new URL('../src/components/sessions/TaskProgressPanel.vue', import.meta.url)),
    'utf8'
  )
  const taskCardSrc = readFileSync(
    fileURLToPath(new URL('../src/components/sessions/AgentTaskCard.vue', import.meta.url)),
    'utf8'
  )
  const stageComposableSrc = readFileSync(
    fileURLToPath(new URL('../src/composables/sessions/useTaskStagesAndCot.js', import.meta.url)),
    'utf8'
  )
  const cardComposableSrc = readFileSync(
    fileURLToPath(new URL('../src/composables/sessions/useAgentTaskCard.js', import.meta.url)),
    'utf8'
  )

  for (const src of [panelSrc, taskCardSrc, stageComposableSrc, cardComposableSrc]) {
    assert.equal(src.includes('asyncServiceEvents'), false)
    assert.equal(src.includes('extractAsyncServiceEvents'), false)
  }

  assert.equal(panelSrc.includes('wb-async-events'), false)
  assert.equal(panelSrc.includes('wb-async-event-item'), false)
  assert.equal(panelSrc.includes('wb-async-progress'), true)

  assert.equal(taskCardSrc.includes('trace-async-events'), false)
  assert.equal(taskCardSrc.includes('trace-async-event-row'), false)
  assert.equal(taskCardSrc.includes('card-running-progress'), true)
  assert.equal(taskCardSrc.includes('compact-async-progress'), true)
})

test('useTaskElapsedTimer 兼容 startedAt 回退与空格日期字符串解析', async () => {
  // 空格分隔日期字符串与标准 T 分隔 ISO 解析结果完全一致
  assert.equal(
    parseTaskTimeMs('2026-12-20 17:41:26'),
    new Date('2026-12-20T17:41:26').getTime()
  )
  assert.equal(
    parseTaskTimeMs('  2026-12-20 17:41:26  '),
    new Date('2026-12-20T17:41:26').getTime()
  )
  assert.equal(parseTaskTimeMs('2026-12-20T17:41:26Z'), Date.parse('2026-12-20T17:41:26Z'))
  assert.equal(parseTaskTimeMs('not-a-date'), null)
  assert.equal(parseTaskTimeMs(''), null)
  assert.equal(parseTaskTimeMs(null), null)

  const scope = effectScope()
  const task = ref({
    id: 'elapsed-1',
    status: 'succeeded',
    startedAt: '2026-12-20 17:41:26',
    createdAtStr: '2026-12-20 17:40:00',
    finishedAtStr: '2026-12-20 17:42:31'
  })
  const { elapsedDisplay } = scope.run(() =>
    useTaskElapsedTimer({ taskGetter: () => task.value })
  )

  // startedAt 优先于 createdAtStr：17:41:26 -> 17:42:31 = 65s
  assert.equal(elapsedDisplay.value, '01m05s')

  // startedAtStr 优先于 startedAt：17:42:00 -> 17:42:31 = 31s
  task.value = {
    id: 'elapsed-1',
    status: 'succeeded',
    startedAtStr: '2026-12-20 17:42:00',
    startedAt: '2026-12-20 17:41:26',
    finishedAt: '2026-12-20 17:42:31'
  }
  await nextTick()
  assert.equal(elapsedDisplay.value, '00m31s')

  // 排队态清空耗时
  task.value = {
    id: 'elapsed-1',
    status: 'queued',
    startedAt: '2026-12-20 17:41:26'
  }
  await nextTick()
  assert.equal(elapsedDisplay.value, '')

  scope.stop()
})
