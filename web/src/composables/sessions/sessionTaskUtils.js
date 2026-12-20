import { formatAsyncServiceEvent } from './asyncJobUtils'

/**
 * 子任务阶段状态归一化与 CoT / 工具事件提取工具（纯函数，无响应式副作用）：
 * - 供右侧任务工作台与主对话流任务卡片共享，确保两端展示口径一致
 */

export function normalizeStageStatus(status) {
  if (status === 'completed' || status === 'success') {
    return 'succeeded'
  }
  return status
}

export function isNearBottom(el, threshold = 36) {
  if (!el) {
    return true
  }
  return el.scrollHeight - el.scrollTop - el.clientHeight <= threshold
}

export function extractCotTextBlocks(task) {
  const result = []
  const textBlocks = new Map()
  const outputTrimmed = (task?.outputText || '').trim()

  for (const event of task?.events ?? []) {
    if (!['THINKING_BLOCK_DELTA', 'TEXT_BLOCK_DELTA'].includes(event?.eventType)) {
      continue
    }
    const payload = event.payloadJson ?? {}
    const chunk = payload.text ?? ''
    if (!chunk) {
      continue
    }
    const key = `${event.eventType}:${event.runId}:${payload.reply_id}:${payload.block_id}`
    if (!textBlocks.has(key)) {
      const entry = {
        id: event.id || key,
        isThinking: event.eventType === 'THINKING_BLOCK_DELTA',
        text: chunk,
        time: event.createdAtStr || ''
      }
      textBlocks.set(key, entry)
      result.push(entry)
    } else {
      textBlocks.get(key).text += chunk
    }
  }

  return result.filter((item) => {
    const clean = item.text.trim()
    return clean.length >= 4 && (!outputTrimmed || clean !== outputTrimmed)
  })
}

export function extractActiveRunningTool(task, toolNameMap = {}) {
  if (task?.status !== 'running') {
    return ''
  }
  const states = new Map()
  for (const event of task?.events ?? []) {
    if (!['TOOL_CALL_START', 'TOOL_RESULT_END'].includes(event?.eventType)) {
      continue
    }
    const payload = event.payloadJson ?? {}
    const key = `${event.runId}:${payload.tool_call_id}`
    const name = toolNameMap[payload.tool_name] || payload.tool_name || ''
    if (event.eventType === 'TOOL_CALL_START' && name) {
      states.set(key, { name, running: true })
    } else if (event.eventType === 'TOOL_RESULT_END' && states.has(key)) {
      states.get(key).running = false
    }
  }
  for (const item of [...states.values()].reverse()) {
    if (item.running) {
      return item.name
    }
  }
  return ''
}

export function extractRecentToolActions(task, toolNameMap = {}, limit = 6) {
  const ordered = []
  const byKey = new Map()
  for (const event of task?.events ?? []) {
    if (!['TOOL_CALL_START', 'TOOL_RESULT_END'].includes(event?.eventType)) {
      continue
    }
    const payload = event.payloadJson ?? {}
    const key = `${event.runId}:${payload.tool_call_id}`
    const name = toolNameMap[payload.tool_name] || payload.tool_name || ''
    if (event.eventType === 'TOOL_CALL_START' && name) {
      if (!byKey.has(key)) {
        const entry = { id: event.id || key, name, running: true }
        byKey.set(key, entry)
        ordered.push(entry)
      } else {
        byKey.get(key).running = true
      }
    } else if (event.eventType === 'TOOL_RESULT_END' && byKey.has(key)) {
      byKey.get(key).running = false
    }
  }
  return limit > 0 ? ordered.slice(-limit) : ordered
}

export function extractAsyncServiceEvents(task, toolNameMap = {}, limit = 6) {
  const result = []
  for (const event of task?.events ?? []) {
    const entry = formatAsyncServiceEvent(event, toolNameMap)
    if (entry) {
      result.push(entry)
    }
  }
  return limit > 0 ? result.slice(-limit) : result
}

export function formatShortTime(tsStr) {
  if (!tsStr) {
    return ''
  }
  const match = String(tsStr).match(/\b(\d{2}:\d{2}:\d{2})\b/)
  return match ? match[1] : String(tsStr)
}

export function formatClockMinute(tsStr) {
  if (!tsStr) {
    return ''
  }
  const match = String(tsStr).match(/\b(\d{2}:\d{2})/)
  return match ? match[1] : String(tsStr)
}

/**
 * 剥离常见 Markdown 标记并压平为单行纯文本摘要（供折叠条预览使用）
 */
