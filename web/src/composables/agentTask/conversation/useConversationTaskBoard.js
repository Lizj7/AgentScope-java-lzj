import { computed, nextTick, onScopeDispose, ref } from 'vue'
import { ElMessage } from 'element-plus'
import {
  listConversationTasks,
  cancelConversationTask,
  listConversationWorkspaceFiles
} from '@/apis/agent'
import { extractMessageTasks } from './useMessageDisplay'
import { WAITING_ASYNC_JOB_STATUS } from '../../sessions/asyncJobUtils'

/**
 * 多子任务看板、右侧工作台切换与消息反向定位（单一职责）：
 * - 维护 taskBoard、workspaceFiles、任务汇总计数与当前选中子任务
 * - 提供工作台展开/折叠、子任务取消/停止及点击工作台标签定位对应提问卡片
 */
export function useConversationTaskBoard({ conversation, messageList, onAfterCancel }) {
  const taskBoard = ref(null)
  const workspaceFiles = ref([])
  const selectedTaskId = ref('')
  const panelCollapsed = ref(false)
  const highlightedMessageId = ref('')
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
      running: 0,
      queued: 0,
      waitingHuman: 0,
      waitingAsyncJob: 0,
      succeeded: 0,
      failed: 0
    }
    for (const t of tasks.value) {
      if (t.status === 'running') {
        counts.running++
      } else if (t.status === WAITING_ASYNC_JOB_STATUS) {
        counts.running++
        counts.waitingAsyncJob++
      } else if (t.status === 'queued') {
        counts.queued++
      } else if (t.status === 'waiting_human') {
        counts.waitingHuman++
      } else if (t.status === 'succeeded') {
        counts.succeeded++
      } else if (t.status === 'failed') {
        counts.failed++
      }
    }
    return counts
  })

  const activeTask = computed(() => {
    if (selectedTaskId.value) {
      const selected = tasks.value.find((task) => task.id === selectedTaskId.value)
      if (selected) {
        return selected
      }
    }
    return tasks.value.length > 0 ? tasks.value[tasks.value.length - 1] : undefined
  })

  function selectTask(task) {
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

  async function selectTaskFromWorkbench(task) {
    if (!task?.id) {
      return
    }
    selectTask(task)
    const targetMsg = findPromptMessageForTask(task.id)
    if (!targetMsg?.id) {
      return
    }
    await nextTick()
    const container = messageList.value
    const escapedId =
      typeof CSS !== 'undefined' && typeof CSS.escape === 'function'
        ? CSS.escape(String(targetMsg.id))
        : String(targetMsg.id).replace(/"/g, '\\"')
    const targetEl = container?.querySelector(`[data-message-id="${escapedId}"]`)
    if (targetEl) {
      targetEl.scrollIntoView({ behavior: 'smooth', block: 'start' })
      highlightedMessageId.value = ''
      await nextTick()
      highlightedMessageId.value = targetMsg.id
      window.clearTimeout(highlightTimer)
      highlightTimer = window.setTimeout(() => {
        if (highlightedMessageId.value === targetMsg.id) {
          highlightedMessageId.value = ''
        }
      }, 2200)
    }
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

  function resetTaskBoard() {
    selectedTaskId.value = ''
    taskBoard.value = null
    workspaceFiles.value = []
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
    taskMetaMap,
    tasks,
    boardCounts,
    activeTask,
    selectTask,
    selectTaskFromWorkbench,
    refreshTaskBoard,
    handleCancelTask,
    resetTaskBoard
  }
}
