import { onUnmounted, ref, watch } from 'vue';

const DONE_STATUSES = ['succeeded', 'completed', 'success', 'failed', 'stopped', 'cancelled', 'interrupted'];

function parseDateSafe(value) {
  if (!value) return NaN;
  if (typeof value === 'string' && value.includes(' ') && !value.includes('T')) {
    return new Date(value.replace(' ', 'T')).getTime();
  }
  return new Date(value).getTime();
}

function formatElapsed(ms) {
  const totalSec = Math.floor(Math.max(0, ms) / 1000);
  const h = Math.floor(totalSec / 3600);
  const m = Math.floor((totalSec % 3600) / 60);
  const s = totalSec % 60;
  if (h > 0) {
    return `${h}时${String(m).padStart(2, '0')}分`;
  }
  if (m > 0) {
    return `${m}分${String(s).padStart(2, '0')}秒`;
  }
  return `${s}秒`;
}

/**
 * 移动端任务秒级实时耗时计时器（单一职责）：
 * - running / waiting_human 状态每秒平滑递增，终态按 finishedAt 定格，queued 态返回空串
 */
export function useMobileElapsedTimer(taskGetter) {
  const elapsedDisplay = ref('');
  let startTs = NaN;
  let timer = null;

  function stopTimer() {
    if (timer) {
      window.clearInterval(timer);
      timer = null;
    }
  }

  function refreshRunningElapsed() {
    if (Number.isNaN(startTs)) {
      elapsedDisplay.value = '';
      return;
    }
    elapsedDisplay.value = formatElapsed(Date.now() - startTs);
  }

  function startTimer() {
    refreshRunningElapsed();
    if (timer) return;
    timer = window.setInterval(refreshRunningElapsed, 1000);
  }

  watch(
    taskGetter,
    (task) => {
      if (!task || task.status === 'queued') {
        elapsedDisplay.value = '';
        stopTimer();
        return;
      }
      const startRaw = task.startedAtStr || task.startedAt || task.createdAtStr || task.createdAt;
      startTs = parseDateSafe(startRaw);
      if (Number.isNaN(startTs)) {
        elapsedDisplay.value = '';
        stopTimer();
        return;
      }

      if (DONE_STATUSES.includes(task.status)) {
        const endRaw = task.finishedAtStr || task.finishedAt;
        const endTs = parseDateSafe(endRaw);
        if (!Number.isNaN(endTs)) {
          elapsedDisplay.value = formatElapsed(endTs - startTs);
        }
        stopTimer();
      } else {
        startTimer();
      }
    },
    { immediate: true, deep: true }
  );

  onUnmounted(() => {
    stopTimer();
  });

  return { elapsedDisplay };
}