export function stripMarkdownForPreview(text, maxLength = 42) {
  if (!text || typeof text !== 'string') {
    return ''
  }
  let clean = text
    // 代码块替换为空格
    .replace(/```[\s\S]*?```/g, ' ')
    // 行内代码保留文字
    .replace(/`([^`]*)`/g, '$1')
    // 图片与链接保留可读文本
    .replace(/!\[([^\]]*)\]\([^)]*\)/g, '$1')
    .replace(/\[([^\]]+)\]\([^)]*\)/g, '$1')
    // 去掉标题/引用/列表前缀
    .replace(/^\s{0,3}(?:#{1,6}|>+|-|\*|\+|\d+\.)\s+/gm, '')
    // 去掉加粗/斜体/删除线标记
    .replace(/(\*\*|__|~~|\*|_)/g, '')
    // 压平换行与多余空白
    .replace(/\s+/g, ' ')
    .trim()

  if (!clean) {
    return ''
  }
  if (maxLength > 0 && clean.length > maxLength) {
    return `${clean.slice(0, maxLength).trim()}…`
  }
  return clean
}

/**
 * 提取「模型思考过程」折叠条的单行实时/历史摘要预览
 */
export function extractLatestCotPreview(
  cotBlocks = [],
  cotLiveStatusText = '',
  isRunning = false,
  maxLength = 42
) {
  if (isRunning && cotLiveStatusText) {
    return cotLiveStatusText
  }
  if (Array.isArray(cotBlocks) && cotBlocks.length > 0) {
    for (let i = cotBlocks.length - 1; i >= 0; i--) {
      const preview = stripMarkdownForPreview(cotBlocks[i]?.text, maxLength)
      if (preview) {
        return preview
      }
    }
  }
  if (isRunning) {
    return '模型正在思考分析中…'
  }
  return '点击按需查看模型推理过程'
}

export const BOARD_CATEGORY_PRIORITY = {
  waiting_human: 0,
  waiting_async_job: 1,
  running: 1,
  queued: 2,
  pending: 2,
  failed: 3,
  interrupted: 4,
  stopped: 4,
  cancelled: 4,
  succeeded: 5,
  completed: 5,
  success: 5
}

/**
 * 将后端任务状态归类到统一看板筛选分组：
 * - active：running / waiting_async_job / queued / pending
 * - waiting_human：waiting_human（仅当 count > 0 时条件展示 Tab）
 * - succeeded：succeeded / completed / success
 * - abnormal：failed / stopped / cancelled / interrupted
 */
export function getTaskBoardCategory(status) {
  if (['running', 'waiting_async_job', 'queued', 'pending'].includes(status)) {
    return 'active'
  }
  if (status === 'waiting_human') {
    return 'waiting_human'
  }
  if (['succeeded', 'completed', 'success'].includes(status)) {
    return 'succeeded'
  }
  return 'abnormal'
}

/**
 * 构建看板筛选 Tab 列表：
 * - 常驻 4 态：全部 / 进行中 / 已完成 / 异常中断
 * - 仅当 waitingHuman > 0 时动态插入「待确认」Tab
 */
export function buildTaskBoardTabs(tasks = [], counts = null) {
  const list = Array.isArray(tasks) ? tasks : []
  const computedCounts = {
    all: list.length,
    active: 0,
    waiting_human: 0,
    succeeded: 0,
    abnormal: 0,
    waitingAsyncJob: 0,
    queued: 0
  }
  for (const task of list) {
    const status = task?.status
    const category = getTaskBoardCategory(status)
    computedCounts[category] += 1
    if (status === 'waiting_async_job') {
      computedCounts.waitingAsyncJob += 1
    } else if (status === 'queued') {
      computedCounts.queued += 1
    }
  }
  const waitingHumanCount = counts?.waitingHuman ?? computedCounts.waiting_human

  const tabs = [
    { key: 'all', label: '全部', count: computedCounts.all },
    {
      key: 'active',
      label: '进行中',
      count: computedCounts.active,
      waitingAsyncJob: counts?.waitingAsyncJob ?? computedCounts.waitingAsyncJob,
      queued: counts?.queued ?? computedCounts.queued
    }
  ]
  if (waitingHumanCount > 0) {
    tabs.push({
      key: 'waiting_human',
      label: '待确认',
      count: waitingHumanCount,
      alert: true
    })
  }
  tabs.push(
    { key: 'succeeded', label: '已完成', count: computedCounts.succeeded },
    { key: 'abnormal', label: '异常中断', count: computedCounts.abnormal }
  )
  return tabs
}

function parseTaskTimestamp(task) {
  const raw =
    task?.updatedAtStr ||
    task?.finishedAtStr ||
    task?.startedAtStr ||
    task?.createdAtStr ||
    task?.updatedAt ||
    task?.finishedAt ||
    task?.createdAt
  if (!raw) {
    return 0
  }
  const normalized =
    typeof raw === 'string' && raw.includes(' ') && !raw.includes('T')
      ? raw.replace(' ', 'T')
      : raw
  const ts = new Date(normalized).getTime()
  return Number.isNaN(ts) ? 0 : ts
}

/**
 * 看板任务排序：
 * - priority：待确认 > 进行中(运行/异步排查) > 排队 > 失败 > 停止/取消 > 已完成，同组按最近时间倒序
 * - dispatch：按原始派发顺序（稳定升序）
 */
export function sortBoardTasks(tasks = [], sortMode = 'priority') {
  const list = Array.isArray(tasks) ? tasks : []
  if (sortMode === 'dispatch') {
    return [...list]
  }
  return list
    .map((task, idx) => ({ task, idx }))
    .sort((a, b) => {
      const pa = BOARD_CATEGORY_PRIORITY[a.task?.status] ?? 4
      const pb = BOARD_CATEGORY_PRIORITY[b.task?.status] ?? 4
      if (pa !== pb) {
        return pa - pb
      }
      const ta = parseTaskTimestamp(a.task)
      const tb = parseTaskTimestamp(b.task)
      if (ta !== tb) {
        return tb - ta
      }
      return b.idx - a.idx
    })
    .map((entry) => entry.task)
}

/**
 * 按看板筛选 Tab 过滤任务列表
 */
export function filterBoardTasks(tasks = [], filterKey = 'all') {
  const list = Array.isArray(tasks) ? tasks : []
  if (!filterKey || filterKey === 'all') {
    return list
  }
  return list.filter((task) => getTaskBoardCategory(task?.status) === filterKey)
}
