import './helpers/register-mocks.mjs'
import test from 'node:test'
import assert from 'node:assert/strict'

const {
  WAITING_ASYNC_JOB_STATUS,
  isWaitingAsyncJob,
  isActiveTaskStatus,
  getAsyncJobStatusLabel,
  getTaskStatusLabel,
  parseAsyncJobProgress,
  formatAsyncServiceEvent
} = await import('../src/composables/sessions/asyncJobUtils.js')

const { extractAsyncServiceEvents } = await import(
  '../src/composables/sessions/sessionTaskUtils.js'
)

test('状态判断覆盖 waiting_async_job 活跃态', () => {
  assert.equal(isWaitingAsyncJob(WAITING_ASYNC_JOB_STATUS), true)
  assert.equal(isWaitingAsyncJob('running'), false)
  assert.equal(isActiveTaskStatus('waiting_async_job'), true)
  assert.equal(isActiveTaskStatus('running'), true)
  assert.equal(isActiveTaskStatus('queued'), true)
  assert.equal(isActiveTaskStatus('waiting_human'), true)
  assert.equal(isActiveTaskStatus('succeeded'), false)
  assert.equal(isActiveTaskStatus('failed'), false)
  assert.equal(isActiveTaskStatus('stopped'), false)
})

test('状态标签按工具名展示中文文案并安全兜底', () => {
  assert.equal(
    getAsyncJobStatusLabel({ tool_name: 'ExecuteCustomerScreening' }),
    '名单排查中'
  )
  assert.equal(getAsyncJobStatusLabel({ tool_name: 'OtherAsyncTool' }), '后台处理中')
  assert.equal(getAsyncJobStatusLabel(null), '后台处理中')

  const map = { running: '分析中', queued: '排队中', waiting_async_job: '后台处理中' }
  assert.equal(
    getTaskStatusLabel(
      {
        status: 'waiting_async_job',
        active_async_job: { tool_name: 'ExecuteCustomerScreening' }
      },
      map
    ),
    '名单排查中'
  )
  assert.equal(getTaskStatusLabel({ status: 'waiting_async_job' }, map), '后台处理中')
  assert.equal(getTaskStatusLabel({ status: 'queued' }, map, 3), '排队第 3 位')
})

test('parseAsyncJobProgress 正常解析对象与 JSON 字符串', () => {
  const fromObj = parseAsyncJobProgress({
    job_id: 'ajob_1',
    tool_name: 'ExecuteCustomerScreening',
    status: 'running',
    progress_json: {
      step: 'customer_match',
      completed: 3,
      total: 10,
      message: '正在排查第 3 批名单'
    }
  })
  assert.deepEqual(fromObj, {
    step: 'customer_match',
    message: '正在排查第 3 批名单',
    stageText: '正在排查第 3 批名单',
    completed: 3,
    total: 10,
    hasCount: true,
    countText: '3 / 10',
    percent: 30
  })

  const fromStr = parseAsyncJobProgress({
    progress_json: '{"step":"batch_scan","completed":12,"total":10}'
  })
  assert.equal(fromStr.stageText, 'batch_scan')
  assert.equal(fromStr.completed, 10)
  assert.equal(fromStr.total, 10)
  assert.equal(fromStr.countText, '10 / 10')
  assert.equal(fromStr.percent, 100)
})

