import { computed, onScopeDispose, watch } from 'vue'
import { agentConversationById, listConversationWorkspaceFiles } from '@/apis/agent'
import { extractMessageTasks } from './useMessageDisplay'
import { POLLING_TASK_STATUSES } from '../../sessions/asyncJobUtils'

/**
 * PC 端会话与后台子任务轮询调度（单一职责）：
 * - 判断是否需要轮询并按 1.5s 周期拉取会话与看板
 * - 维护 generation 代际号与 AbortController 防止并发覆盖
 * - 在终态切换后延迟 1.5s 兜底补拉工作区产物清单
 */
export function useConversationPolling({
  conversation,
  workspaceFiles,
  error,
  onApply,
  onRefreshTaskBoard,
  onStopExtra
}) {
  let timer = null
  let archiveFollowUpTimer = null
  let controller = null
  let generation = 0

  function needsPolling(value) {
    if (value?.status === 'running') {
      return true
    }
    if ((value?.waiting_async_job_count || 0) > 0) {
      return true
    }
    return (value?.messages ?? []).some((msg) =>
      extractMessageTasks(msg).some((t) => POLLING_TASK_STATUSES.includes(t?.status))
    )
  }

  const shouldPoll = computed(() =>
    Boolean(conversation.value && needsPolling(conversation.value))
  )

  function getGeneration() {
    return generation
  }

  function stopPolling() {
    generation += 1
    window.clearTimeout(timer)
    window.clearTimeout(archiveFollowUpTimer)
    controller?.abort()
    if (onStopExtra) {
      onStopExtra()
    }
  }

  async function refresh(current = generation) {
    const id = conversation.value?.id
    if (!id) {
      return
    }
    controller?.abort()
    const requestController = new AbortController()
    controller = requestController
    try {
      const value = await agentConversationById({
        id,
        signal: requestController.signal
      })
      if (current !== generation || conversation.value?.id !== id) {
        return
      }
      if (onApply) {
        onApply(value)
      }
      if (onRefreshTaskBoard) {
        onRefreshTaskBoard(id)
      }
      window.clearTimeout(timer)
      if (shouldPoll.value) {
        timer = window.setTimeout(() => {
          refresh(current)
        }, 1500)
      }
    } catch (reason) {
      if (requestController.signal.aborted || current !== generation) {
        return
      }
      if (error) {
        error.value = reason?.message || String(reason)
      }
      timer = window.setTimeout(() => {
        refresh(current)
      }, 3000)
    }
  }

  function schedule() {
    window.clearTimeout(timer)
    if (shouldPoll.value) {
      const current = generation
      timer = window.setTimeout(() => {
        refresh(current)
      }, 1500)
    }
  }

  // 终态补拉兜底：防止归档与终态落库的边界窗口漏掉 PDF 等衍生产物
  watch(shouldPoll, (next, prev) => {
    window.clearTimeout(archiveFollowUpTimer)
    if (prev && !next && conversation.value?.id) {
      const id = conversation.value.id
      const current = generation
      archiveFollowUpTimer = window.setTimeout(async () => {
        if (current !== generation || conversation.value?.id !== id) {
          return
        }
        try {
          const files = await listConversationWorkspaceFiles(id)
          if (
            current === generation &&
            conversation.value?.id === id &&
            Array.isArray(files.result)
          ) {
            workspaceFiles.value = files.result
          }
        } catch (e) {
          // 兜底补拉失败静默忽略
        }
      }, 1500)
    }
  })

  onScopeDispose(() => {
    stopPolling()
  })

  return {
    shouldPoll,
    getGeneration,
    schedule,
    refresh,
    stopPolling
  }
}
