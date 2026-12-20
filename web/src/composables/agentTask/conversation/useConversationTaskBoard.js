import { computed, nextTick, onScopeDispose, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import {
  listConversationTasks,
  cancelConversationTask,
  listConversationWorkspaceFiles
} from '@/apis/agent'
import { sessionsRetryApi } from '@/apis/sessionsView'
import { extractMessageTasks } from './useMessageDisplay'
import { WAITING_ASYNC_JOB_STATUS } from '../../sessions/asyncJobUtils'

export const DEFAULT_BOARD_HEIGHT_RATIO = 33
export const EXPANDED_BOARD_HEIGHT_RATIO = 70
export const MIN_BOARD_HEIGHT_RATIO = 20
export const MAX_BOARD_HEIGHT_RATIO = 78
export const MIN_DETAIL_ZONE_HEIGHT_PX = 156
export const COT_AUTO_RESET_BOARD_THRESHOLD = 45

export function clampBoardHeightRatio(value) {
  const num = Number(value)
  if (!Number.isFinite(num)) {
    return DEFAULT_BOARD_HEIGHT_RATIO
  }
  return Math.min(MAX_BOARD_HEIGHT_RATIO, Math.max(MIN_BOARD_HEIGHT_RATIO, Math.round(num * 10) / 10))
}

export function maxBoardHeightRatioForHeight(containerHeight) {
  const height = Number(containerHeight)
  if (!Number.isFinite(height) || height <= 0) {
    return MAX_BOARD_HEIGHT_RATIO
  }
  const byHeight = ((height - MIN_DETAIL_ZONE_HEIGHT_PX) / height) * 100
  return Math.max(
    MIN_BOARD_HEIGHT_RATIO,
    Math.min(MAX_BOARD_HEIGHT_RATIO, Math.floor(byHeight * 10) / 10)
  )
}

export function shouldResetBoardOnCotExpand({ boardExpanded, boardHeightRatio }) {
  return Boolean(
    boardExpanded || (boardHeightRatio !== null && boardHeightRatio > COT_AUTO_RESET_BOARD_THRESHOLD)
  )
}

/**
 * 多子任务看板、单页三段式工作台与消息反向定位（单一职责）：
 * - 维护 taskBoard、workspaceFiles、任务汇总计数与当前选中子任务
 * - 管理看板区放大/还原、拖拽高度比例、状态筛选与宽屏展开模式
 * - 提供子任务取消/停止、失败重试、人工确认定位及点击工作台卡片定位对应提问
 */
export function useConversationTaskBoard({ conversation, messageList, onAfterCancel }) {
  const taskBoard = ref(null)
  const workspaceFiles = ref([])
  const selectedTaskId = ref('')
  const panelCollapsed = ref(false)
  const highlightedMessageId = ref('')
  const boardFilter = ref('all')
  const boardExpanded = ref(false)
  const boardHeightRatio = ref(null)
  const workbenchExpandedWide = ref(false)
  const retryingTaskId = ref('')
  let highlightTimer = null

  const taskMetaMap = computed(() => {
    const map = {}
    for (const item of taskBoard.value?.tasks ?? []) {
      map[item.sessionId] = {
        queuePosition: item.queuePosition || 0,
        agentName: item.agentName || '',
        artifacts: item.artifacts || [],
        activeAsyncJob: item.active_async_job ?? item.detail?.active_async_job ?? null
      }
    }
    return map
  })

  const tasks = computed(() => {
    const seen = new Map()
    const boardJobMap = new Map()
    for (const item of taskBoard.value?.tasks ?? []) {
      if (item?.sessionId) {
        const job = item.active_async_job ?? item.detail?.active_async_job ?? null
        if (job) {
          boardJobMap.set(item.sessionId, job)
        }
      }
    }
    for (const message of conversation.value?.messages ?? []) {
      for (const t of extractMessageTasks(message)) {
        if (t?.id) {
          const boardJob = boardJobMap.get(t.id)
          if (t.status === WAITING_ASYNC_JOB_STATUS && boardJob) {
            seen.set(t.id, { ...t, active_async_job: boardJob })
          } else {
            seen.set(t.id, t)
          }
        }
      }
    }
    for (const item of taskBoard.value?.tasks ?? []) {
      if (item?.sessionId && !seen.has(item.sessionId) && item.detail) {
        const job = item.active_async_job ?? item.detail?.active_async_job ?? null
        seen.set(
          item.sessionId,
          job && item.detail.status === WAITING_ASYNC_JOB_STATUS
            ? { ...item.detail, active_async_job: job }
            : item.detail
        )
      }
    }
    return [...seen.values()]
  })

  const boardCounts = computed(() => {
    const counts = {
      total: tasks.value.length,
      active: 0,
      running: 0,
      queued: 0,
      waitingHuman: 0,
      waitingAsyncJob: 0,
      succeeded: 0,
      failed: 0,
      abnormal: 0
    }
    for (const t of tasks.value) {
      if (t.status === 'running') {
        counts.running++
        counts.active++
      } else if (t.status === WAITING_ASYNC_JOB_STATUS) {
        counts.running++
        counts.active++
        counts.waitingAsyncJob++
      } else if (t.status === 'queued' || t.status === 'pending') {
        counts.queued++
        counts.active++
      } else if (t.status === 'waiting_human') {
        counts.waitingHuman++
      } else if (['succeeded', 'completed', 'success'].includes(t.status)) {
        counts.succeeded++
      } else if (t.status === 'failed') {
        counts.failed++
        counts.abnormal++
      } else {
        counts.abnormal++
      }
    }
    return counts
  })

  // 当「待确认」动态 Tab 消失时自动回退至「全部」，避免停留在空筛选项
  watch(
    () => boardCounts.value.waitingHuman,
    (count) => {
      if (count === 0 && boardFilter.value === 'waiting_human') {
        boardFilter.value = 'all'
      }
    }
  )

  const activeTask = computed(() => {
    if (selectedTaskId.value) {
      const selected = tasks.value.find((task) => task.id === selectedTaskId.value)
      if (selected) {
        return selected
      }
    }
    return tasks.value.length > 0 ? tasks.value[tasks.value.length - 1] : undefined
  })

  function setBoardFilter(filterKey) {
    boardFilter.value = filterKey || 'all'
  }

  function setBoardExpanded(expanded) {
    const next = Boolean(expanded)
    boardExpanded.value = next
    boardHeightRatio.value = next ? EXPANDED_BOARD_HEIGHT_RATIO : null
  }

  function toggleBoardExpanded() {
    setBoardExpanded(!boardExpanded.value)
  }

  function setBoardHeightRatio(ratio) {
    const clamped = clampBoardHeightRatio(ratio)
    boardHeightRatio.value = clamped
    boardExpanded.value = clamped >= 55
  }

  function resetBoardHeight() {
    boardExpanded.value = false
    boardHeightRatio.value = null
  }

  function openBoardWithFilter(filterKey = 'all') {
    const nextFilter =
      filterKey === 'waiting_human' && boardCounts.value.waitingHuman <= 0
        ? 'all'
        : filterKey || 'all'
    boardFilter.value = nextFilter
    panelCollapsed.value = false
  }

  function toggleWorkbenchWide() {
    panelCollapsed.value = false
    workbenchExpandedWide.value = !workbenchExpandedWide.value
  }

  function selectTask(task) {
    if (!task?.id) {
      return
    }
    selectedTaskId.value = task.id
    panelCollapsed.value = false
  }

  function findPromptMessageForTask(taskId) {
    const messages = conversation.value?.messages ?? []
    if (!taskId || !messages.length) {
      return null
    }
    const ownerIndex = messages.findIndex((msg) =>
      extractMessageTasks(msg).some((t) => t?.id === taskId)
    )
    if (ownerIndex < 0) {
      return null
    }
    const ownerMsg = messages[ownerIndex]
    if (ownerMsg.role === 'user') {
      return ownerMsg
    }
    if (ownerMsg.requestId) {
      const byReq = messages.find(
        (msg) => msg.role === 'user' && msg.requestId === ownerMsg.requestId
      )
      if (byReq) {
        return byReq
      }
    }
    for (let i = ownerIndex - 1; i >= 0; i--) {
      if (messages[i]?.role === 'user') {
        return messages[i]
      }
    }
    return ownerMsg
  }

  async function highlightMessageById(messageId) {
    if (!messageId) {
      return
    }
    await nextTick()
    const container = messageList.value
    const escapedId =
      typeof CSS !== 'undefined' && typeof CSS.escape === 'function'
        ? CSS.escape(String(messageId))
        : String(messageId).replace(/"/g, '\\"')
    const targetEl = container?.querySelector(`[data-message-id="${escapedId}"]`)
    if (targetEl) {
      targetEl.scrollIntoView({ behavior: 'smooth', block: 'start' })
      highlightedMessageId.value = ''
      await nextTick()
      highlightedMessageId.value = messageId
      window.clearTimeout(highlightTimer)
      highlightTimer = window.setTimeout(() => {
        if (highlightedMessageId.value === messageId) {
          highlightedMessageId.value = ''
        }
      }, 2200)
    }
  }

  async function selectTaskFromWorkbench(task) {
    if (!task?.id) {
      return
    }
    selectTask(task)
    const targetMsg = findPromptMessageForTask(task.id)
    await highlightMessageById(targetMsg?.id)
  }

  async function focusHumanReview(task) {
    if (!task?.id) {
      return
    }
    // 宽屏模式下先还原分屏，确保用户能看到左侧对话流中的人工确认表单
    if (workbenchExpandedWide.value) {
      workbenchExpandedWide.value = false
    }
    selectedTaskId.value = task.id
    panelCollapsed.value = false
    await nextTick()
    const container = messageList.value
    const escapedTaskId =
      typeof CSS !== 'undefined' && typeof CSS.escape === 'function'
        ? CSS.escape(String(task.id))
        : String(task.id).replace(/"/g, '\\"')
    const reviewEl =
      container?.querySelector(`[data-task-id="${escapedTaskId}"] .human-review`) ||
      container?.querySelector(`[data-task-id="${escapedTaskId}"]`)
    if (reviewEl) {
      reviewEl.scrollIntoView({ behavior: 'smooth', block: 'center' })
      const ownerMsg = (conversation.value?.messages ?? []).find((msg) =>
        extractMessageTasks(msg).some((t) => t?.id === task.id)
      )
      if (ownerMsg?.id) {
        highlightedMessageId.value = ''
        await nextTick()
        highlightedMessageId.value = ownerMsg.id
        window.clearTimeout(highlightTimer)
        highlightTimer = window.setTimeout(() => {
          if (highlightedMessageId.value === ownerMsg.id) {
            highlightedMessageId.value = ''
          }
        }, 2200)
      }
      return
    }
    const targetMsg = findPromptMessageForTask(task.id)
    await highlightMessageById(targetMsg?.id)
  }

  async function refreshTaskBoard(id = conversation.value?.id) {
    if (!id) {
      taskBoard.value = null
      workspaceFiles.value = []
      return
    }
    try {
      const [boardRes, filesRes] = await Promise.allSettled([
        listConversationTasks(id),
        listConversationWorkspaceFiles(id)
      ])
      if (conversation.value?.id !== id) {
        return
      }
      if (boardRes.status === 'fulfilled' && boardRes.value) {
        taskBoard.value = boardRes.value
      }
      if (filesRes.status === 'fulfilled' && Array.isArray(filesRes.value?.result)) {
        workspaceFiles.value = filesRes.value?.result
      }
    } catch (e) {
      // 看板轮询偶发失败静默忽略
    }
  }

  async function handleCancelTask(task) {
    const id = conversation.value?.id
    if (!id || !task?.id) {
      return
    }
    try {
      const updatedBoard = await cancelConversationTask(id, task.id)
      taskBoard.value = updatedBoard
      let cancelMessage = '已停止运行中的子任务'
      if (task.status === 'queued') {
        cancelMessage = '已取消排队任务'
      } else if (task.status === WAITING_ASYNC_JOB_STATUS) {
        cancelMessage = '已停止后台处理中的子任务'
      }
      ElMessage.success(cancelMessage)
      if (onAfterCancel) {
        await onAfterCancel()
      }
    } catch (reason) {
      ElMessage.error(reason?.message || '取消任务失败')
    }
  }

  async function handleRetryTask(task) {
    if (!task?.id || retryingTaskId.value) {
      return
    }
    retryingTaskId.value = task.id
    try {
      await sessionsRetryApi(task.id)
      ElMessage.success('已提交子任务重试')
      await refreshTaskBoard()
      if (onAfterCancel) {
        await onAfterCancel()
      }
    } catch (reason) {
      ElMessage.error(reason?.message || '重试任务失败')
    } finally {
      retryingTaskId.value = ''
    }
  }

  function resetTaskBoard() {
    selectedTaskId.value = ''
    taskBoard.value = null
    workspaceFiles.value = []
    boardFilter.value = 'all'
    boardExpanded.value = false
    boardHeightRatio.value = null
    workbenchExpandedWide.value = false
    retryingTaskId.value = ''
  }

  onScopeDispose(() => {
    window.clearTimeout(highlightTimer)
  })

  return {
    taskBoard,
    workspaceFiles,
    selectedTaskId,
    panelCollapsed,
    highlightedMessageId,
    boardFilter,
    boardExpanded,
    boardHeightRatio,
    workbenchExpandedWide,
    retryingTaskId,
    taskMetaMap,
    tasks,
    boardCounts,
    activeTask,
    setBoardFilter,
    setBoardExpanded,
    toggleBoardExpanded,
    setBoardHeightRatio,
    resetBoardHeight,
    openBoardWithFilter,
    toggleWorkbenchWide,
    selectTask,
    selectTaskFromWorkbench,
    focusHumanReview,
    refreshTaskBoard,
    handleCancelTask,
    handleRetryTask,
    resetTaskBoard
  }
}