test('parseAsyncJobProgress 对空值、异常值、非对象和 total<=0 安全降级', () => {
  assert.equal(parseAsyncJobProgress(null), null)
  assert.equal(parseAsyncJobProgress({}), null)
  assert.equal(parseAsyncJobProgress({ progress_json: null }), null)
  assert.equal(parseAsyncJobProgress({ progress_json: '' }), null)
  assert.equal(parseAsyncJobProgress({ progress_json: 'not-json' }), null)
  assert.equal(parseAsyncJobProgress({ progress_json: [1, 2, 3] }), null)
  assert.equal(parseAsyncJobProgress({ progress_json: 42 }), null)
  assert.equal(parseAsyncJobProgress({ progress_json: { total: 0, completed: 0 } }), null)
  assert.equal(parseAsyncJobProgress({ progress_json: { total: 0.5, completed: 0.2 } }), null)

  const fractionalTotalWithStage = parseAsyncJobProgress({
    progress_json: { step: 'prepare', total: 0.9, completed: 0.5, message: '初始化中' }
  })
  assert.equal(fractionalTotalWithStage.stageText, '初始化中')
  assert.equal(fractionalTotalWithStage.hasCount, false)
  assert.equal(fractionalTotalWithStage.countText, '')
  assert.equal(fractionalTotalWithStage.percent, null)

  const stageOnly = parseAsyncJobProgress({
    progress_json: { step: 'prepare', completed: 2, total: 0, message: '准备名单数据' }
  })
  assert.equal(stageOnly.stageText, '准备名单数据')
  assert.equal(stageOnly.hasCount, false)
  assert.equal(stageOnly.countText, '')
  assert.equal(stageOnly.percent, null)

  const negativeCompleted = parseAsyncJobProgress({
    progress_json: { completed: -5, total: 8 }
  })
  assert.equal(negativeCompleted.completed, 0)
  assert.equal(negativeCompleted.countText, '0 / 8')
  assert.equal(negativeCompleted.percent, 0)
})

test('ASYNC_SERVICE_* 事件格式化为可读中文文案', () => {
  const toolNameMap = { ExecuteCustomerScreening: '客户名单排查' }
  const dispatched = formatAsyncServiceEvent(
    {
      id: 'ev1',
      eventType: 'ASYNC_SERVICE_DISPATCHED',
      payloadJson: { job_id: 'ajob_1', tool_name: 'ExecuteCustomerScreening' },
      createdAtStr: '12:00:01'
    },
    toolNameMap
  )
  assert.equal(dispatched.title, '已派发后台服务')
  assert.equal(dispatched.detail, '已派发「客户名单排查」')

  const progress = formatAsyncServiceEvent(
    {
      id: 'ev2',
      eventType: 'ASYNC_SERVICE_PROGRESS',
      payloadJson: {
        job_id: 'ajob_1',
        tool_name: 'ExecuteCustomerScreening',
        step: 'scan',
        completed: 4,
        total: 10,
        message: '已完成前四批'
      }
    },
    toolNameMap
  )
  assert.equal(progress.title, '后台服务进度更新')
  assert.equal(progress.detail, '已完成前四批 · 进度 4 / 10')

  const completed = formatAsyncServiceEvent(
    {
      id: 'ev3',
      eventType: 'ASYNC_SERVICE_COMPLETED',
      payloadJson: { job_id: 'ajob_1', tool_name: 'ExecuteCustomerScreening' }
    },
    toolNameMap
  )
  assert.equal(completed.title, '后台服务已完成')
  assert.equal(completed.isCompleted, true)

  const failed = formatAsyncServiceEvent(
    {
      id: 'ev4',
      eventType: 'ASYNC_SERVICE_FAILED',
      payloadJson: {
        job_id: 'ajob_1',
        tool_name: 'ExecuteCustomerScreening',
        message: 'Async service lease expired'
      }
    },
    toolNameMap
  )
  assert.equal(failed.title, '后台服务执行失败')
  assert.equal(failed.detail, 'Async service lease expired')
  assert.equal(failed.isError, true)

  assert.equal(
    formatAsyncServiceEvent({ eventType: 'TEXT_BLOCK_DELTA', payloadJson: { text: 'hi' } }),
    null
  )

  const extracted = extractAsyncServiceEvents(
    {
      events: [
        { id: 't1', eventType: 'TEXT_BLOCK_DELTA', payloadJson: { text: 'hi' } },
        { id: 'a1', eventType: 'ASYNC_SERVICE_DISPATCHED', payloadJson: {} },
        { id: 'a2', eventType: 'ASYNC_SERVICE_PROGRESS', payloadJson: { completed: 1, total: 2 } }
      ]
    },
    toolNameMap,
    1
  )
  assert.equal(extracted.length, 1)
  assert.equal(extracted[0].id, 'a2')
})
