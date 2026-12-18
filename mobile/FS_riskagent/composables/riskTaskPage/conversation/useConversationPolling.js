import { computed, watch, onUnmounted } from 'vue';
import { agentConversationById } from '@/pages/FS_riskagent/apis/agent';
import { extractMessageTasks } from '@/pages/FS_riskagent/composables/riskTaskPage/taskDisplay/useTaskDisplay';

/**
 * 会话与后台子任务轮询调度（单一职责）：
 * - 判断当前是否需要静默轮询（主智能体生成中 / 子任务 running 或 queued）
 * - 维护 generation 代际号与 AbortController，防止旧响应覆盖新状态
 * - 在轮询从活跃转为结束时通知外部执行终态补拉
 */
export function useConversationPolling({
  conversation,
  route,
  taskBoard,
  error,
  onApply,
  onRefreshTaskBoard,
  onPollingEnded,
  onStopExtra,
}) {
  let timer = null;
  let controller = null;
  let generation = 0;

  function needsPolling(value) {
    if (value?.status === 'running') {
      return true;
    }
    if (
      (value?.messages ?? []).some((msg) =>
        extractMessageTasks(msg).some((t) => ['running', 'queued'].includes(t?.status))
      )
    ) {
      return true;
    }
    if (
      (taskBoard.value?.runningCount || 0) > 0 ||
      (taskBoard.value?.queuedCount || 0) > 0
    ) {
      return true;
    }
    return false;
  }

  const shouldPoll = computed(() => {
    return Boolean(conversation.value?.id) && needsPolling(conversation.value);
  });

  function getGeneration() {
    return generation;
  }

  function stopPolling() {
    generation += 1;
    window.clearTimeout(timer);
    timer = null;
    controller?.abort();
    onStopExtra?.();
  }

  function schedule() {
    window.clearTimeout(timer);
    if (shouldPoll.value) {
      const current = generation;
      timer = window.setTimeout(() => void refresh(current), 2000);
    }
  }

  async function refresh(current = generation) {
    const id = conversation.value?.id || route.query.conversation;
    if (!id) {
      return;
    }
    controller?.abort();
    const requestController = new AbortController();
    controller = requestController;
    try {
      const value = await agentConversationById({ id, showLoading: false });
      if (current !== generation || (conversation.value?.id && conversation.value.id !== id)) {
        return;
      }
      onApply?.(value);
      void onRefreshTaskBoard?.(id);
      schedule();
    } catch (reason) {
      if (requestController.signal.aborted || current !== generation) {
        return;
      }
      if (error) {
        error.value = reason?.message || String(reason);
      }
      timer = window.setTimeout(() => void refresh(current), 3000);
    }
  }

  watch(shouldPoll, (next, prev) => {
    if (prev && !next && conversation.value?.id) {
      onPollingEnded?.(conversation.value.id, getGeneration);
    }
  });

  onUnmounted(() => {
    stopPolling();
  });

  return {
    shouldPoll,
    getGeneration,
    schedule,
    refresh,
    stopPolling,
  };
}
