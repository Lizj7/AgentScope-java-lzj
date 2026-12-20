/**
 * 异步外部服务作业（waiting_async_job）纯函数工具集（无响应式副作用）：
 * - 对齐后端 SessionViews.AsyncServiceJobView（job_id / tool_name / status / progress_json）
 * - 对齐后端 AsyncServiceJobService 事件类型与 payload 结构
 */

export const WAITING_ASYNC_JOB_STATUS = 'waiting_async_job'

export const POLLING_TASK_STATUSES = ['running', 'queued', WAITING_ASYNC_JOB_STATUS]

export const ACTIVE_TASK_STATUSES = ['queued', 'running', WAITING_ASYNC_JOB_STATUS, 'waiting_human']

export const ASYNC_TOOL_LABELS = {
  ExecuteCustomerScreening: '名单排查中'
}

export const ASYNC_EVENT_LABELS = {
  ASYNC_SERVICE_DISPATCHED: '已派发后台服务',
  ASYNC_SERVICE_PROGRESS: '后台服务进度更新',
  ASYNC_SERVICE_COMPLETED: '后台服务已完成',
  ASYNC_SERVICE_FAILED: '后台服务执行失败'
}

export function isWaitingAsyncJob(status) {
  return status === WAITING_ASYNC_JOB_STATUS
}

export function isActiveTaskStatus(status) {
  return ACTIVE_TASK_STATUSES.includes(status)
}

export function getAsyncJobStatusLabel(activeAsyncJob) {
  const toolName =
    typeof activeAsyncJob?.tool_name === 'string' ? activeAsyncJob.tool_name.trim() : ''
  return ASYNC_TOOL_LABELS[toolName] || '后台处理中'
}

export function getTaskStatusLabel(
  taskOrStatus,
  statusLabelMap,
  queuePosition = 0,
  fallbackJob = null
) {
  const isTaskObj = Boolean(taskOrStatus && typeof taskOrStatus === 'object')
  const status = isTaskObj ? taskOrStatus.status || 'running' : taskOrStatus || 'running'
  if (status === 'queued' && queuePosition > 0) {
    return `排队第 ${queuePosition} 位`
  }
  if (status === WAITING_ASYNC_JOB_STATUS) {
    const job = fallbackJob ?? (isTaskObj ? taskOrStatus.active_async_job : null)
    return getAsyncJobStatusLabel(job)
  }
  return statusLabelMap?.[status] || status
}

/**
 * 安全解析 active_async_job.progress_json（兼容对象或 JSON 字符串）。
 * 当为空、非法 JSON、非普通对象或 total <= 0 时安全降级不抛错。
 */
export function parseAsyncJobProgress(activeAsyncJob) {
  const raw = activeAsyncJob?.progress_json
  if (!raw) {
    return null
  }
  let parsed = raw
  if (typeof raw === 'string') {
    const trimmed = raw.trim()
    if (!trimmed) {
      return null
    }
    try {
      parsed = JSON.parse(trimmed)
    } catch {
      return null
    }
  }
  if (!parsed || typeof parsed !== 'object' || Array.isArray(parsed)) {
    return null
  }

  const rawCompleted = Number(parsed.completed)
  const rawTotal = Number(parsed.total)
  const flooredTotal = Number.isFinite(rawTotal) ? Math.floor(rawTotal) : 0
  const hasCount = flooredTotal > 0
  const hasValidCompleted = Number.isFinite(rawCompleted) && rawCompleted >= 0

  const total = hasCount ? flooredTotal : 0
  const completed =
    hasCount && hasValidCompleted ? Math.min(Math.floor(rawCompleted), total) : 0
  const percent = hasCount ? Math.round((completed / total) * 100) : null

  const step = typeof parsed.step === 'string' ? parsed.step.trim() : ''
  const message = typeof parsed.message === 'string' ? parsed.message.trim() : ''
  const stageText = message || step
  const countText = hasCount ? `${completed} / ${total}` : ''

  if (!stageText && !countText) {
    return null
  }

  return {
    step,
    message,
    stageText,
    completed,
    total,
    hasCount,
    countText,
    percent
  }
}

/**
 * 将后端 ASYNC_SERVICE_* 事件转为可读中文摘要。
 */
export function formatAsyncServiceEvent(event, toolNameMap = {}) {
  const eventType = event?.eventType
  const title = ASYNC_EVENT_LABELS[eventType]
  if (!title) {
    return null
  }
  const rawPayload = event?.payloadJson
  const payload =
    rawPayload && typeof rawPayload === 'object' && !Array.isArray(rawPayload)
      ? rawPayload
      : {}
  const toolName = typeof payload.tool_name === 'string' ? payload.tool_name.trim() : ''
  const toolLabel = toolName ? toolNameMap[toolName] || toolName : ''

  let detail = ''
  if (eventType === 'ASYNC_SERVICE_DISPATCHED') {
    const prefix = payload.retry ? '已重新派发' : '已派发'
    detail = toolLabel ? `${prefix}「${toolLabel}」` : `${prefix}异步任务，等待后台执行`
  } else if (eventType === 'ASYNC_SERVICE_PROGRESS') {
    const progress = parseAsyncJobProgress({ progress_json: payload })
    if (progress) {
      const parts = []
      if (progress.stageText) {
        parts.push(progress.stageText)
      }
      if (progress.countText) {
        parts.push(`进度 ${progress.countText}`)
      }
      detail = parts.join(' · ')
    } else {
      detail = toolLabel ? `${toolLabel} 后台处理中` : '后台服务处理中'
    }
  } else if (eventType === 'ASYNC_SERVICE_COMPLETED') {
    detail = toolLabel
      ? `「${toolLabel}」已返回结果，正在恢复分析`
      : '外部服务已返回结果，正在恢复分析'
  } else if (eventType === 'ASYNC_SERVICE_FAILED') {
    const msg = typeof payload.message === 'string' ? payload.message.trim() : ''
    detail = msg || (toolLabel ? `「${toolLabel}」执行失败` : '外部服务执行失败')
  }

  return {
    id: event?.id || `${eventType}-${event?.sequenceNo ?? ''}`,
    eventType,
    title,
    detail,
    toolName: toolLabel,
    isError: eventType === 'ASYNC_SERVICE_FAILED',
    isCompleted: eventType === 'ASYNC_SERVICE_COMPLETED',
    time: event?.createdAtStr || ''
  }
}
