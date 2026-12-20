import { ref, computed, onUnmounted } from 'vue';
import {
  listConversationTasks,
  listConversationWorkspaceFiles,
} from '@/pages/FS_riskagent/apis/agent';
import { extractMessageTasks } from '@/pages/FS_riskagent/composables/riskTaskPage/taskDisplay/useTaskDisplay';
import { WAITING_ASYNC_JOB_STATUS, SUCCESS_TASK_STATUSES } from '@/pages/FS_riskagent/utils/asyncJobUtils';

/**
 * 子任务看板与工作区产物清单管理（单一职责）：
 * - 维护 taskBoard 与 workspaceFiles
 * - 聚合会话消息与看板中的全部子任务（按 id 去重）及状态计数
 * - 提供终态延迟补拉工作区产物能力，避免归档与终态落库时间差
 */
export function useTaskBoard({ conversation, route }) {
  const taskBoard = ref(null);
  const workspaceFiles = ref([]);
  let archiveFollowUpTimer = null;

  // 子任务元数据映射（排队位次、智能体名称、归档产物、异步任务进度）
  const taskMetaMap = computed(() => {
    const map = {};
    for (const item of taskBoard.value?.tasks ?? []) {
      map[item.sessionId] = {
        queuePosition: item.queuePosition || 0,
        agentName: item.agentName || '',
        artifacts: item.artifacts || [],
        activeAsyncJob: item.active_async_job ?? item.detail?.active_async_job ?? null,
      };
    }
    return map;
  });

  // 聚合会话消息与看板中的全部子任务（按 id 去重，合并 active_async_job）
  const tasks = computed(() => {
    const seen = new Map();
    const boardJobMap = new Map();
    for (const item of taskBoard.value?.tasks ?? []) {
      if (item?.sessionId) {
        const job = item.active_async_job ?? item.detail?.active_async_job ?? null;
        if (job) {
          boardJobMap.set(item.sessionId, job);
        }
      }
    }
    for (const message of conversation.value?.messages ?? []) {
      for (const t of extractMessageTasks(message)) {
        if (t?.id) {
          const boardJob = boardJobMap.get(t.id);
          if (t.status === WAITING_ASYNC_JOB_STATUS && boardJob) {
            seen.set(t.id, { ...t, active_async_job: boardJob });
          } else {
            seen.set(t.id, t);
          }
        }
      }
    }
    for (const item of taskBoard.value?.tasks ?? []) {
      if (item?.sessionId && !seen.has(item.sessionId) && item.detail) {
        const job = item.active_async_job ?? item.detail?.active_async_job ?? null;
        seen.set(
          item.sessionId,
          job && item.detail.status === WAITING_ASYNC_JOB_STATUS
            ? { ...item.detail, active_async_job: job }
            : item.detail
        );
      }
    }
    return [...seen.values()];
  });

  // 顶部紧凑状态条计数（waiting_async_job 并入 running 并单独统计 waitingAsyncJob）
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
      abnormal: 0,
    };
    for (const t of tasks.value) {
      if (t.status === 'running') {
        counts.running++;
        counts.active++;
      } else if (t.status === WAITING_ASYNC_JOB_STATUS) {
        counts.running++;
        counts.active++;
        counts.waitingAsyncJob++;
      } else if (t.status === 'queued' || t.status === 'pending') {
        counts.queued++;
        counts.active++;
      } else if (t.status === 'waiting_human') {
        counts.waitingHuman++;
      } else if (SUCCESS_TASK_STATUSES.includes(t.status)) {
        counts.succeeded++;
      } else if (t.status === 'failed') {
        counts.failed++;
        counts.abnormal++;
      } else {
        counts.abnormal++;
      }
    }
    return counts;
  });

  // 并发刷新子任务看板与工作区产物文件清单
  async function refreshTaskBoard(id = conversation.value?.id || route.query.conversation) {
    if (!id) {
      taskBoard.value = null;
      workspaceFiles.value = [];
      return;
    }
    try {
      const [boardRes, filesRes] = await Promise.allSettled([
        listConversationTasks(id),
        listConversationWorkspaceFiles(id),
      ]);
      if (conversation.value?.id && conversation.value.id !== id) {
        return;
      }
      if (boardRes.status === 'fulfilled' && boardRes.value) {
        taskBoard.value = boardRes.value;
      }
      if (filesRes.status === 'fulfilled' && Array.isArray(filesRes.value?.result)) {
        workspaceFiles.value = filesRes.value?.result;
      }
    } catch (e) {
      console.debug('刷新子任务看板与产物失败:', e);
    }
  }

  function clearArchiveFollowUp() {
    window.clearTimeout(archiveFollowUpTimer);
    archiveFollowUpTimer = null;
  }

  // 终态补拉兜底：子任务刚结束时延迟 1.5s 再拉取一次工作区产物
  function scheduleArchiveFollowUp(id, getGeneration) {
    clearArchiveFollowUp();
    if (!id) return;
    const current = getGeneration();
    archiveFollowUpTimer = window.setTimeout(async () => {
      if (current !== getGeneration() || conversation.value?.id !== id) return;
      try {
        const files = await listConversationWorkspaceFiles(id);
        console.log('files',files)
        if (current === getGeneration() && conversation.value?.id === id && Array.isArray(files.result)) {
          workspaceFiles.value = files.result;
        }
      } catch (e) {
        console.debug('终态补拉工作区产物失败:', e);
      }
    }, 1500);
  }

  function resetTaskBoard() {
    clearArchiveFollowUp();
    taskBoard.value = null;
    workspaceFiles.value = [];
  }

  onUnmounted(() => {
    clearArchiveFollowUp();
  });

  return {
    taskBoard,
    workspaceFiles,
    tasks,
    taskMetaMap,
    boardCounts,
    refreshTaskBoard,
    scheduleArchiveFollowUp,
    clearArchiveFollowUp,
    resetTaskBoard,
  };
}
