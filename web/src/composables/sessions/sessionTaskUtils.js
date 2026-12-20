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
